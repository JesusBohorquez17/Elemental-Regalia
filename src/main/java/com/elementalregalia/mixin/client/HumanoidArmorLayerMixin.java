package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.WindRoninRenderContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidArmorLayer.class)
public abstract class HumanoidArmorLayerMixin<S extends HumanoidRenderState, M extends HumanoidModel<S>, A extends HumanoidModel<S>> {
    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD")
    )
    private void elementalRegalia$pushRenderState(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            S renderState,
            float yRot,
            float xRot,
            CallbackInfo ci
    ) {
        WindRoninRenderContext.push(renderState);
    }

    @Inject(
            method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("RETURN")
    )
    private void elementalRegalia$popRenderState(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            S renderState,
            float yRot,
            float xRot,
            CallbackInfo ci
    ) {
        WindRoninRenderContext.pop();
    }
}
