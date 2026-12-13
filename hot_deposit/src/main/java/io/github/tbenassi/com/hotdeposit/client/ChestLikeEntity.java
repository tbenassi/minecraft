package io.github.tbenassi.com.hotdeposit.client;

import io.github.tbenassi.com.hotdeposit.client.mixin.MountScreenAccessor;
import java.util.UUID;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractMountInventoryScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/**
 * Wrapper for container sources - either a BlockEntity or an Entity with inventory.
 */
public class ChestLikeEntity {
    private final Level world;
    private final BlockPos pos;
    private final BlockEntity blockEntity;
    private final Entity entity;

    public ChestLikeEntity(BlockEntity blockEntity) {
        this.world = blockEntity.getLevel();
        this.pos = blockEntity.getBlockPos();
        this.blockEntity = blockEntity;
        this.entity = null;
    }

    public ChestLikeEntity(Entity entity) {
        this.world = entity.level();
        this.pos = entity.blockPosition();
        this.blockEntity = null;
        this.entity = entity;
    }

    /**
     * Check if this container is enabled for hot deposit.
     * Uses BlockPos for block entities, UUID for mobile entities.
     */
    public boolean isHotDepositEnabled() {
        if (isBlockEntity()) {
            return ClientState.isBlockContainerChecked(pos.asLong());
        } else if (isEntity()) {
            return ClientState.isEntityContainerChecked(entity.getUUID());
        }
        return false;
    }

    /**
     * Toggle hot deposit state for this container.
     */
    public void setHotDepositEnabled(boolean enabled) {
        if (isBlockEntity()) {
            ClientState.toggleBlockContainerChecked(pos.asLong(), enabled);
        } else if (isEntity()) {
            ClientState.toggleEntityContainerChecked(entity.getUUID(), enabled);
        }
    }

    /**
     * Get the entity UUID if this is an entity container.
     */
    public UUID getEntityUuid() {
        return entity != null ? entity.getUUID() : null;
    }

    public static boolean isValidChestLikeBlockEntity(BlockEntity blockEntity) {
        if (!(blockEntity instanceof Container inv)) return false;
        return inv.getContainerSize() >= 27;
    }

    public static boolean isValidChestLikeEntity(Entity entity) {
        if (entity instanceof ContainerEntity vi) return vi.getContainerSize() >= 27;
        if (entity instanceof AbstractHorse e){
            HotDepositClient.LOGGER.debug("Horse inventory size: {}", e.getInventorySize());
            return e.getInventorySize() >= 15;
        }
        return false;
    }

    public static boolean isValidContainerScreen(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?>)) return false;
        return switch (screen) {
            case ShulkerBoxScreen ignored -> true;
            case ContainerScreen ignored -> true;
            case AbstractMountInventoryScreen<?> ms -> {
                HotDepositClient.LOGGER.debug("Checking MountScreen for horse inventory");
                yield ((MountScreenAccessor) ms).getMount() instanceof AbstractHorse entity
                        && entity.getInventorySize() >= 15;
            }

            default -> false;
        };
    }

    public BlockPos getPos() {
        return this.pos;
    }

    public boolean isBlockEntity() {
        return this.blockEntity != null;
    }

    public boolean isEntity() {
        return this.entity != null;
    }

    public BlockEntity getBlockEntity() {
        return this.blockEntity;
    }

    public Entity getEntity() {
        return this.entity;
    }

    public Boolean isDoubleChest() {
        if (this.blockEntity != null && this.blockEntity instanceof ChestBlockEntity) {
            BlockPos pos = blockEntity.getBlockPos();
            Level world = blockEntity.getLevel();
            BlockState state = null;
            if (world != null) {
                state = world.getBlockState(pos);
            }
            if (state != null) {
                return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE;
            }
        }
        return false;
    }
}
