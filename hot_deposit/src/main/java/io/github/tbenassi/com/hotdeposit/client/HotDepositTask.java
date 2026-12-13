package io.github.tbenassi.com.hotdeposit.client;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A single hot deposit run, stepped once per client tick so world and player state is only
 * ever touched on the render thread.
 */
@Environment(EnvType.CLIENT)
final class HotDepositTask {
    private static final int MENU_TIMEOUT_TICKS = 80;
    private static final int MENU_SETTLE_TICKS = 2;

    private enum Phase {NEXT, WAITING, SETTLING, MOVING, CLOSING}

    private final Minecraft minecraft;
    private final LocalPlayer player;
    private final ClientLevel level;
    private final Vec3 eyePos;
    private final List<ChestLikeEntity> containers;
    private final Set<BlockPos> searchedBlocks = new HashSet<>();
    private final Set<Integer> searchedEntities = new HashSet<>();
    private final Set<Item> containerItems = new HashSet<>();

    private boolean searchedEnderChest;
    private int containerIndex = -1;
    private Phase phase = Phase.NEXT;
    private int phaseTicks;

    private HotDepositTask(Minecraft minecraft, LocalPlayer player, ClientLevel level, List<ChestLikeEntity> containers) {
        this.minecraft = minecraft;
        this.player = player;
        this.level = level;
        this.eyePos = player.getEyePosition(0);
        this.containers = containers;
    }

    static HotDepositTask start(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || minecraft.gameMode == null) {
            return null;
        }

        List<ChestLikeEntity> containers = HotDepositClient.getReachableContainers(level, player.getEyePosition(0), player);
        if (containers.isEmpty()) {
            HotDepositClient.LOGGER.warn("No containers in range");
            return null;
        }

        return new HotDepositTask(minecraft, player, level, containers);
    }

    /**
     * @return {@code false} once the run is over and the caller can forget the task
     */
    boolean tick() {
        switch (phase) {
            case NEXT -> {
                if (!selectNextContainer()) {
                    return false;
                }
                openContainer();
                phase = Phase.WAITING;
                phaseTicks = 0;
            }
            case WAITING -> {
                if (player.containerMenu != player.inventoryMenu) {
                    phase = Phase.SETTLING;
                    phaseTicks = 0;
                } else if (++phaseTicks > MENU_TIMEOUT_TICKS) {
                    HotDepositClient.LOGGER.warn("Container did not open in time");
                    phase = Phase.NEXT;
                }
            }
            // The container contents arrive in the packet batch right after the open packet,
            // so give the menu one more tick before trusting its slots.
            case SETTLING -> {
                if (++phaseTicks >= MENU_SETTLE_TICKS) {
                    collectContainerItems();
                    phase = Phase.MOVING;
                }
            }
            case MOVING -> {
                if (!quickMoveOne()) {
                    phase = Phase.CLOSING;
                }
            }
            case CLOSING -> {
                if (isMenuOpen()) {
                    player.closeContainer();
                }
                phase = Phase.NEXT;
            }
        }
        return true;
    }

    void cancel() {
        if (isMenuOpen()) {
            player.closeContainer();
        }
    }

    private boolean isMenuOpen() {
        return player.containerMenu != player.inventoryMenu;
    }

    private boolean selectNextContainer() {
        while (++containerIndex < containers.size()) {
            ChestLikeEntity container = containers.get(containerIndex);
            if (!container.isHotDepositEnabled()) {
                continue;
            }

            if (container.isEntity()) {
                Entity entity = container.getEntity();
                if (entity != null && searchedEntities.add(entity.getId())) {
                    return true;
                }
                continue;
            }

            BlockPos pos = container.getPos();
            if (!searchedBlocks.add(pos)) {
                continue;
            }

            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof EnderChestBlock) {
                if (searchedEnderChest) {
                    continue;
                }
                searchedEnderChest = true;
            }

            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                BlockPos otherHalf = HotDepositClient.getTheOtherHalfPosOfLargeChest(level, pos);
                if (otherHalf != null) {
                    searchedBlocks.add(otherHalf);
                }
            }

            return true;
        }
        return false;
    }

    private void openContainer() {
        ChestLikeEntity container = containers.get(containerIndex);
        if (container.isEntity()) {
            openEntityContainer(container.getEntity());
            return;
        }

        BlockPos pos = container.getPos();
        BlockState state = level.getBlockState(pos);
        Vec3 hitPos = Utils.getClosestPoint(pos, state.getShape(level, pos), eyePos);
        Direction side = Utils.getFacingDirection(hitPos.subtract(eyePos));
        minecraft.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, new BlockHitResult(hitPos, side, pos, false));
    }

    private void openEntityContainer(Entity entity) {
        if (!(entity instanceof AbstractHorse)) {
            minecraft.gameMode.interact(player, entity, new EntityHitResult(entity), InteractionHand.MAIN_HAND);
            return;
        }

        // A mount's inventory only opens while the player crouches; restore the real input
        // before the tick sends it to the server so the crouch is never visible or synced.
        Input pressed = player.input.keyPresses;
        player.input.keyPresses = new Input(pressed.forward(), pressed.backward(), pressed.left(),
                pressed.right(), pressed.jump(), true, pressed.sprint());
        minecraft.gameMode.interact(player, entity, new EntityHitResult(entity), InteractionHand.MAIN_HAND);
        player.input.keyPresses = pressed;
    }

    private void collectContainerItems() {
        containerItems.clear();
        for (Slot slot : player.containerMenu.slots) {
            if (slot.container == player.getInventory()) {
                continue;
            }
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) {
                containerItems.add(stack.getItem());
            }
        }
    }

    /**
     * Shift-clicks at most one matching stack, because every click carries the menu state id
     * the server only advances once it has answered the previous one.
     *
     * @return {@code false} when there is nothing left to move into this container
     */
    private boolean quickMoveOne() {
        AbstractContainerMenu menu = player.containerMenu;
        for (Slot slot : menu.slots) {
            if (slot.container != player.getInventory()) {
                continue;
            }
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !containerItems.contains(stack.getItem())) {
                continue;
            }

            int before = stack.getCount();
            HotDepositClient.sendChatMessage(String.format("Moving %d %s(s) to container",
                    before, stack.getHoverName().getString()));
            minecraft.gameMode.handleContainerInput(menu.containerId, slot.index, 0, ContainerInput.QUICK_MOVE, player);

            // The predicted move happens locally, so an unchanged count means the container is full.
            return slot.getItem().getCount() < before;
        }
        return false;
    }
}
