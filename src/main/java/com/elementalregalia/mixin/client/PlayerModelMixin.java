package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.PlayerCombatRenderStateAccess;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps outer layers at {@code PartPose.ZERO} in 1.21.4 where {@code leftSleeve}, {@code rightSleeve},
 * and {@code jacket} are child {@link ModelPart}s of {@code leftArm}, {@code rightArm}, and {@code body}
 * (calling {@code copyFrom} on child parts doubles their rotation and shifts them off the limbs).
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart jacket;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;)V", at = @At("TAIL"))
    private void elementalRegalia$syncOuterLayers(PlayerRenderState state, CallbackInfo ci) {
        if (!(state instanceof PlayerCombatRenderStateAccess combat)
                || (!combat.er_isHoldingKatana() && !combat.er_isHoldingGreataxe())) {
            return;
        }
        this.leftSleeve.resetPose();
        this.rightSleeve.resetPose();
        this.jacket.resetPose();
    }
}
