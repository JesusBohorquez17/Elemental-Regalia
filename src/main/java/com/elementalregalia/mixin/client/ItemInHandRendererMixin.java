package com.elementalregalia.mixin.client;

import com.elementalregalia.client.EmberRangerClientHandler;
import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.set.ember.EmberRangerPlayerData;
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
        if (hand == InteractionHand.MAIN_HAND && stack.is(ModItems.EMBER_RECURVE_BOW)) {
            elementalRegalia$applyProceduralEmberBowFirstPersonPose(
                    player,
                    partialTicks,
                    poseStack,
                    arm,
                    (float) armSign,
                    equippedProgress * GUARD_EQUIP_DIP_SCALE
            );
            return;
        }

        if (hand == InteractionHand.MAIN_HAND && stack.is(ModItems.THUNDERFANG_AXE)) {
            float settledGuardEquip = equippedProgress * GUARD_EQUIP_DIP_SCALE;
            ClientCombatAnimState.Snapshot axeSnap = ClientCombatAnimState.sampleGreataxe(player.getUUID(), partialTicks);
            if (axeSnap != null) {
                elementalRegalia$applyProceduralGreataxeFirstPersonPose(
                        poseStack,
                        arm,
                        (float) armSign,
                        settledGuardEquip,
                        axeSnap.activeStep(),
                        axeSnap.progress()
                );
                return;
            }
            if (ClientCombatAnimState.shouldSuppressGreataxeVanillaSwing(player.getUUID())) {
                this.applyItemArmTransform(poseStack, arm, settledGuardEquip);
                return;
            }
            this.swingArm(swingProgress, equippedProgress, poseStack, armSign, arm);
            return;
        }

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

    /**
     * Procedural first-person animations for {@code ember_recurve_bow}:
     * - Crisp, rapid kickback recoil on each Ráfaga de Caza shot (heavier on finisher / Thermal release).
     * - Progressive thermal draw tension + subtle escalating vibration while holding Left Click.
     * - Brief dynamic athletic cant/tilt during the backward evasive leap of Marca de Presa.
     */
    @Unique
    private void elementalRegalia$applyProceduralEmberBowFirstPersonPose(
            AbstractClientPlayer player,
            float partialTicks,
            PoseStack poseStack,
            HumanoidArm arm,
            float side,
            float settledGuardEquip
    ) {
        float charge = EmberRangerClientHandler.sampleBowCharge(player, partialTicks);
        EmberRangerClientHandler.BowRecoilSnapshot recoilSnap =
                EmberRangerClientHandler.sampleBowRecoil(player.getUUID(), partialTicks);
        float evade = EmberRangerClientHandler.sampleBowEvade(player.getUUID(), partialTicks);

        float tx = 0.0f;
        float ty = 0.0f;
        float tz = 0.0f;
        float rotX = 0.0f;
        float rotY = 0.0f;
        float rotZ = 0.0f;

        // 1. Progressive thermal draw tension + subtle tremor approaching 1.5s full charge
        if (charge > 0.001f) {
            float tension = ClientCombatAnimState.smoothStep(charge);
            tx += -0.14f * side * tension;
            ty += 0.045f * tension;
            tz += 0.11f * tension;
            rotZ += 14.0f * side * tension;
            rotY += -8.0f * side * tension;
            rotX += 4.5f * tension;

            if (charge > 0.35f) {
                float vibWeight = (charge - 0.35f) / 0.65f;
                float time = player.tickCount + partialTicks;
                float vibAmp = (charge >= 0.99f ? 0.0055f : 0.0032f) * vibWeight;
                tx += Mth.sin(time * 3.6f) * vibAmp * side;
                ty += Mth.cos(time * 4.3f) * vibAmp;
            }
        }

        // 2. Crisp dry recoil kick on each quick/finisher/thermal shot (smooth 6-tick recovery)
        if (recoilSnap != null) {
            float t = recoilSnap.progress();
            float kick = t < 0.24f
                    ? ClientCombatAnimState.easeOutCubic(t / 0.24f)
                    : (1.0f - ClientCombatAnimState.smoothStep((t - 0.24f) / 0.76f));
            float mult = switch (recoilSnap.shotKind()) {
                case EmberRangerPlayerData.SHOT_KIND_THERMAL -> 1.48f;
                case EmberRangerPlayerData.SHOT_KIND_FINISHER -> 1.28f;
                default -> 1.0f;
            };
            tx += 0.025f * side * kick * mult;
            tz += 0.20f * kick * mult;
            ty += 0.045f * kick * mult;
            rotX += 18.5f * kick * mult;
            rotZ += -7.5f * side * kick * mult;
        }

        // 3. Brief dynamic cant/tilt during Marca de Presa backward evasive leap
        if (evade >= 0.0f) {
            float env = evade < 0.24f
                    ? ClientCombatAnimState.easeOutCubic(evade / 0.24f)
                    : (1.0f - ClientCombatAnimState.smoothStep((evade - 0.24f) / 0.76f));
            tx += -0.06f * side * env;
            ty += -0.065f * env;
            tz += 0.14f * env;
            rotZ += -21.0f * side * env;
            rotY += 10.0f * side * env;
            rotX += 13.0f * env;
        }

        this.applyItemArmTransform(poseStack, arm, settledGuardEquip);
        poseStack.translate(tx, ty, tz);
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotZ));
        poseStack.mulPose(Axis.YP.rotationDegrees(rotY));
        poseStack.mulPose(Axis.XP.rotationDegrees(rotX));
    }

    /**
     * Heavy procedural first-person Berserker del Norte animations for {@code thunderfang_axe}:
     * - Step 0 (Barrido del Fiordo): Coils right, sweeps wide across screen right-to-left with flat blade, inertia recovery.
     * - Step 1 (Gancho de Colmillo): Dips lower-left, rips upward diagonally to upper-right.
     * - Step 2 (Hachazo del Jarl): Lifts overhead center-top, slams vertically with brief impact retention.
     * - Judgement Raise / Slam / Full: Overhead hoist into thunderous downward smash for Juicio del Relámpago.
     */
    @Unique
    private void elementalRegalia$applyProceduralGreataxeFirstPersonPose(
            PoseStack poseStack,
            HumanoidArm arm,
            float side,
            float settledGuardEquip,
            int stepIndex,
            float t
    ) {
        float tx;
        float ty;
        float tz;
        float rotX;
        float rotY;
        float rotZ;
        float equipWeight;

        switch (stepIndex) {
            case ClientCombatAnimState.AXE_STEP_SWEEP -> {
                // Step 1 — Barrido del Fiordo: prepare right -> wide horizontal right-to-left cleave -> inertia recovery
                float prepTx = 0.28f * side;
                float prepTy = 0.06f;
                float prepTz = 0.12f;
                float prepRotZ = -78.0f * side;
                float prepRotY = -26.0f * side;
                float prepRotX = -12.0f;

                float endTx = -1.16f * side;
                float endTy = -0.06f;
                float endTz = -0.18f;
                float endRotZ = -84.0f * side;
                float endRotY = 48.0f * side;
                float endRotX = -118.0f;

                if (t < 0.22f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.22f));
                    tx = Mth.lerp(u, 0.0f, prepTx);
                    ty = Mth.lerp(u, 0.0f, prepTy);
                    tz = Mth.lerp(u, 0.0f, prepTz);
                    rotZ = Mth.lerp(u, 0.0f, prepRotZ);
                    rotY = Mth.lerp(u, 0.0f, prepRotY);
                    rotX = Mth.lerp(u, 0.0f, prepRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.66f) {
                    float s = ClientCombatAnimState.heavyImpactCurve(ClientCombatAnimState.subRange(t, 0.22f, 0.66f));
                    float midArc = Mth.sin(s * (float) Math.PI);
                    tx = Mth.lerp(s, prepTx, endTx);
                    ty = Mth.lerp(s, prepTy, endTy) - 0.05f * midArc;
                    tz = Mth.lerp(s, prepTz, endTz) - 0.20f * midArc;
                    rotZ = Mth.lerp(s, prepRotZ, endRotZ);
                    rotY = Mth.lerp(s, prepRotY, endRotY);
                    rotX = Mth.lerp(s, prepRotX, endRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.78f) {
                    // Heavy inertia follow-through settle
                    float h = ClientCombatAnimState.subRange(t, 0.66f, 0.78f);
                    float inertia = Mth.sin(h * (float) Math.PI);
                    tx = endTx - 0.06f * side * inertia;
                    ty = endTy - 0.02f * inertia;
                    tz = endTz;
                    rotZ = endRotZ - 3.0f * side * inertia;
                    rotY = endRotY + 4.0f * side * inertia;
                    rotX = endRotX - 4.0f * inertia;
                    equipWeight = 0.0f;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.78f, 1.0f));
                    tx = Mth.lerp(r, endTx, 0.0f);
                    ty = Mth.lerp(r, endTy, 0.0f);
                    tz = Mth.lerp(r, endTz, 0.0f);
                    rotZ = Mth.lerp(r, endRotZ, 0.0f);
                    rotY = Mth.lerp(r, endRotY, 0.0f);
                    rotX = Mth.lerp(r, endRotX, 0.0f);
                    equipWeight = r;
                }
            }
            case ClientCombatAnimState.AXE_STEP_HOOK -> {
                // Step 2 — Gancho de Colmillo: drop lower-left -> powerful ascending diagonal to upper-right
                float lowTx = -1.08f * side;
                float lowTy = -0.44f;
                float lowTz = 0.02f;
                float lowRotZ = 126.0f * side;
                float lowRotY = 22.0f * side;
                float lowRotX = -18.0f;

                float highTx = 0.28f * side;
                float highTy = 0.42f;
                float highTz = -0.18f;
                float highRotZ = 136.0f * side;
                float highRotY = -22.0f * side;
                float highRotX = -124.0f;

                if (t < 0.22f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.22f));
                    tx = Mth.lerp(u, 0.0f, lowTx);
                    ty = Mth.lerp(u, 0.0f, lowTy);
                    tz = Mth.lerp(u, 0.0f, lowTz);
                    rotZ = Mth.lerp(u, 0.0f, lowRotZ);
                    rotY = Mth.lerp(u, 0.0f, lowRotY);
                    rotX = Mth.lerp(u, 0.0f, lowRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.68f) {
                    float s = ClientCombatAnimState.heavyImpactCurve(ClientCombatAnimState.subRange(t, 0.22f, 0.68f));
                    float midArc = Mth.sin(s * (float) Math.PI);
                    tx = Mth.lerp(s, lowTx, highTx);
                    ty = Mth.lerp(s, lowTy, highTy);
                    tz = Mth.lerp(s, lowTz, highTz) - 0.18f * midArc;
                    rotZ = Mth.lerp(s, lowRotZ, highRotZ);
                    rotY = Mth.lerp(s, lowRotY, highRotY);
                    rotX = Mth.lerp(s, lowRotX, highRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.78f) {
                    float h = ClientCombatAnimState.subRange(t, 0.68f, 0.78f);
                    float inertia = Mth.sin(h * (float) Math.PI);
                    tx = highTx + 0.04f * side * inertia;
                    ty = highTy + 0.04f * inertia;
                    tz = highTz;
                    rotZ = highRotZ;
                    rotY = highRotY - 3.0f * side * inertia;
                    rotX = highRotX - 4.0f * inertia;
                    equipWeight = 0.0f;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.78f, 1.0f));
                    tx = Mth.lerp(r, highTx, 0.0f);
                    ty = Mth.lerp(r, highTy, 0.0f);
                    tz = Mth.lerp(r, highTz, 0.0f);
                    rotZ = Mth.lerp(r, highRotZ, 0.0f);
                    rotY = Mth.lerp(r, highRotY, 0.0f);
                    rotX = Mth.lerp(r, highRotX, 0.0f);
                    equipWeight = r;
                }
            }
            case ClientCombatAnimState.AXE_STEP_JUDGEMENT_RAISE -> {
                // Juicio del Relámpago (Phase 1): hoist greataxe high overhead during the leap
                float u = ClientCombatAnimState.easeOutCubic(t);
                float tremor = (t > 0.75f) ? Mth.sin(t * 42.0f) * 0.010f : 0.0f;
                tx = Mth.lerp(u, 0.0f, -0.54f * side) + tremor * side;
                ty = Mth.lerp(u, 0.0f, 0.56f) + tremor;
                tz = Mth.lerp(u, 0.0f, 0.16f);
                rotZ = Mth.lerp(u, 0.0f, -2.0f * side);
                rotY = Mth.lerp(u, 0.0f, 6.0f * side);
                rotX = Mth.lerp(u, 0.0f, 40.0f);
                equipWeight = 0.0f;
            }
            case ClientCombatAnimState.AXE_STEP_JUDGEMENT_SLAM -> {
                // Juicio del Relámpago (Phase 2): crash downward from overhead into ground impact + hold
                float highTx = -0.54f * side;
                float highTy = 0.56f;
                float highTz = 0.16f;
                float highRotZ = -2.0f * side;
                float highRotY = 6.0f * side;
                float highRotX = 40.0f;

                float slamTx = -0.50f * side;
                float slamTy = -0.54f;
                float slamTz = -0.32f;
                float slamRotZ = -2.0f * side;
                float slamRotY = 6.0f * side;
                float slamRotX = -122.0f;

                if (t < 0.34f) {
                    float s = ClientCombatAnimState.heavyImpactCurve(ClientCombatAnimState.subRange(t, 0.0f, 0.34f));
                    tx = Mth.lerp(s, highTx, slamTx);
                    ty = Mth.lerp(s, highTy, slamTy);
                    tz = Mth.lerp(s, highTz, slamTz);
                    rotZ = Mth.lerp(s, highRotZ, slamRotZ);
                    rotY = Mth.lerp(s, highRotY, slamRotY);
                    rotX = Mth.lerp(s, highRotX, slamRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.62f) {
                    float h = ClientCombatAnimState.subRange(t, 0.34f, 0.62f);
                    float shudder = Mth.sin(h * (float) Math.PI * 5.0f) * 0.016f * (1.0f - h);
                    tx = slamTx;
                    ty = slamTy + shudder;
                    tz = slamTz;
                    rotZ = slamRotZ;
                    rotY = slamRotY;
                    rotX = slamRotX;
                    equipWeight = 0.0f;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.62f, 1.0f));
                    tx = Mth.lerp(r, slamTx, 0.0f);
                    ty = Mth.lerp(r, slamTy, 0.0f);
                    tz = Mth.lerp(r, slamTz, 0.0f);
                    rotZ = Mth.lerp(r, slamRotZ, 0.0f);
                    rotY = Mth.lerp(r, slamRotY, 0.0f);
                    rotX = Mth.lerp(r, slamRotX, 0.0f);
                    equipWeight = r;
                }
            }
            case ClientCombatAnimState.AXE_STEP_JUDGEMENT_FULL -> {
                // Juicio del Relámpago (Combined fallback): raise -> slam -> impact hold -> recover
                float highTx = -0.54f * side;
                float highTy = 0.56f;
                float highTz = 0.16f;
                float highRotZ = -2.0f * side;
                float highRotY = 6.0f * side;
                float highRotX = 40.0f;

                float slamTx = -0.50f * side;
                float slamTy = -0.54f;
                float slamTz = -0.32f;
                float slamRotZ = -2.0f * side;
                float slamRotY = 6.0f * side;
                float slamRotX = -122.0f;

                if (t < 0.30f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.30f));
                    tx = Mth.lerp(u, 0.0f, highTx);
                    ty = Mth.lerp(u, 0.0f, highTy);
                    tz = Mth.lerp(u, 0.0f, highTz);
                    rotZ = Mth.lerp(u, 0.0f, highRotZ);
                    rotY = Mth.lerp(u, 0.0f, highRotY);
                    rotX = Mth.lerp(u, 0.0f, highRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.56f) {
                    float s = ClientCombatAnimState.heavyImpactCurve(ClientCombatAnimState.subRange(t, 0.30f, 0.56f));
                    tx = Mth.lerp(s, highTx, slamTx);
                    ty = Mth.lerp(s, highTy, slamTy);
                    tz = Mth.lerp(s, highTz, slamTz);
                    rotZ = Mth.lerp(s, highRotZ, slamRotZ);
                    rotY = Mth.lerp(s, highRotY, slamRotY);
                    rotX = Mth.lerp(s, highRotX, slamRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.74f) {
                    float h = ClientCombatAnimState.subRange(t, 0.56f, 0.74f);
                    float shudder = Mth.sin(h * (float) Math.PI * 4.0f) * 0.015f * (1.0f - h);
                    tx = slamTx;
                    ty = slamTy + shudder;
                    tz = slamTz;
                    rotZ = slamRotZ;
                    rotY = slamRotY;
                    rotX = slamRotX;
                    equipWeight = 0.0f;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.74f, 1.0f));
                    tx = Mth.lerp(r, slamTx, 0.0f);
                    ty = Mth.lerp(r, slamTy, 0.0f);
                    tz = Mth.lerp(r, slamTz, 0.0f);
                    rotZ = Mth.lerp(r, slamRotZ, 0.0f);
                    rotY = Mth.lerp(r, slamRotY, 0.0f);
                    rotX = Mth.lerp(r, slamRotX, 0.0f);
                    equipWeight = r;
                }
            }
            default -> {
                // Step 3 — Hachazo del Jarl: overhead lift [0..0.28], brutal vertical chop [0.28..0.58], impact hold [0.58..0.76], recovery [0.76..1.0]
                float highTx = -0.52f * side;
                float highTy = 0.48f;
                float highTz = 0.14f;
                float highRotZ = -4.0f * side;
                float highRotY = 8.0f * side;
                float highRotX = 32.0f;

                float cleaveTx = -0.48f * side;
                float cleaveTy = -0.48f;
                float cleaveTz = -0.28f;
                float cleaveRotZ = -4.0f * side;
                float cleaveRotY = 8.0f * side;
                float cleaveRotX = -114.0f;

                if (t < 0.28f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.28f));
                    tx = Mth.lerp(u, 0.0f, highTx);
                    ty = Mth.lerp(u, 0.0f, highTy);
                    tz = Mth.lerp(u, 0.0f, highTz);
                    rotZ = Mth.lerp(u, 0.0f, highRotZ);
                    rotY = Mth.lerp(u, 0.0f, highRotY);
                    rotX = Mth.lerp(u, 0.0f, highRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.58f) {
                    float s = ClientCombatAnimState.heavyImpactCurve(ClientCombatAnimState.subRange(t, 0.28f, 0.58f));
                    tx = Mth.lerp(s, highTx, cleaveTx);
                    ty = Mth.lerp(s, highTy, cleaveTy);
                    tz = Mth.lerp(s, highTz, cleaveTz);
                    rotZ = Mth.lerp(s, highRotZ, cleaveRotZ);
                    rotY = Mth.lerp(s, highRotY, cleaveRotY);
                    rotX = Mth.lerp(s, highRotX, cleaveRotX);
                    equipWeight = 0.0f;
                } else if (t < 0.76f) {
                    // Brief impact retention with subtle heavy impact shudder
                    float h = ClientCombatAnimState.subRange(t, 0.58f, 0.76f);
                    float shudder = Mth.sin(h * (float) Math.PI * 4.0f) * 0.013f * (1.0f - h);
                    tx = cleaveTx;
                    ty = cleaveTy + shudder;
                    tz = cleaveTz;
                    rotZ = cleaveRotZ;
                    rotY = cleaveRotY;
                    rotX = cleaveRotX;
                    equipWeight = 0.0f;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.76f, 1.0f));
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
