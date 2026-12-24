package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.client.state.PlayerCombatRenderStateAccess;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies Iaijutsu combat postures and procedural 4-step combo slash trajectories to
 * {@link HumanoidModel} / {@code PlayerModel} strictly via extracted {@link PlayerCombatRenderStateAccess}
 * fields on {@code PlayerRenderState}:
 * - Active combo strike ({@code er_attackProgress >= 0}): Two-handed directional trajectories for
 *   Nukitsuke / Batto, Kesagiri, Gyaku-Kesagiri, and Kirioroshi with torso rotation and smooth return to Chudan.
 * - Drawn idle stance: Two-handed middle guard (Chudan-no-kamae).
 * - Sheathed / Iai stance: Left hand poised at the left hip holding {@code katana_saya}, right hand ready on hilt.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends HumanoidRenderState> {
    @Shadow
    @Final
    public ModelPart head;

    @Shadow
    @Final
    public ModelPart body;

    @Shadow
    @Final
    public ModelPart rightArm;

    @Shadow
    @Final
    public ModelPart leftArm;

    @Inject(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",
            at = @At("TAIL")
    )
    private void elementalRegalia$applyIaijutsuPosture(T state, CallbackInfo ci) {
        if (!(state instanceof PlayerCombatRenderStateAccess combat) || !combat.er_isHoldingKatana()) {
            return;
        }
        // Do not interfere with elytra flight or swimming/crawling
        if (state.isFallFlying || state.isVisuallySwimming || state.swimAmount > 0.05f) {
            return;
        }

        // Absolute priority: active combo slash overrides guard, sheathed, and item-use poses
        float attackProgress = combat.er_getAttackProgress();
        if (attackProgress >= 0.0f) {
            elementalRegalia$applyProceduralIaijutsuAttack(
                    state,
                    combat.er_getAttackStep(),
                    attackProgress,
                    combat.er_isBattoSwing()
            );
            return;
        }

        if (state.isUsingItem) {
            return;
        }

        boolean sheathedOrPrepping = combat.er_isSheathed() || combat.er_getSheathingTicks() > 0;
        if (sheathedOrPrepping) {
            elementalRegalia$applyIaiSheathedPose(state, combat.er_getSheathingTicks() > 0);
            return;
        }

        elementalRegalia$applyChudanGuardPose(state);
    }

    /**
     * Iai sheathed stance:
     * {@code katana_saya} sits on the left waist, so the left arm rests alongside the left hip
     * steadying the scabbard while the right arm reaches gently across the front ready over the hilt.
     */
    @Unique
    private void elementalRegalia$applyIaiSheathedPose(T state, boolean activeIaiPrep) {
        float crouchOffset = state.isCrouching ? -0.14f : 0.0f;
        float blend = activeIaiPrep ? 0.94f : 0.84f;

        float targetLeftX = (activeIaiPrep ? -0.38f : -0.26f) + crouchOffset;
        float targetLeftY = activeIaiPrep ? 0.28f : 0.20f;
        float targetLeftZ = -0.10f;

        float targetRightX = (activeIaiPrep ? -0.72f : -0.52f) + crouchOffset;
        float targetRightY = activeIaiPrep ? -0.58f : -0.44f;
        float targetRightZ = -0.06f;

        this.body.yRot = Mth.lerp(blend, this.body.yRot, activeIaiPrep ? -0.16f : 0.0f);
        elementalRegalia$syncShoulderPivotsWithBody(state);

        this.leftArm.xRot = Mth.lerp(blend, this.leftArm.xRot, targetLeftX);
        this.leftArm.yRot = Mth.lerp(blend, this.leftArm.yRot, targetLeftY);
        this.leftArm.zRot = Mth.lerp(blend, this.leftArm.zRot, targetLeftZ);

        this.rightArm.xRot = Mth.lerp(blend, this.rightArm.xRot, targetRightX);
        this.rightArm.yRot = Mth.lerp(blend, this.rightArm.yRot, targetRightY);
        this.rightArm.zRot = Mth.lerp(blend, this.rightArm.zRot, targetRightZ);
    }

    /**
     * Chudan-no-kamae (two-handed middle guard):
     * Both arms extended forward and angled inward toward the center line gripping the katana hilt.
     */
    @Unique
    private void elementalRegalia$applyChudanGuardPose(T state) {
        boolean rightMain = state.mainArm == HumanoidArm.RIGHT;
        ModelPart primaryArm = rightMain ? this.rightArm : this.leftArm;
        ModelPart supportArm = rightMain ? this.leftArm : this.rightArm;
        float sideSign = rightMain ? 1.0f : -1.0f;

        float pitchFollow = Mth.clamp(this.head.xRot * 0.35f, -0.35f, 0.35f);
        float crouchOffset = state.isCrouching ? -0.12f : 0.0f;
        float blend = 0.85f;

        // Neutralize any residual vanilla setupAttackAnimation torso twist while in drawn guard
        this.body.yRot = Mth.lerp(blend, this.body.yRot, 0.0f);
        elementalRegalia$syncShoulderPivotsWithBody(state);

        float primaryTargetX = -0.96f + pitchFollow + crouchOffset;
        float primaryTargetY = -0.36f * sideSign;
        float primaryTargetZ = -0.08f * sideSign;

        primaryArm.xRot = Mth.lerp(blend, primaryArm.xRot, primaryTargetX);
        primaryArm.yRot = Mth.lerp(blend, primaryArm.yRot, primaryTargetY);
        primaryArm.zRot = Mth.lerp(blend, primaryArm.zRot, primaryTargetZ);

        boolean offhandEmpty = rightMain ? state.leftHandItem.isEmpty() : state.rightHandItem.isEmpty();
        if (offhandEmpty) {
            float supportTargetX = -0.90f + pitchFollow + crouchOffset;
            float supportTargetY = 0.50f * sideSign;
            float supportTargetZ = 0.08f * sideSign;

            supportArm.xRot = Mth.lerp(blend, supportArm.xRot, supportTargetX);
            supportArm.yRot = Mth.lerp(blend, supportArm.yRot, supportTargetY);
            supportArm.zRot = Mth.lerp(blend, supportArm.zRot, supportTargetZ);
        }
    }

    /**
     * Procedural two-handed third-person Iaijutsu combo trajectories with {@code body.yRot} hip/shoulder
     * drive and smooth recovery back into {@code Chudan-no-kamae} as {@code t -> 1.0}.
     */
    @Unique
    private void elementalRegalia$applyProceduralIaijutsuAttack(
            T state,
            int stepIndex,
            float t,
            boolean isBatto
    ) {
        boolean rightMain = state.mainArm == HumanoidArm.RIGHT;
        ModelPart primaryArm = rightMain ? this.rightArm : this.leftArm;
        ModelPart supportArm = rightMain ? this.leftArm : this.rightArm;
        float sideSign = rightMain ? 1.0f : -1.0f;
        boolean offhandEmpty = rightMain ? state.leftHandItem.isEmpty() : state.rightHandItem.isEmpty();

        float pitchFollow = Mth.clamp(this.head.xRot * 0.35f, -0.35f, 0.35f);
        float crouchOffset = state.isCrouching ? -0.12f : 0.0f;

        // Base Chudan-no-kamae reference posture (start & smooth end target)
        float guardPrimX = -0.96f + pitchFollow + crouchOffset;
        float guardPrimY = -0.36f * sideSign;
        float guardPrimZ = -0.08f * sideSign;

        float guardSuppX = -0.90f + pitchFollow + crouchOffset;
        float guardSuppY = 0.50f * sideSign;
        float guardSuppZ = 0.08f * sideSign;

        float primX;
        float primY;
        float primZ;
        float suppX;
        float suppY;
        float suppZ;
        float bodyY;

        switch (stepIndex) {
            case 0 -> {
                // Step 0 — Nukitsuke (Wide horizontal sweep left-hip -> right) / Batto (Explosive draw)
                float endPrimX = -1.55f + pitchFollow + crouchOffset;
                float endPrimY = (isBatto ? 1.32f : 1.22f) * sideSign;
                float endPrimZ = (isBatto ? 0.72f : 0.64f) * sideSign;
                float endBodyY = (isBatto ? 0.52f : 0.44f) * sideSign;

                float endSuppX = -1.42f + pitchFollow + crouchOffset;
                float endSuppY = (isBatto ? 1.28f : 1.35f) * sideSign;
                float endSuppZ = -0.26f * sideSign;

                if (isBatto) {
                    // Explosive start directly from the left hip scabbard (sayabiki with left hand)
                    float startPrimX = -0.58f + pitchFollow * 0.5f + crouchOffset;
                    float startPrimY = -1.28f * sideSign;
                    float startPrimZ = -0.36f * sideSign;
                    float startBodyY = -0.46f * sideSign;

                    float startSuppX = -0.34f + crouchOffset;
                    float startSuppY = 0.24f * sideSign;
                    float startSuppZ = -0.14f * sideSign;

                    if (t < 0.62f) {
                        float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.0f, 0.62f));
                        primX = Mth.lerp(s, startPrimX, endPrimX);
                        primY = Mth.lerp(s, startPrimY, endPrimY);
                        primZ = Mth.lerp(s, startPrimZ, endPrimZ);
                        bodyY = Mth.lerp(s, startBodyY, endBodyY);

                        // Left hand pulls scabbard back (sayabiki) during draw, then sweeps forward
                        float pullBackX = -0.10f + crouchOffset;
                        suppX = (s < 0.50f)
                                ? Mth.lerp(s / 0.50f, startSuppX, pullBackX)
                                : Mth.lerp((s - 0.50f) / 0.50f, pullBackX, endSuppX);
                        suppY = Mth.lerp(s, startSuppY, endSuppY);
                        suppZ = Mth.lerp(s, startSuppZ, endSuppZ);
                    } else if (t < 0.78f) {
                        primX = endPrimX;
                        primY = endPrimY;
                        primZ = endPrimZ;
                        suppX = endSuppX;
                        suppY = endSuppY;
                        suppZ = endSuppZ;
                        bodyY = endBodyY;
                    } else {
                        float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.78f, 1.0f));
                        primX = Mth.lerp(r, endPrimX, guardPrimX);
                        primY = Mth.lerp(r, endPrimY, guardPrimY);
                        primZ = Mth.lerp(r, endPrimZ, guardPrimZ);
                        suppX = Mth.lerp(r, endSuppX, guardSuppX);
                        suppY = Mth.lerp(r, endSuppY, guardSuppY);
                        suppZ = Mth.lerp(r, endSuppZ, guardSuppZ);
                        bodyY = Mth.lerp(r, endBodyY, 0.0f);
                    }
                } else {
                    float coilPrimX = -0.76f + pitchFollow + crouchOffset;
                    float coilPrimY = -1.20f * sideSign;
                    float coilPrimZ = -0.34f * sideSign;
                    float coilSuppX = -0.68f + pitchFollow + crouchOffset;
                    float coilSuppY = -0.32f * sideSign;
                    float coilSuppZ = 0.24f * sideSign;
                    float coilBodyY = -0.40f * sideSign;

                    if (t < 0.16f) {
                        float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.16f));
                        primX = Mth.lerp(u, guardPrimX, coilPrimX);
                        primY = Mth.lerp(u, guardPrimY, coilPrimY);
                        primZ = Mth.lerp(u, guardPrimZ, coilPrimZ);
                        suppX = Mth.lerp(u, guardSuppX, coilSuppX);
                        suppY = Mth.lerp(u, guardSuppY, coilSuppY);
                        suppZ = Mth.lerp(u, guardSuppZ, coilSuppZ);
                        bodyY = Mth.lerp(u, 0.0f, coilBodyY);
                    } else if (t < 0.66f) {
                        float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.16f, 0.66f));
                        primX = Mth.lerp(s, coilPrimX, endPrimX);
                        primY = Mth.lerp(s, coilPrimY, endPrimY);
                        primZ = Mth.lerp(s, coilPrimZ, endPrimZ);
                        suppX = Mth.lerp(s, coilSuppX, endSuppX);
                        suppY = Mth.lerp(s, coilSuppY, endSuppY);
                        suppZ = Mth.lerp(s, coilSuppZ, endSuppZ);
                        bodyY = Mth.lerp(s, coilBodyY, endBodyY);
                    } else if (t < 0.80f) {
                        primX = endPrimX;
                        primY = endPrimY;
                        primZ = endPrimZ;
                        suppX = endSuppX;
                        suppY = endSuppY;
                        suppZ = endSuppZ;
                        bodyY = endBodyY;
                    } else {
                        float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.80f, 1.0f));
                        primX = Mth.lerp(r, endPrimX, guardPrimX);
                        primY = Mth.lerp(r, endPrimY, guardPrimY);
                        primZ = Mth.lerp(r, endPrimZ, guardPrimZ);
                        suppX = Mth.lerp(r, endSuppX, guardSuppX);
                        suppY = Mth.lerp(r, endSuppY, guardSuppY);
                        suppZ = Mth.lerp(r, endSuppZ, guardSuppZ);
                        bodyY = Mth.lerp(r, endBodyY, 0.0f);
                    }
                }
            }
            case 1 -> {
                // Step 1 — Kesagiri (Downward diagonal from high-right shoulder to low-left hip)
                float highPrimX = -2.48f + pitchFollow + crouchOffset;
                float highPrimY = 0.76f * sideSign;
                float highPrimZ = 0.52f * sideSign;
                float highSuppX = -2.36f + pitchFollow + crouchOffset;
                float highSuppY = 1.14f * sideSign;
                float highSuppZ = -0.16f * sideSign;
                float highBodyY = 0.40f * sideSign;

                float lowPrimX = -0.22f + pitchFollow + crouchOffset;
                float lowPrimY = -1.16f * sideSign;
                float lowPrimZ = -0.44f * sideSign;
                float lowSuppX = -0.18f + pitchFollow + crouchOffset;
                float lowSuppY = -0.26f * sideSign;
                float lowSuppZ = 0.26f * sideSign;
                float lowBodyY = -0.42f * sideSign;

                if (t < 0.18f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.18f));
                    primX = Mth.lerp(u, guardPrimX, highPrimX);
                    primY = Mth.lerp(u, guardPrimY, highPrimY);
                    primZ = Mth.lerp(u, guardPrimZ, highPrimZ);
                    suppX = Mth.lerp(u, guardSuppX, highSuppX);
                    suppY = Mth.lerp(u, guardSuppY, highSuppY);
                    suppZ = Mth.lerp(u, guardSuppZ, highSuppZ);
                    bodyY = Mth.lerp(u, 0.0f, highBodyY);
                } else if (t < 0.66f) {
                    float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.18f, 0.66f));
                    primX = Mth.lerp(s, highPrimX, lowPrimX);
                    primY = Mth.lerp(s, highPrimY, lowPrimY);
                    primZ = Mth.lerp(s, highPrimZ, lowPrimZ);
                    suppX = Mth.lerp(s, highSuppX, lowSuppX);
                    suppY = Mth.lerp(s, highSuppY, lowSuppY);
                    suppZ = Mth.lerp(s, highSuppZ, lowSuppZ);
                    bodyY = Mth.lerp(s, highBodyY, lowBodyY);
                } else if (t < 0.80f) {
                    primX = lowPrimX;
                    primY = lowPrimY;
                    primZ = lowPrimZ;
                    suppX = lowSuppX;
                    suppY = lowSuppY;
                    suppZ = lowSuppZ;
                    bodyY = lowBodyY;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.80f, 1.0f));
                    primX = Mth.lerp(r, lowPrimX, guardPrimX);
                    primY = Mth.lerp(r, lowPrimY, guardPrimY);
                    primZ = Mth.lerp(r, lowPrimZ, guardPrimZ);
                    suppX = Mth.lerp(r, lowSuppX, guardSuppX);
                    suppY = Mth.lerp(r, lowSuppY, guardSuppY);
                    suppZ = Mth.lerp(r, lowSuppZ, guardSuppZ);
                    bodyY = Mth.lerp(r, lowBodyY, 0.0f);
                }
            }
            case 2 -> {
                // Step 2 — Gyaku-Kesagiri (Rising diagonal from low-left hip up to high-right)
                float lowPrimX = -0.22f + pitchFollow + crouchOffset;
                float lowPrimY = -1.16f * sideSign;
                float lowPrimZ = -0.44f * sideSign;
                float lowSuppX = -0.18f + pitchFollow + crouchOffset;
                float lowSuppY = -0.26f * sideSign;
                float lowSuppZ = 0.26f * sideSign;
                float lowBodyY = -0.42f * sideSign;

                float highPrimX = -2.42f + pitchFollow + crouchOffset;
                float highPrimY = 0.92f * sideSign;
                float highPrimZ = 0.62f * sideSign;
                float highSuppX = -2.28f + pitchFollow + crouchOffset;
                float highSuppY = 1.26f * sideSign;
                float highSuppZ = -0.22f * sideSign;
                float highBodyY = 0.44f * sideSign;

                if (t < 0.17f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.17f));
                    primX = Mth.lerp(u, guardPrimX, lowPrimX);
                    primY = Mth.lerp(u, guardPrimY, lowPrimY);
                    primZ = Mth.lerp(u, guardPrimZ, lowPrimZ);
                    suppX = Mth.lerp(u, guardSuppX, lowSuppX);
                    suppY = Mth.lerp(u, guardSuppY, lowSuppY);
                    suppZ = Mth.lerp(u, guardSuppZ, lowSuppZ);
                    bodyY = Mth.lerp(u, 0.0f, lowBodyY);
                } else if (t < 0.66f) {
                    float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.17f, 0.66f));
                    primX = Mth.lerp(s, lowPrimX, highPrimX);
                    primY = Mth.lerp(s, lowPrimY, highPrimY);
                    primZ = Mth.lerp(s, lowPrimZ, highPrimZ);
                    suppX = Mth.lerp(s, lowSuppX, highSuppX);
                    suppY = Mth.lerp(s, lowSuppY, highSuppY);
                    suppZ = Mth.lerp(s, lowSuppZ, highSuppZ);
                    bodyY = Mth.lerp(s, lowBodyY, highBodyY);
                } else if (t < 0.80f) {
                    primX = highPrimX;
                    primY = highPrimY;
                    primZ = highPrimZ;
                    suppX = highSuppX;
                    suppY = highSuppY;
                    suppZ = highSuppZ;
                    bodyY = highBodyY;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.80f, 1.0f));
                    primX = Mth.lerp(r, highPrimX, guardPrimX);
                    primY = Mth.lerp(r, highPrimY, guardPrimY);
                    primZ = Mth.lerp(r, highPrimZ, guardPrimZ);
                    suppX = Mth.lerp(r, highSuppX, guardSuppX);
                    suppY = Mth.lerp(r, highSuppY, guardSuppY);
                    suppZ = Mth.lerp(r, highSuppZ, guardSuppZ);
                    bodyY = Mth.lerp(r, highBodyY, 0.0f);
                }
            }
            default -> {
                // Step 3 — Kirioroshi (Full vertical overhead cleave):
                // [0.00..0.28] overhead raise (Jodan), [0.28..0.68] heavy vertical cleave, [0.68..0.82] zanshin, [0.82..1.00] recovery
                float jodanPrimX = -2.85f + pitchFollow * 0.35f + crouchOffset;
                float jodanPrimY = -0.18f * sideSign;
                float jodanPrimZ = -0.06f * sideSign;
                float jodanSuppX = -2.80f + pitchFollow * 0.35f + crouchOffset;
                float jodanSuppY = 0.24f * sideSign;
                float jodanSuppZ = 0.06f * sideSign;
                float jodanBodyY = 0.18f * sideSign;

                float cleavePrimX = -0.12f + pitchFollow + crouchOffset;
                float cleavePrimY = -0.28f * sideSign;
                float cleavePrimZ = -0.05f * sideSign;
                float cleaveSuppX = -0.10f + pitchFollow + crouchOffset;
                float cleaveSuppY = 0.36f * sideSign;
                float cleaveSuppZ = 0.05f * sideSign;
                float cleaveBodyY = -0.24f * sideSign;

                if (t < 0.28f) {
                    float u = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.0f, 0.28f));
                    primX = Mth.lerp(u, guardPrimX, jodanPrimX);
                    primY = Mth.lerp(u, guardPrimY, jodanPrimY);
                    primZ = Mth.lerp(u, guardPrimZ, jodanPrimZ);
                    suppX = Mth.lerp(u, guardSuppX, jodanSuppX);
                    suppY = Mth.lerp(u, guardSuppY, jodanSuppY);
                    suppZ = Mth.lerp(u, guardSuppZ, jodanSuppZ);
                    bodyY = Mth.lerp(u, 0.0f, jodanBodyY);
                } else if (t < 0.68f) {
                    float s = ClientCombatAnimState.easeOutCubic(ClientCombatAnimState.subRange(t, 0.28f, 0.68f));
                    primX = Mth.lerp(s, jodanPrimX, cleavePrimX);
                    primY = Mth.lerp(s, jodanPrimY, cleavePrimY);
                    primZ = Mth.lerp(s, jodanPrimZ, cleavePrimZ);
                    suppX = Mth.lerp(s, jodanSuppX, cleaveSuppX);
                    suppY = Mth.lerp(s, jodanSuppY, cleaveSuppY);
                    suppZ = Mth.lerp(s, jodanSuppZ, cleaveSuppZ);
                    bodyY = Mth.lerp(s, jodanBodyY, cleaveBodyY);
                } else if (t < 0.82f) {
                    primX = cleavePrimX;
                    primY = cleavePrimY;
                    primZ = cleavePrimZ;
                    suppX = cleaveSuppX;
                    suppY = cleaveSuppY;
                    suppZ = cleaveSuppZ;
                    bodyY = cleaveBodyY;
                } else {
                    float r = ClientCombatAnimState.smoothStep(ClientCombatAnimState.subRange(t, 0.82f, 1.0f));
                    primX = Mth.lerp(r, cleavePrimX, guardPrimX);
                    primY = Mth.lerp(r, cleavePrimY, guardPrimY);
                    primZ = Mth.lerp(r, cleavePrimZ, guardPrimZ);
                    suppX = Mth.lerp(r, cleaveSuppX, guardSuppX);
                    suppY = Mth.lerp(r, cleaveSuppY, guardSuppY);
                    suppZ = Mth.lerp(r, cleaveSuppZ, guardSuppZ);
                    bodyY = Mth.lerp(r, cleaveBodyY, 0.0f);
                }
            }
        }

        this.body.yRot = bodyY;
        elementalRegalia$syncShoulderPivotsWithBody(state);

        primaryArm.xRot = primX;
        primaryArm.yRot = primY;
        primaryArm.zRot = primZ;

        if (offhandEmpty) {
            supportArm.xRot = suppX;
            supportArm.yRot = suppY;
            supportArm.zRot = suppZ;
        }
    }

    /**
     * Keeps both shoulder attachment pivots aligned with {@code body.yRot} matching vanilla
     * {@code HumanoidModel#setupAttackAnimation} so arms and GeckoLib armor pauldrons stay locked to the torso.
     */
    @Unique
    private void elementalRegalia$syncShoulderPivotsWithBody(T state) {
        float scale = state.ageScale;
        float sinY = Mth.sin(this.body.yRot) * 5.0f * scale;
        float cosY = Mth.cos(this.body.yRot) * 5.0f * scale;

        this.rightArm.z = sinY;
        this.rightArm.x = -cosY;
        this.leftArm.z = -sinY;
        this.leftArm.x = cosY;
    }
}
