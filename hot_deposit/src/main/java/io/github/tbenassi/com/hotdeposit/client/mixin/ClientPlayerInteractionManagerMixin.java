package io.github.tbenassi.com.hotdeposit.client.mixin;

import io.github.tbenassi.com.hotdeposit.client.ChestLikeEntity;
import io.github.tbenassi.com.hotdeposit.client.HotDepositClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class ClientPlayerInteractionManagerMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"))
    public void interactBlockHead(LocalPlayer player, InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
        var world = Minecraft.getInstance().level;
        if (world == null) return;
        BlockEntity blockEntity = world.getBlockEntity(hitResult.getBlockPos());
        if (ChestLikeEntity.isValidChestLikeBlockEntity(blockEntity)) {
            HotDepositClient.LOGGER.debug("Block Entity is: {}", blockEntity.getClass().getName());
            HotDepositClient.setPendingContainer(blockEntity);
        }
    }

    @Inject(method = "interact", at = @At("HEAD"))
    public void interactEntityHead(Player player, Entity entity, EntityHitResult hitResult, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (ChestLikeEntity.isValidChestLikeEntity(entity)) {
            HotDepositClient.LOGGER.debug("Entity is: {}", entity.getClass().getName());
            HotDepositClient.setPendingContainer(entity);
        }
    }
}
