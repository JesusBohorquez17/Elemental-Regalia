package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.WindRoninRenderStateAccess;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.registry.RoninSheatheStateBridge;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidMobRenderer.class)
public abstract class HumanoidMobRendererMixin {
    @Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
    private static void elementalRegalia$extractWindRoninState(
            LivingEntity entity,
            HumanoidRenderState state,
            float partialTick,
            ItemModelResolver itemModelResolver,
            CallbackInfo ci
    ) {
        if (state instanceof WindRoninRenderStateAccess access) {
            boolean holdingKatana = entity.getMainHandItem().is(ModItems.TYPHOON_WHISPER);
            boolean sheathed = RoninSheatheStateBridge.isSheathed(entity);
            access.elementalRegalia$setHideKatanaHiltInSaya(holdingKatana && !sheathed);
        }
    }
}
