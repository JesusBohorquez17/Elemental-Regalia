package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.PlayerCombatRenderStateAccess;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies acrobatic backflip limb tuck during "Marca de Presa" and keeps outer layers at
 * {@code PartPose.ZERO} in 1.21.4 where sleeves, pants, and jacket are child {@link ModelPart}s
 * of the limbs and torso.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;
    @Shadow @Final public ModelPart jacket;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;)V", at = @At("TAIL"))
    private void elementalRegalia$syncOuterLayers(PlayerRenderState state, CallbackInfo ci) {
        if (!(state instanceof PlayerCombatRenderStateAccess combat)) {
            return;
        }

        float backflipProgress = combat.er_getBowEvadeProgress();
        boolean backflipping = backflipProgress > 0.0f && backflipProgress < 1.0f;
        if (backflipping) {
            PlayerModel self = (PlayerModel) (Object) this;
            float tuck = Mth.sin(backflipProgress * Mth.PI);

            // Flex both legs forward/upward into an athletic mid-air tuck
            self.rightLeg.xRot = Mth.lerp(tuck, self.rightLeg.xRot, -1.05f);
            self.leftLeg.xRot = Mth.lerp(tuck, self.leftLeg.xRot, -0.88f);
            self.rightLeg.zRot = Mth.lerp(tuck, self.rightLeg.zRot, 0.08f);
            self.leftLeg.zRot = Mth.lerp(tuck, self.leftLeg.zRot, -0.08f);

            // Compact acrobatic arm tuck around the torso/bow
            self.rightArm.xRot = Mth.lerp(tuck, self.rightArm.xRot, -1.15f);
            self.rightArm.yRot = Mth.lerp(tuck, self.rightArm.yRot, -0.35f);
            self.rightArm.zRot = Mth.lerp(tuck, self.rightArm.zRot, 0.24f);
            self.leftArm.xRot = Mth.lerp(tuck, self.leftArm.xRot, -1.05f);
            self.leftArm.yRot = Mth.lerp(tuck, self.leftArm.yRot, 0.42f);
            self.leftArm.zRot = Mth.lerp(tuck, self.leftArm.zRot, -0.24f);

            this.leftPants.resetPose();
            this.rightPants.resetPose();
        }

        if (!backflipping && !combat.er_isHoldingKatana() && !combat.er_isHoldingGreataxe() && !combat.er_isHoldingEmberBow()) {
            return;
        }
        this.leftSleeve.resetPose();
        this.rightSleeve.resetPose();
        this.jacket.resetPose();
    }
}
