package io.github.tbenassi.com.hotdeposit.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import io.github.tbenassi.com.hotdeposit.client.event.SetScreenCallback;
import io.github.tbenassi.com.hotdeposit.client.gui.CustomCheckboxWidget;
import io.github.tbenassi.com.hotdeposit.client.mixin.HandledScreenAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

@Environment(EnvType.CLIENT)
public class HotDepositClient implements ClientModInitializer {
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final KeyMapping HOT_DEPOSIT_KEY = new KeyMapping(
            "key.hot-deposit.deposit",
            InputConstants.Type.KEYBOARD,
            InputConstants.KEY_N,
            new KeyMapping.Category(Identifier.fromNamespaceAndPath("hot-deposit", "keybinds"))
    );

    private static HotDepositTask depositTask;
    private static ChestLikeEntity pendingContainer;

    @Override
    public void onInitializeClient() {
        ClientState.init();
        KeyMappingHelper.registerKeyMapping(HOT_DEPOSIT_KEY);

        ClientTickEvents.END_CLIENT_TICK.register(HotDepositClient::onEndClientTick);
        SetScreenCallback.EVENT.register(HotDepositClient::onScreenChange);
        ScreenEvents.AFTER_INIT.register(HotDepositClient::addCheckboxToContainerScreen);
    }

    private static void onEndClientTick(Minecraft minecraft) {
        if (HOT_DEPOSIT_KEY.consumeClick()) {
            if (depositTask != null) {
                cancelDeposit();
            } else {
                depositTask = HotDepositTask.start(minecraft);
            }
            return;
        }

        if (depositTask != null && !depositTask.tick()) {
            depositTask = null;
        }
    }

    private static InteractionResult onScreenChange(Screen screen) {
        if (depositTask == null) {
            return InteractionResult.PASS;
        }

        if (screen instanceof DeathScreen) {
            cancelDeposit();
            return InteractionResult.PASS;
        }

        // Failing keeps the container screen hidden; the deposit drives the menu directly.
        return InteractionResult.FAIL;
    }

    private static void addCheckboxToContainerScreen(Minecraft minecraft, Screen screen, int screenWidth, int screenHeight) {
        ChestLikeEntity container = pendingContainer;
        pendingContainer = null;
        if (container == null || !ChestLikeEntity.isValidContainerScreen(screen)) {
            LOGGER.debug("Not a container screen");
            return;
        }

        int offsetY = container.isDoubleChest() ? -108 : -81;
        CustomCheckboxWidget.builder((AbstractContainerScreen<?>) screen, Component.nullToEmpty("Hot Deposit"))
                .pos(screenWidth - 30, screenHeight - 230)
                .size(15, 15)
                .checked(container.isHotDepositEnabled())
                .callback((checkbox, isChecked) -> container.setHotDepositEnabled(isChecked))
                .posUpdater(parent -> getAbsolutePos(parent, -20, offsetY))
                .build();
    }

    private static Vec2i getAbsolutePos(HandledScreenAccessor parent, int x, int y) {
        return new Vec2i(parent.getX() + parent.getImageWidth() + x, parent.getY() + parent.getImageHeight() / 2 + y);
    }

    public static boolean isHotDepositRunning() {
        return depositTask != null;
    }

    private static void cancelDeposit() {
        if (depositTask != null) {
            depositTask.cancel();
            depositTask = null;
        }
    }

    public static void setPendingContainer(BlockEntity blockEntity) {
        if (!isHotDepositRunning()) {
            pendingContainer = new ChestLikeEntity(blockEntity);
        }
    }

    public static void setPendingContainer(Entity entity) {
        if (!isHotDepositRunning()) {
            pendingContainer = new ChestLikeEntity(entity);
        }
    }

    public static void sendChatMessage(String message) {
        Minecraft.getInstance().gui.chatListener().handleSystemMessage(Component.literal(message), false);
    }

    public static List<ChestLikeEntity> getReachableContainers(ClientLevel world, Vec3 playerPos, LocalPlayer player) {
        float reachDistance = (float) player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        double squaredReach = reachDistance * reachDistance;
        AABB area = Utils.getBox(playerPos, reachDistance);

        List<ChestLikeEntity> result = new ArrayList<>();

        // 1. Get inventory ENTITIES (chest boats, minecarts, donkeys w/ chests)
        world.getEntities(player, area, ChestLikeEntity::isValidChestLikeEntity).stream()
                .filter(e -> e.distanceToSqr(playerPos) <= squaredReach)
                .map(ChestLikeEntity::new)
                .forEach(result::add);

        // 2. Get inventory BLOCK ENTITIES by iterating chunks (not every block)
        getBlockEntitiesInArea(world, area).stream()
                .filter(ChestLikeEntity::isValidChestLikeBlockEntity)
                .filter(be -> !ChestBlock.isChestBlockedAt(world, be.getBlockPos()))
                .filter(be -> isBlockReachable(world, be.getBlockPos(), playerPos, squaredReach))
                .map(ChestLikeEntity::new)
                .forEach(result::add);

        return result;
    }

    private static List<BlockEntity> getBlockEntitiesInArea(ClientLevel world, AABB area) {
        List<BlockEntity> result = new ArrayList<>();
        int minChunkX = SectionPos.posToSectionCoord(area.minX);
        int maxChunkX = SectionPos.posToSectionCoord(area.maxX);
        int minChunkZ = SectionPos.posToSectionCoord(area.minZ);
        int maxChunkZ = SectionPos.posToSectionCoord(area.maxZ);

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                LevelChunk chunk = world.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (area.contains(Vec3.atCenterOf(be.getBlockPos()))) {
                        result.add(be);
                    }
                }
            }
        }
        return result;
    }

    private static boolean isBlockReachable(ClientLevel world, BlockPos pos, Vec3 playerPos, double squaredReach) {
        Vec3 closest = Utils.getClosestPoint(pos, world.getBlockState(pos).getShape(world, pos), playerPos);
        return closest.distanceToSqr(playerPos) <= squaredReach;
    }

    public static BlockPos getTheOtherHalfPosOfLargeChest(Level world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        BlockPos offsetPos = pos.relative(ChestBlock.getConnectedDirection(state)); // getFacing(BlockState) returns the direction in which the other half of the chest is located
        BlockState theOtherHalf = world.getBlockState(offsetPos);
        if (theOtherHalf.getBlock() == state.getBlock() && state.getValue(ChestBlock.FACING) == theOtherHalf.getValue(ChestBlock.FACING) && ChestBlock.getConnectedDirection(state) == ChestBlock.getConnectedDirection(theOtherHalf).getOpposite()) {
            return offsetPos;
        }
        return null;
    }
}
