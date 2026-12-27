package com.elementalregalia.mixin.client;

import com.elementalregalia.client.EmberRangerClientHandler;
import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.core.combat.CombatStyleProvider;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.registry.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Triggers instant local procedural Iaijutsu combo animations, sends
 * {@link ModNetworking.CombatSwingPayload} when left-clicking open air (MISS) with a
 * {@link CombatStyleProvider} weapon, and suppresses vanilla left-click block mining and
 * melee attacks while holding {@code ember_recurve_bow}.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public MultiPlayerGameMode gameMode;

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Shadow
    protected int missTime;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void elementalRegalia$blockEmberBowStartAttack(CallbackInfoReturnable<Boolean> cir) {
        if (this.player != null
                && !this.player.isSpectator()
                && this.player.getMainHandItem().is(ModItems.EMBER_RECURVE_BOW)) {
            this.missTime = 0;
            EmberRangerClientHandler.onLeftClickPressed();
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void elementalRegalia$blockEmberBowContinueAttack(boolean leftClick, CallbackInfo ci) {
        if (this.player != null
                && !this.player.isSpectator()
                && this.player.getMainHandItem().is(ModItems.EMBER_RECURVE_BOW)) {
            if (this.gameMode != null) {
                this.gameMode.stopDestroyBlock();
            }
            ci.cancel();
        }
    }

    @Inject(
            method = "startAttack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"
            )
    )
    private void elementalRegalia$onStyleWeaponEntityAttack(CallbackInfoReturnable<Boolean> cir) {
        if (this.player != null
                && !this.player.isSpectator()
                && this.player.getMainHandItem().getItem() instanceof CombatStyleProvider
                && this.hitResult instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof LivingEntity) {
            ClientCombatAnimState.onLocalAttackInitiated(this.player);
        }
    }

    @Inject(
            method = "startAttack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/player/LocalPlayer;resetAttackStrengthTicker()V"
            )
    )
    private void elementalRegalia$onStyleWeaponAirSwing(CallbackInfoReturnable<Boolean> cir) {
        if (this.player != null
                && !this.player.isSpectator()
                && this.player.getMainHandItem().getItem() instanceof CombatStyleProvider) {
            this.missTime = 0;
            ClientCombatAnimState.onLocalAttackInitiated(this.player);
            ClientPlayNetworking.send(ModNetworking.CombatSwingPayload.INSTANCE);
        }
    }
}
