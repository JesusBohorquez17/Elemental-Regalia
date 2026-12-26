package com.elementalregalia.client.renderer;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.entity.vfx.ThunderCleaveArcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * 1.21.4 procedural 3D emissive crescent-fan renderer for {@link ThunderCleaveArcEntity}:
 * - Wide sweeping crescent fan with variable radial width and smooth trailing fade:
 *   razor-bright outer edge (#FFF6CC), translucent golden-amber body (#FFB830 -> #D97706).
 * - Progressive reveal synchronized in 4-6 ticks to each Berserker del Norte axe trajectory:
 *   Step 0 (Right -> Left horizontal sweep), Step 1 (Lower-Left -> Upper-Right ascending hook),
 *   Step 2 (Overhead -> Ground vertical cleave).
 * - 2-3 crisp thin jagged electric spark traces hugging the cutting edge.
 */
public class ThunderCleaveArcRenderer extends EntityRenderer<ThunderCleaveArcEntity, ThunderCleaveArcRenderer.State> {
    private static final ResourceLocation VFX_WHITE = ElementalRegalia.id("textures/entity/thunder_vfx_white.png");
    private static final int ARC_SEGMENTS = 28;

    // #FFF6CC sharp outer cutting edge
    private static final int EDGE_R = 255;
    private static final int EDGE_G = 246;
    private static final int EDGE_B = 204;

    // #FFB830 luminous golden mid-body
    private static final int GOLD_R = 255;
    private static final int GOLD_G = 184;
    private static final int GOLD_B = 48;

    // #D97706 deep amber translucent inner body & tail
    private static final int AMBER_R = 217;
    private static final int AMBER_G = 119;
    private static final int AMBER_B = 6;

    // #7CE8FF crisp electric spark accent
    private static final int SPARK_R = 124;
    private static final int SPARK_G = 232;
    private static final int SPARK_B = 255;

    public ThunderCleaveArcRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRender(ThunderCleaveArcEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void extractRenderState(ThunderCleaveArcEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.stepIndex = entity.getStepIndex();
        state.yaw = entity.getArcYaw();
        state.pitch = entity.getArcPitch();
        state.sweepAngle = entity.getSweepAngle();
        state.reach = entity.getReach();
        state.isCounter = entity.isCounter();
        state.entitySeed = entity.getId();

        int lifetime = Math.max(1, entity.getLifetimeTicks());
        float age = entity.tickCount + partialTick;
        state.ageTicks = age;
        state.lifetimeTicks = lifetime;
        state.progress = Mth.clamp(age / lifetime, 0.0F, 1.0F);
        state.crackleBucket = (int) (age * 0.65F);
    }

    @Override
    public void render(State state, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float progress = state.progress;
        float fadeIn = Mth.clamp(state.ageTicks / 0.85F, 0.0F, 1.0F);
        float fadeOut = progress <= 0.56F
                ? 1.0F
                : (1.0F - Mth.clamp((progress - 0.56F) / 0.44F, 0.0F, 1.0F));
        float masterAlpha = fadeIn * (fadeOut * fadeOut);
        if (masterAlpha <= 0.01F) {
            return;
        }

        poseStack.pushPose();
        // Local -Z = look forward, +X = player right, +Y = player up
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.pitch));

        float rollDeg;
        float arcSpanDeg;
        boolean reverseSweep;
        float revealTicks;
        switch (state.stepIndex) {
            case ThunderCleaveArcEntity.STEP_DIAGONAL -> {
                // Gancho de Colmillo: lower-left (-X, -Y) -> upper-right (+X, +Y)
                rollDeg = 36.0F;
                arcSpanDeg = Math.max(96.0F, state.sweepAngle);
                reverseSweep = false;
                revealTicks = 4.5F;
            }
            case ThunderCleaveArcEntity.STEP_VERTICAL -> {
                // Hachazo del Jarl: overhead (+Y) -> downward ground smash (-Y)
                rollDeg = 90.0F;
                arcSpanDeg = 112.0F;
                reverseSweep = true;
                revealTicks = 5.5F;
            }
            default -> {
                // Barrido del Fiordo: wide horizontal sweep right (+X) -> left (-X)
                rollDeg = 0.0F;
                arcSpanDeg = Math.max(108.0F, state.sweepAngle);
                reverseSweep = true;
                revealTicks = 4.6F;
            }
        }
        poseStack.mulPose(Axis.ZP.rotationDegrees(rollDeg));

        // Progressive sweep reveal following the greataxe head in 4-6 ticks
        float headFrac = easeOutCubic(Mth.clamp(state.ageTicks / revealTicks, 0.0F, 1.0F));
        float tailDelay = Math.max(1.2F, revealTicks * 0.34F);
        float tailWindow = Math.max(2.6F, state.lifetimeTicks - tailDelay);
        float tailFrac = easeInQuad(Mth.clamp((state.ageTicks - tailDelay) / tailWindow, 0.0F, 1.0F)) * 0.78F;
        if (headFrac <= tailFrac + 0.025F) {
            poseStack.popPose();
            return;
        }

        float counterReachScale = state.isCounter ? 1.10F : 1.0F;
        float outerRadius = state.reach * counterReachScale;
        // Wide fan crescent: deep radial span at the belly, tapering cleanly at tip and tail
        float minInnerRatio = state.isCounter ? 0.22F : 0.28F;
        float halfArcRad = (float) Math.toRadians(arcSpanDeg * 0.5F);
        float camberHeight = (state.stepIndex == ThunderCleaveArcEntity.STEP_VERTICAL ? 0.075F : 0.060F)
                * (state.isCounter ? 1.22F : 1.0F);

        VertexConsumer fanVc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(VFX_WHITE));
        VertexConsumer sparkVc = bufferSource.getBuffer(RenderType.lightning());
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // Layer 1: Wide multi-band translucent crescent fan (#FFF6CC edge -> #FFB830 gold -> #D97706 amber fade)
        renderCrescentFan(
                fanVc, pose,
                halfArcRad, reverseSweep, headFrac, tailFrac,
                outerRadius, minInnerRatio, camberHeight,
                masterAlpha
        );

        // Layer 2: Razor-bright additive leading crescent highlight (#FFF6CC)
        renderSharpOuterEdge(
                sparkVc, mat,
                halfArcRad, reverseSweep, headFrac, tailFrac,
                outerRadius * 1.01F, outerRadius * 0.87F,
                masterAlpha * (state.isCounter ? 0.96F : 0.88F)
        );

        // Layer 3: 3 thin jagged electric spark traces hugging the cutting edge
        int baseSeed = state.entitySeed ^ (state.crackleBucket * 0x45D9F3B);
        renderBrokenSparkTrace(
                sparkVc, mat,
                halfArcRad, reverseSweep,
                Mth.lerp(0.18F, tailFrac, headFrac), headFrac,
                outerRadius * 0.975F, 0.024F, 0.13F,
                EDGE_R, EDGE_G, EDGE_B, masterAlpha * 0.90F,
                baseSeed
        );
        renderBrokenSparkTrace(
                sparkVc, mat,
                halfArcRad, reverseSweep,
                Mth.lerp(0.08F, tailFrac, headFrac), Mth.lerp(0.95F, tailFrac, headFrac),
                outerRadius * 0.89F, 0.022F, 0.16F,
                SPARK_R, SPARK_G, SPARK_B, masterAlpha * 0.84F,
                baseSeed ^ 0x27D4EB2D
        );
        renderBrokenSparkTrace(
                sparkVc, mat,
                halfArcRad, reverseSweep,
                Mth.lerp(0.28F, tailFrac, headFrac), Mth.lerp(0.88F, tailFrac, headFrac),
                outerRadius * 0.76F, 0.019F, 0.18F,
                GOLD_R, GOLD_G, GOLD_B, masterAlpha * 0.72F,
                baseSeed ^ 0x165667B1
        );

        poseStack.popPose();
    }

    /**
     * Builds a smooth, wide 3-band fan crescent with variable radial width and smooth trailing fade:
     * Band A (Outer cutting edge): R_out (#FFF6CC) -> R_edge (#FFF6CC / #FFB830)
     * Band B (Golden luminous body): R_edge (#FFB830) -> R_mid (#D97706)
     * Band C (Translucent amber wash): R_mid (#D97706) -> R_in (#D97706, alpha 0)
     */
    private static void renderCrescentFan(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float halfArcRad,
            boolean reverseSweep,
            float headFrac,
            float tailFrac,
            float outerRadius,
            float minInnerRatio,
            float camberHeight,
            float masterAlpha
    ) {
        for (int i = 0; i < ARC_SEGMENTS; i++) {
            float u0 = (float) i / ARC_SEGMENTS;
            float u1 = (float) (i + 1) / ARC_SEGMENTS;

            float f0 = Mth.lerp(u0, tailFrac, headFrac);
            float f1 = Mth.lerp(u1, tailFrac, headFrac);

            float ang0 = sampleAngle(f0, halfArcRad, reverseSweep);
            float ang1 = sampleAngle(f1, halfArcRad, reverseSweep);

            // Variable crescent width envelope: narrow pointed leading tip, wide sweeping belly, smooth tail
            float width0 = crescentWidthProfile(u0);
            float width1 = crescentWidthProfile(u1);

            // Smooth alpha falloff toward trailing tail (u -> 0) and gentle feather at very nose tip (u -> 1)
            float trail0 = tailAlphaProfile(u0);
            float trail1 = tailAlphaProfile(u1);

            float rOut0 = outerRadius * (0.97F + 0.03F * Mth.sin(u0 * Mth.PI));
            float rOut1 = outerRadius * (0.97F + 0.03F * Mth.sin(u1 * Mth.PI));

            float rIn0 = outerRadius * Mth.lerp(width0, 0.96F, minInnerRatio);
            float rIn1 = outerRadius * Mth.lerp(width1, 0.96F, minInnerRatio);

            float rEdge0 = Mth.lerp(0.14F, rOut0, rIn0);
            float rEdge1 = Mth.lerp(0.14F, rOut1, rIn1);

            float rMid0 = Mth.lerp(0.48F, rOut0, rIn0);
            float rMid1 = Mth.lerp(0.48F, rOut1, rIn1);

            float s0 = Mth.sin(ang0);
            float c0 = -Mth.cos(ang0);
            float s1 = Mth.sin(ang1);
            float c1 = -Mth.cos(ang1);

            float yCrest0 = camberHeight * width0;
            float yCrest1 = camberHeight * width1;

            int aOuter0 = clampAlpha(masterAlpha * trail0 * 0.92F);
            int aOuter1 = clampAlpha(masterAlpha * trail1 * 0.92F);

            int aEdge0 = clampAlpha(masterAlpha * trail0 * 0.84F);
            int aEdge1 = clampAlpha(masterAlpha * trail1 * 0.84F);

            int aMid0 = clampAlpha(masterAlpha * trail0 * 0.46F);
            int aMid1 = clampAlpha(masterAlpha * trail1 * 0.46F);

            // Band A: Razor-bright outer blade (#FFF6CC -> luminous #FFB830 crest)
            emitDoubleSidedEmissiveQuad(vc, pose,
                    s0 * rOut0, 0.0F, c0 * rOut0, EDGE_R, EDGE_G, EDGE_B, aOuter0,
                    s1 * rOut1, 0.0F, c1 * rOut1, EDGE_R, EDGE_G, EDGE_B, aOuter1,
                    s1 * rEdge1, yCrest1, c1 * rEdge1, GOLD_R, GOLD_G, GOLD_B, aEdge1,
                    s0 * rEdge0, yCrest0, c0 * rEdge0, GOLD_R, GOLD_G, GOLD_B, aEdge0);

            // Band B: Translucent golden-amber fan body (#FFB830 -> #D97706)
            emitDoubleSidedEmissiveQuad(vc, pose,
                    s0 * rEdge0, yCrest0, c0 * rEdge0, GOLD_R, GOLD_G, GOLD_B, aEdge0,
                    s1 * rEdge1, yCrest1, c1 * rEdge1, GOLD_R, GOLD_G, GOLD_B, aEdge1,
                    s1 * rMid1, yCrest1 * 0.35F, c1 * rMid1, AMBER_R, AMBER_G, AMBER_B, aMid1,
                    s0 * rMid0, yCrest0 * 0.35F, c0 * rMid0, AMBER_R, AMBER_G, AMBER_B, aMid0);

            // Band C: Soft inner amber dissipation (#D97706 -> transparent)
            emitDoubleSidedEmissiveQuad(vc, pose,
                    s0 * rMid0, yCrest0 * 0.35F, c0 * rMid0, AMBER_R, AMBER_G, AMBER_B, aMid0,
                    s1 * rMid1, yCrest1 * 0.35F, c1 * rMid1, AMBER_R, AMBER_G, AMBER_B, aMid1,
                    s1 * rIn1, 0.0F, c1 * rIn1, AMBER_R, AMBER_G, AMBER_B, 0,
                    s0 * rIn0, 0.0F, c0 * rIn0, AMBER_R, AMBER_G, AMBER_B, 0);

            // Subtle underside volume along outer ridge so the fan reads as 3D from below
            emitDoubleSidedEmissiveQuad(vc, pose,
                    s0 * rOut0, 0.0F, c0 * rOut0, EDGE_R, EDGE_G, EDGE_B, clampAlpha(masterAlpha * trail0 * 0.55F),
                    s1 * rOut1, 0.0F, c1 * rOut1, EDGE_R, EDGE_G, EDGE_B, clampAlpha(masterAlpha * trail1 * 0.55F),
                    s1 * rEdge1, -yCrest1 * 0.85F, c1 * rEdge1, GOLD_R, GOLD_G, GOLD_B, clampAlpha(masterAlpha * trail1 * 0.48F),
                    s0 * rEdge0, -yCrest0 * 0.85F, c0 * rEdge0, GOLD_R, GOLD_G, GOLD_B, clampAlpha(masterAlpha * trail0 * 0.48F));
        }
    }

    private static void renderSharpOuterEdge(
            VertexConsumer vc,
            Matrix4f mat,
            float halfArcRad,
            boolean reverseSweep,
            float headFrac,
            float tailFrac,
            float outerR,
            float innerR,
            float baseAlpha
    ) {
        for (int i = 0; i < ARC_SEGMENTS; i++) {
            float u0 = (float) i / ARC_SEGMENTS;
            float u1 = (float) (i + 1) / ARC_SEGMENTS;
            float f0 = Mth.lerp(u0, tailFrac, headFrac);
            float f1 = Mth.lerp(u1, tailFrac, headFrac);

            float ang0 = sampleAngle(f0, halfArcRad, reverseSweep);
            float ang1 = sampleAngle(f1, halfArcRad, reverseSweep);
            float env0 = tailAlphaProfile(u0) * crescentWidthProfile(u0);
            float env1 = tailAlphaProfile(u1) * crescentWidthProfile(u1);

            float r0In = Mth.lerp(env0, outerR, innerR);
            float r1In = Mth.lerp(env1, outerR, innerR);

            float s0 = Mth.sin(ang0);
            float c0 = -Mth.cos(ang0);
            float s1 = Mth.sin(ang1);
            float c1 = -Mth.cos(ang1);

            int a0 = clampAlpha(baseAlpha * env0);
            int a1 = clampAlpha(baseAlpha * env1);

            vc.addVertex(mat, s0 * outerR, 0.012F, c0 * outerR).setColor(EDGE_R, EDGE_G, EDGE_B, a0);
            vc.addVertex(mat, s1 * outerR, 0.012F, c1 * outerR).setColor(EDGE_R, EDGE_G, EDGE_B, a1);
            vc.addVertex(mat, s1 * r1In, 0.012F, c1 * r1In).setColor(GOLD_R, GOLD_G, GOLD_B, 0);
            vc.addVertex(mat, s0 * r0In, 0.012F, c0 * r0In).setColor(GOLD_R, GOLD_G, GOLD_B, 0);
        }
    }

    private static void renderBrokenSparkTrace(
            VertexConsumer vc,
            Matrix4f mat,
            float halfArcRad,
            boolean reverseSweep,
            float startFrac,
            float endFrac,
            float baseRadius,
            float halfWidth,
            float jitterScale,
            int r, int g, int b,
            float baseAlpha,
            int seed
    ) {
        if (endFrac <= startFrac + 0.04F) {
            return;
        }
        int segments = 12;

        float prevX = 0.0F;
        float prevY = 0.0F;
        float prevZ = 0.0F;
        int prevA = 0;

        for (int i = 0; i <= segments; i++) {
            float u = (float) i / segments;
            float f = Mth.lerp(u, startFrac, endFrac);
            float ang = sampleAngle(f, halfArcRad, reverseSweep);
            float env = Mth.sin(u * Mth.PI);

            float radialJitter = signedHash(seed + i * 31) * jitterScale * env;
            float yJitter = signedHash(seed + i * 67 + 17) * (jitterScale * 0.85F) * env;

            float rad = baseRadius + radialJitter;
            float x = Mth.sin(ang) * rad;
            float z = -Mth.cos(ang) * rad;
            float y = yJitter;
            int a = clampAlpha(baseAlpha * env * (0.35F + 0.65F * u));

            if (i > 0) {
                // Vertical + horizontal crossed thin ribbons for crisp 3D spark readability
                vc.addVertex(mat, prevX, prevY + halfWidth, prevZ).setColor(r, g, b, prevA);
                vc.addVertex(mat, x, y + halfWidth, z).setColor(r, g, b, a);
                vc.addVertex(mat, x, y - halfWidth, z).setColor(r, g, b, a);
                vc.addVertex(mat, prevX, prevY - halfWidth, prevZ).setColor(r, g, b, prevA);

                float dx = x - prevX;
                float dz = z - prevZ;
                float len = Mth.sqrt(dx * dx + dz * dz);
                if (len > 1.0E-4F) {
                    float px = (-dz / len) * halfWidth;
                    float pz = (dx / len) * halfWidth;
                    vc.addVertex(mat, prevX + px, prevY, prevZ + pz).setColor(r, g, b, prevA);
                    vc.addVertex(mat, x + px, y, z + pz).setColor(r, g, b, a);
                    vc.addVertex(mat, x - px, y, z - pz).setColor(r, g, b, a);
                    vc.addVertex(mat, prevX - px, prevY, prevZ - pz).setColor(r, g, b, prevA);
                }
            }

            prevX = x;
            prevY = y;
            prevZ = z;
            prevA = a;
        }
    }

    private static void emitDoubleSidedEmissiveQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0, int r0, int g0, int b0, int a0,
            float x1, float y1, float z1, int r1, int g1, int b1, int a1,
            float x2, float y2, float z2, int r2, int g2, int b2, int a2,
            float x3, float y3, float z3, int r3, int g3, int b3, int a3
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(r0, g0, b0, a0).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(r1, g1, b1, a1).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(r2, g2, b2, a2).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
        vc.addVertex(pose, x3, y3, z3).setColor(r3, g3, b3, a3).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);

        vc.addVertex(pose, x3, y3, z3).setColor(r3, g3, b3, a3).setUv(0.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(r2, g2, b2, a2).setUv(1.0F, 1.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(r1, g1, b1, a1).setUv(1.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
        vc.addVertex(pose, x0, y0, z0).setColor(r0, g0, b0, a0).setUv(0.0F, 0.0F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
    }

    private static float sampleAngle(float frac, float halfArcRad, boolean reverseSweep) {
        return reverseSweep
                ? Mth.lerp(frac, halfArcRad, -halfArcRad)
                : Mth.lerp(frac, -halfArcRad, halfArcRad);
    }

    /**
     * Wide fan crescent radial profile: peaks broadly in the forward-mid belly (u ~ 0.68),
     * tapers to a sharp slashing tip at u = 1 and narrows gracefully into the tail at u = 0.
     */
    private static float crescentWidthProfile(float u) {
        float c = Mth.clamp(u, 0.0F, 1.0F);
        float tipTaper = (float) Math.pow(1.0F - c, 0.42);
        float bodyGrowth = (float) Math.pow(c, 0.72);
        return Mth.clamp(bodyGrowth * tipTaper * 2.15F, 0.0F, 1.0F);
    }

    /**
     * Smooth tail dissipation: alpha builds cleanly from 0 at the trailing tail to full brilliance
     * near the leading cutting edge, tapering softly at the extreme tip.
     */
    private static float tailAlphaProfile(float u) {
        float c = Mth.clamp(u, 0.0F, 1.0F);
        float tailFade = (float) Math.pow(c, 1.28);
        float tipSoft = c > 0.90F ? (1.0F - (c - 0.90F) / 0.10F * 0.45F) : 1.0F;
        return Mth.clamp(tailFade * tipSoft, 0.0F, 1.0F);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (inv * inv * inv);
    }

    private static float easeInQuad(float t) {
        float c = Mth.clamp(t, 0.0F, 1.0F);
        return c * c;
    }

    private static float signedHash(int n) {
        int x = n * 0x27D4EB2D;
        x = (x ^ (x >>> 15)) * 0x85EBCA6B;
        x = x ^ (x >>> 13);
        return ((x & 0xFFFF) / 32767.5F) - 1.0F;
    }

    private static int clampAlpha(float alpha) {
        return Mth.clamp((int) (alpha * 255.0F), 0, 255);
    }

    public static final class State extends EntityRenderState {
        int stepIndex;
        float yaw;
        float pitch;
        float sweepAngle = 100.0F;
        float reach = 3.4F;
        boolean isCounter;
        float ageTicks;
        int lifetimeTicks = ThunderCleaveArcEntity.DEFAULT_LIFETIME_TICKS;
        float progress;
        int entitySeed;
        int crackleBucket;
    }
}
