package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.core.combat.CombatStyleProvider;
import com.elementalregalia.registry.ModNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Triggers instant local procedural Iaijutsu combo animations and sends
 * {@link ModNetworking.CombatSwingPayload} when left-clicking open air (MISS) with a
 * {@link CombatStyleProvider} weapon so directional wide-arc sweeps, Batto unsheathing,
 * and bonus-reach strikes execute reliably without triggering on block mining.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Shadow
    protected int missTime;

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
