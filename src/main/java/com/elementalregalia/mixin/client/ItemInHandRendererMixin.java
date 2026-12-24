package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.set.wind.RoninPlayerData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First-person Typhoon Whisper katana visibility and procedural Iaijutsu slash animations:
 * - Hides Typhoon Whisper while sheathed inside {@code katana_saya} (unless actively drawing in Batto).
 * - Neutralizes vanilla's generic {@code swingProgress} chop and drives 4-step directional PoseStack
 *   trajectories (Nukitsuke / Batto, Kesagiri, Gyaku-Kesagiri, Kirioroshi) with smooth return to guard.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Unique
    private static final float GUARD_EQUIP_DIP_SCALE = 0.25f;

    @Shadow
    private void swingArm(
            float swingProgress,
            float equippedProgress,
            PoseStack poseStack,
            int armSign,
            HumanoidArm arm
    ) {
    }

    @Shadow
    private void applyItemArmTransform(
            PoseStack poseStack,
            HumanoidArm arm,
            float equippedProgress
    ) {
    }

    @Inject(
            method = "renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void elementalRegalia$hideSheathedKatanaFirstPerson(
            AbstractClientPlayer player,
            float partialTicks,
            float pitch,
            InteractionHand hand,
            float swingProgress,
            ItemStack stack,
            float equippedProgress,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int combinedLight,
            CallbackInfo ci
    ) {
        if (hand == InteractionHand.MAIN_HAND && stack.is(ModItems.TYPHOON_WHISPER)) {
            RoninPlayerData data = ModAttachments.getRoninData(player);
            ClientCombatAnimState.Snapshot snap = (data.getSheathingTicks() <= 0 && data.getDashTicksRemaining() <= 0)
                    ? ClientCombatAnimState.sample(player.getUUID(), partialTicks)
                    : null;
            if (data.isSheathed() && snap == null) {
                ci.cancel();
            }
        }
    }

    @Redirect(
            method = "renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;swingArm(FFLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V"
            )
    )
    private void elementalRegalia$applyFirstPersonKatanaSlash(
            ItemInHandRenderer instance,
            float swingProgress,
            float equippedProgress,
            PoseStack poseStack,
            int armSign,
            HumanoidArm arm,
            AbstractClientPlayer player,
            float partialTicks,
            float pitch,
            InteractionHand hand,
            float outerSwingProgress,
            ItemStack stack,
            float outerEquippedProgress,
            PoseStack outerPoseStack,
            MultiBufferSource buffer,
            int combinedLight
    ) {
        if (hand != InteractionHand.MAIN_HAND || !stack.is(ModItems.TYPHOON_WHISPER)) {
            this.swingArm(swingProgress, equippedProgress, poseStack, armSign, arm);
            return;
        }

        RoninPlayerData data = ModAttachments.getRoninData(player);
        ClientCombatAnimState.Snapshot snap = (data.getSheathingTicks() <= 0 && data.getDashTicksRemaining() <= 0)
                ? ClientCombatAnimState.sample(player.getUUID(), partialTicks)
                : null;

        float settledGuardEquip = equippedProgress * GUARD_EQUIP_DIP_SCALE;
        if (snap == null) {
            // Omit residual vanilla swingProgress and hold steady first-person guard
            this.applyItemArmTransform(poseStack, arm, settledGuardEquip);
            return;
        }

        elementalRegalia$applyProceduralFirstPersonPose(
                poseStack,
                arm,
                (float) armSign,
                settledGuardEquip,
                snap.activeStep(),
                snap.progress(),
                snap.isBatto()
        );
    }

    @Unique
    private void elementalRegalia$applyProceduralFirstPersonPose(
            PoseStack poseStack,
            HumanoidArm arm,
            float side,
            float settledGuardEquip,
            int stepIndex,
            float t,
            boolean isBatto
    ) {
        float tx;
        float ty;
        float tz;
        float rotX;
        float rotY;
        float rotZ;
        float equipWeight;

        switch (stepIndex) {
            case 0 -> {
                // Step 0 — Horizontal sweep (Nukitsuke) / Explosive bottom-left draw (Batto)
                float endTx = (isBatto ? 0.24f : 0.18f) * side;
                float endTy = 0.04f;
                float endTz = -0.14f;
                float endRotZ = 82.0f * side;
                float endRotY = -14.0f * side;
                float endRotX = isBatto ? -138.0f : -130.0f;

                if (isBatto) {
                    float startTx = -1.34f * side;
                    float startTy = -0.38f;
                    float startTz = -0.04f;
                    float startRotZ = 78.0f * side;
                    float startRotY = 18.0f * side;
                    float startRotX = -16.0f;

                    if (t < 0.68f) {
                        float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.0f, 0.68f));
                        // Slight forward arc bow toward the screen center at mid-slash
                        float midBowZ = -0.16f * Mth.sin(s * (float) Math.PI);
                        tx = Mth.lerp(s, startTx, endTx);
                        ty = Mth.lerp(s, startTy, endTy) + 0.08f * Mth.sin(s * (float) Math.PI);
                        tz = Mth.lerp(s, startTz, endTz) + midBowZ;
                        rotZ = Mth.lerp(s, startRotZ, endRotZ);
                        rotY = Mth.lerp(s, startRotY, endRotY);
                        rotX = Mth.lerp(s, startRotX, endRotX);
                        equipWeight = 0.0f;
                    } else {
                        float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.68f, 1.0f));
                        tx = Mth.lerp(r, endTx, 0.0f);
                        ty = Mth.lerp(r, endTy, 0.0f);
                        tz = Mth.lerp(r, endTz, 0.0f);
                        rotZ = Mth.lerp(r, endRotZ, 0.0f);
                        rotY = Mth.lerp(r, endRotY, 0.0f);
                        rotX = Mth.lerp(r, endRotX, 0.0f);
                        equipWeight = r;
                    }
                } else {
                    float coilTx = -1.06f * side;
                    float coilTy = -0.12f;
                    float coilTz = -0.06f;
                    float coilRotZ = 80.0f * side;
                    float coilRotY = 14.0f * side;
                    float coilRotX = -26.0f;

                    if (t < 0.14f) {
                        float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.14f));
                        tx = Mth.lerp(u, 0.0f, coilTx);
                        ty = Mth.lerp(u, 0.0f, coilTy);
                        tz = Mth.lerp(u, 0.0f, coilTz);
                        rotZ = Mth.lerp(u, 0.0f, coilRotZ);
                        rotY = Mth.lerp(u, 0.0f, coilRotY);
                        rotX = Mth.lerp(u, 0.0f, coilRotX);
                        equipWeight = 0.0f;
                    } else if (t < 0.72f) {
                        float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.14f, 0.72f));
                        float midBowZ = -0.14f * Mth.sin(s * (float) Math.PI);
                        tx = Mth.lerp(s, coilTx, endTx);
                        ty = Mth.lerp(s, coilTy, endTy) + 0.05f * Mth.sin(s * (float) Math.PI);
                        tz = Mth.lerp(s, coilTz, endTz) + midBowZ;
                        rotZ = Mth.lerp(s, coilRotZ, endRotZ);
                        rotY = Mth.lerp(s, coilRotY, endRotY);
                        rotX = Mth.lerp(s, coilRotX, endRotX);
                        equipWeight = 0.0f;
                    } else {
                        float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.72f, 1.0f));
                        tx = Mth.lerp(r, endTx, 0.0f);
                        ty = Mth.lerp(r, endTy, 0.0f);
                        tz = Mth.lerp(r, endTz, 0.0f);
                        rotZ = Mth.lerp(r, endRotZ, 0.0f);
                        rotY = Mth.lerp(r, endRotY, 0.0f);
                        rotX = Mth.lerp(r, endRotX, 0.0f);
                        equipWeight = r;
                    }
                }
            }
            case 1 -> {
                // Step 1 — Kesagiri (Diagonal downward slash: upper-right corner to lower-left corner)
                float startTx = 0.18f * side;
                float startTy = 0.36f;
                float startTz = 0.06f;
                float startRotZ = -44.0f * side;
                float startRotY = 8.0f * side;
                float startRotX = -16.0f;

                float endTx = -0.98f * side;
                float endTy = -0.32f;
                float endTz = -0.16f;
                float endRotZ = -44.0f * side;
                float endRotY = 16.0f * side;
                float endRotX = -132.0f;

                if (t < 0.15f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.15f));
                    tx = Mth.lerp(u, 0.0f, startTx);
                    ty = Mth.lerp(u, 0.0f, startTy);
                    tz = Mth.lerp(u, 0.0f, startTz);
                    rotZ = Mth.lerp(u, 0.0f, startRotZ);
                    rotY = Mth.lerp(u, 0.0f, startRotY);
                    rotX = Mth.lerp(u, 0.0f, startRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.72f) {
                    float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.15f, 0.72f));
                    float midBowZ = -0.14f * Mth.sin(s * (float) Math.PI);
                    tx = Mth.lerp(s, startTx, endTx);
                    ty = Mth.lerp(s, startTy, endTy);
                    tz = Mth.lerp(s, startTz, endTz) + midBowZ;
                    rotZ = Mth.lerp(s, startRotZ, endRotZ);
                    rotY = Mth.lerp(s, startRotY, endRotY);
                    rotX = Mth.lerp(s, startRotX, endRotX);
                    equipWeight = 0.0f;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.72f, 1.0f));
                    tx = Mth.lerp(r, endTx, 0.0f);
                    ty = Mth.lerp(r, endTy, 0.0f);
                    tz = Mth.lerp(r, endTz, 0.0f);
                    rotZ = Mth.lerp(r, endRotZ, 0.0f);
                    rotY = Mth.lerp(r, endRotY, 0.0f);
                    rotX = Mth.lerp(r, endRotX, 0.0f);
                    equipWeight = r;
                }
            }
            case 2 -> {
                // Step 2 — Gyaku-Kesagiri (Diagonal upward slash: lower-left corner to upper-right corner)
                float startTx = -1.04f * side;
                float startTy = -0.34f;
                float startTz = -0.06f;
                float startRotZ = 134.0f * side;
                float startRotY = 12.0f * side;
                float startRotX = -22.0f;

                float endTx = 0.18f * side;
                float endTy = 0.34f;
                float endTz = -0.16f;
                float endRotZ = 134.0f * side;
                float endRotY = -10.0f * side;
                float endRotX = -128.0f;

                if (t < 0.14f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.14f));
                    tx = Mth.lerp(u, 0.0f, startTx);
                    ty = Mth.lerp(u, 0.0f, startTy);
                    tz = Mth.lerp(u, 0.0f, startTz);
                    rotZ = Mth.lerp(u, 0.0f, startRotZ);
                    rotY = Mth.lerp(u, 0.0f, startRotY);
                    rotX = Mth.lerp(u, 0.0f, startRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.72f) {
                    float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.14f, 0.72f));
                    float midBowZ = -0.14f * Mth.sin(s * (float) Math.PI);
                    tx = Mth.lerp(s, startTx, endTx);
                    ty = Mth.lerp(s, startTy, endTy);
                    tz = Mth.lerp(s, startTz, endTz) + midBowZ;
                    rotZ = Mth.lerp(s, startRotZ, endRotZ);
                    rotY = Mth.lerp(s, startRotY, endRotY);
                    rotX = Mth.lerp(s, startRotX, endRotX);
                    equipWeight = 0.0f;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.72f, 1.0f));
                    tx = Mth.lerp(r, endTx, 0.0f);
                    ty = Mth.lerp(r, endTy, 0.0f);
                    tz = Mth.lerp(r, endTz, 0.0f);
                    rotZ = Mth.lerp(r, endRotZ, 0.0f);
                    rotY = Mth.lerp(r, endRotY, 0.0f);
                    rotX = Mth.lerp(r, endRotX, 0.0f);
                    equipWeight = r;
                }
            }
            default -> {
                // Step 3 — Kirioroshi (Centered overhead elevation [0..0.28], vertical cleave [0.28..0.75], recovery [0.75..1.0])
                float highTx = -0.50f * side;
                float highTy = 0.38f;
                float highTz = 0.10f;
                float highRotZ = -6.0f * side;
                float highRotY = 12.0f * side;
                float highRotX = 20.0f;

                float cleaveTx = -0.44f * side;
                float cleaveTy = -0.42f;
                float cleaveTz = -0.24f;
                float cleaveRotZ = -6.0f * side;
                float cleaveRotY = 12.0f * side;
                float cleaveRotX = -104.0f;

                if (t < 0.28f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.28f));
                    tx = Mth.lerp(u, 0.0f, highTx);
                    ty = Mth.lerp(u, 0.0f, highTy);
                    tz = Mth.lerp(u, 0.0f, highTz);
                    rotZ = Mth.lerp(u, 0.0f, highRotZ);
                    rotY = Mth.lerp(u, 0.0f, highRotY);
                    rotX = Mth.lerp(u, 0.0f, highRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.75f) {
                    float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.28f, 0.75f));
                    tx = Mth.lerp(s, highTx, cleaveTx);
                    ty = Mth.lerp(s, highTy, cleaveTy);
                    tz = Mth.lerp(s, highTz, cleaveTz);
                    rotZ = Mth.lerp(s, highRotZ, cleaveRotZ);
                    rotY = Mth.lerp(s, highRotY, cleaveRotY);
                    rotX = Mth.lerp(s, highRotX, cleaveRotX);
                    equipWeight = 0.0f;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.75f, 1.0f));
                    tx = Mth.lerp(r, cleaveTx, 0.0f);
                    ty = Mth.lerp(r, cleaveTy, 0.0f);
                    tz = Mth.lerp(r, cleaveTz, 0.0f);
                    rotZ = Mth.lerp(r, cleaveRotZ, 0.0f);
                    rotY = Mth.lerp(r, cleaveRotY, 0.0f);
                    rotX = Mth.lerp(r, cleaveRotX, 0.0f);
                    equipWeight = r;
                }
            }
        }

        this.applyItemArmTransform(poseStack, arm, Mth.lerp(equipWeight, 0.0f, settledGuardEquip));
        poseStack.translate(tx, ty, tz);
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));
        poseStack.mulPose(Axis.YP.rotationDegrees(rotY));
        poseStack.mulPose(Axis.XP.rotationDegrees(rotX));
    }
}
