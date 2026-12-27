package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.EmberBowRenderContext;
import com.elementalregalia.client.state.PlayerCombatRenderStateAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Third-person held-item visibility and render-state context bridge:
 * - Hides Typhoon Whisper in the main hand when sheathed inside {@code katana_saya}.
 * - Pushes {@code ArmedEntityRenderState} into {@link EmberBowRenderContext} while rendering the main-hand
 *   item so GeckoLib's {@code EmberRecurveBowItem} draw controller reads strictly from extracted 1.21.4 render state.
 */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin<S extends ArmedEntityRenderState> {
    @Inject(
            method = "renderArmWithItem(Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void elementalRegalia$hideSheathedKatanaThirdPerson(
            S renderState,
            ItemStackRenderState itemState,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        if (renderState instanceof PlayerCombatRenderStateAccess combat
                && arm == renderState.mainArm
                && combat.er_isHoldingKatana()
                && combat.er_isSheathed()
                && combat.er_getAttackProgress() < 0.0f) {
            ci.cancel();
            return;
        }
        if (arm == renderState.mainArm) {
            EmberBowRenderContext.push(renderState);
        }
    }

    @Inject(
            method = "renderArmWithItem(Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/renderer/item/ItemStackRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN")
    )
    private void elementalRegalia$popEmberBowContext(
            S renderState,
            ItemStackRenderState itemState,
            HumanoidArm arm,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        if (arm == renderState.mainArm) {
            EmberBowRenderContext.pop();
        }
    }
}
