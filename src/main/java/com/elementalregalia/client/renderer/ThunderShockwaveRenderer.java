package com.elementalregalia.client.renderer;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.entity.vfx.ThunderShockwaveEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 1.21.4 procedural 3D emissive renderer for {@link ThunderShockwaveEntity} (Juicio del Relámpago
 * & Hachazo del Jarl mini-shockwave):
 * - Replaces the blinding straight column with a crisp 3D zigzag main lightning bolt (6-8 segments
 *   with random 3D offsets) + 2-3 thin forked secondary branches, strictly kept >= 2.6 blocks from
 *   the camera so it never blinds first-person view.
 * - Renders a sleek ground-hugging expanding electric shockwave ring with smooth fade-out and
 *   rising electric spark streaks around the impact epicenter.
 */
public class ThunderShockwaveRenderer extends EntityRenderer<ThunderShockwaveEntity, ThunderShockwaveRenderer.State> {
    private static final ResourceLocation VFX_WHITE = ElementalRegalia.id("textures/entity/thunder_vfx_white.png");
    private static final int RING_SEGMENTS = 36;
    private static final float MIN_CAMERA_BOLT_DISTANCE = 2.65F;

    public ThunderShockwaveRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRender(ThunderShockwaveEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void extractRenderState(ThunderShockwaveEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.maxRadius = entity.getMaxRadius();
        state.charges = entity.getCharges();
        state.isMini = entity.isMini();
        state.seed = entity.getId();

        int lifetime = Math.max(1, entity.getLifetimeTicks());
        float age = entity.tickCount + partialTick;
        state.progress = Mth.clamp(age / lifetime, 0.0F, 1.0F);
        state.crackleBucket = (int) (age * 0.55F);

        // Camera-distance safety: keep the vertical 3D zigzag bolt at least ~2.65 blocks away from eyes
        state.boltOffsetX = 0.0F;
        state.boltOffsetZ = 0.0F;
        if (this.entityRenderDispatcher != null && this.entityRenderDispatcher.camera != null) {
            Vec3 camPos = this.entityRenderDispatcher.camera.getPosition();
            double dx = entity.getX() - camPos.x;
            double dz = entity.getZ() - camPos.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);
            if (horizDist < MIN_CAMERA_BOLT_DISTANCE) {
                double dirX;
                double dirZ;
                if (horizDist > 0.25) {
                    dirX = dx / horizDist;
                    dirZ = dz / horizDist;
                } else {
                    double yawRad = Math.toRadians(entity.getYRot());
                    dirX = -Math.sin(yawRad);
                    dirZ = Math.cos(yawRad);
                }
                double push = MIN_CAMERA_BOLT_DISTANCE - horizDist;
                state.boltOffsetX = (float) (dirX * push);
                state.boltOffsetZ = (float) (dirZ * push);
            }
        }
    }

    @Override
    public void render(State state, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float progress = state.progress;
        float fadeIn = Mth.clamp(progress / 0.08F, 0.0F, 1.0F);
        float fadeOut = progress <= 0.36F
                ? 1.0F
                : (1.0F - Mth.clamp((progress - 0.36F) / 0.64F, 0.0F, 1.0F));
        float ringAlpha = fadeIn * (fadeOut * fadeOut);
        if (ringAlpha <= 0.01F) {
            return;
        }

        float expandEase = easeOutCubic(progress);
        float outerRadius = Mth.lerp(expandEase, state.isMini ? 0.32F : 0.48F, state.maxRadius);
        float innerRadius = outerRadius * (state.isMini ? 0.52F : 0.58F);
        float crownHeight = (state.isMini ? 0.46F : (0.58F + Math.min(0.12F, state.charges * 0.025F)))
                * Mth.lerp(progress, 1.0F, 0.78F);

        VertexConsumer solidVc = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(VFX_WHITE));
        VertexConsumer glowVc = bufferSource.getBuffer(RenderType.lightning());
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // 1. Expanding ground-hugging shockwave ring + volumetric low 3D crown (0.45-0.70 blocks tall)
        renderGroundShockwaveRing(solidVc, pose, outerRadius, innerRadius, crownHeight, ringAlpha * 0.80F);

        // 2. Crisp leading white-gold electric crest + jagged perimeter spark ring
        renderAdditiveRingCrest(glowVc, mat, outerRadius * 0.99F, outerRadius * 0.84F, 0.055F, 255, 246, 204, ringAlpha * 0.78F);
        renderPerimeterElectricRing(
                glowVc, mat, outerRadius * 0.97F, 0.14F,
                0.024F, 124, 232, 255, ringAlpha * 0.76F,
                state.seed ^ (state.crackleBucket * 0x45D9F3B)
        );

        // Secondary trailing ripple for shockwave depth
        if (progress > 0.09F) {
            float trailRadius = outerRadius * 0.68F;
            renderAdditiveRingCrest(glowVc, mat, trailRadius, trailRadius * 0.84F, 0.045F, 255, 184, 48, ringAlpha * 0.48F);
        }

        // 3. Ascending 3D electric sparks drifting upward around the impact point
        renderAscendingSparkStreaks(
                glowVc, mat,
                state.boltOffsetX, state.boltOffsetZ,
                outerRadius, progress, ringAlpha,
                state.isMini ? 5 : (8 + state.charges),
                state.seed
        );

        // 4. Crisp 3D Zigzag Main Lightning Bolt (8-10 segments) + 3-4 thin secondary branches
        float boltFade = 1.0F - Mth.clamp(progress / 0.64F, 0.0F, 1.0F);
        if (boltFade > 0.02F) {
            float boltAlpha = fadeIn * (boltFade * boltFade);
            float boltHeight = state.isMini ? 4.8F : (12.5F + state.charges * 0.9F);
            int segments = state.isMini ? 8 : 10;
            int branchCount = state.isMini ? 3 : 4;
            float baseThickness = state.isMini ? 0.085F : (0.125F + 0.010F * state.charges);
            int boltSeed = state.seed ^ (state.crackleBucket * 0x9E3779B9);

            renderZigzagLightningBolt(
                    solidVc, glowVc, pose, mat,
                    state.boltOffsetX, state.boltOffsetZ,
                    boltHeight, outerRadius, segments, branchCount,
                    baseThickness, boltAlpha, boltSeed
            );
        }
    }

    /**
     * Renders the expanding shockwave with both ground presence and vertical volume (0.45-0.70 blocks tall):
     * - Ground radial disc (#FFF6CC -> #FFB830 -> #D97706 -> transparent).
     * - Low expanding 3D cylinder/crown brightest at the base and fading smoothly to alpha 0 at the top.
     * - Slightly outward-tilted outer electric rim so the wave reads clearly even from low eye-level camera angles.
     */
    private static void renderGroundShockwaveRing(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float outerR,
            float innerR,
            float crownHeight,
            float alpha
    ) {
        float ridgeR = Mth.lerp(0.82F, innerR, outerR);
        float midR = Mth.lerp(0.46F, innerR, outerR);
        float tiltedTopR = outerR * 1.11F;
        float tiltedHeight = crownHeight * 0.82F;

        int aOuter = clampAlpha(alpha * 0.24F);
        int aRidge = clampAlpha(alpha * 0.88F);
        int aMid = clampAlpha(alpha * 0.44F);
        int aCrownBase = clampAlpha(alpha * 0.78F);
        int aCrownMid = clampAlpha(alpha * 0.34F);
        int aTiltedBase = clampAlpha(alpha * 0.62F);

        for (int i = 0; i < RING_SEGMENTS; i++) {
            float a0 = (i * Mth.TWO_PI) / RING_SEGMENTS;
            float a1 = ((i + 1) * Mth.TWO_PI) / RING_SEGMENTS;

            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            // Ground radial disc: outer leading feather -> luminous pale-gold ridge -> amber fade
            emitDoubleSidedQuad(vc, pose,
                    c0 * outerR, 0.04F, s0 * outerR, 255, 246, 204, aOuter,
                    c1 * outerR, 0.04F, s1 * outerR, 255, 246, 204, aOuter,
                    c1 * ridgeR, 0.055F, s1 * ridgeR, 255, 246, 204, aRidge,
                    c0 * ridgeR, 0.055F, s0 * ridgeR, 255, 246, 204, aRidge);

            emitDoubleSidedQuad(vc, pose,
                    c0 * ridgeR, 0.055F, s0 * ridgeR, 255, 184, 48, aRidge,
                    c1 * ridgeR, 0.055F, s1 * ridgeR, 255, 184, 48, aRidge,
                    c1 * midR, 0.045F, s1 * midR, 217, 119, 6, aMid,
                    c0 * midR, 0.045F, s0 * midR, 217, 119, 6, aMid);

            emitDoubleSidedQuad(vc, pose,
                    c0 * midR, 0.045F, s0 * midR, 217, 119, 6, aMid,
                    c1 * midR, 0.045F, s1 * midR, 217, 119, 6, aMid,
                    c1 * innerR, 0.035F, s1 * innerR, 217, 119, 6, 0,
                    c0 * innerR, 0.035F, s0 * innerR, 217, 119, 6, 0);

            // Low expanding vertical 3D crown (2-band alpha gradient: bright base -> golden mid -> 0 at top)
            float yBase = 0.05F;
            float yMid = yBase + crownHeight * 0.42F;
            float yTop = yBase + crownHeight;

            emitDoubleSidedQuad(vc, pose,
                    c0 * ridgeR, yBase, s0 * ridgeR, 255, 246, 204, aCrownBase,
                    c1 * ridgeR, yBase, s1 * ridgeR, 255, 246, 204, aCrownBase,
                    c1 * (ridgeR * 1.03F), yMid, s1 * (ridgeR * 1.03F), 255, 184, 48, aCrownMid,
                    c0 * (ridgeR * 1.03F), yMid, s0 * (ridgeR * 1.03F), 255, 184, 48, aCrownMid);

            emitDoubleSidedQuad(vc, pose,
                    c0 * (ridgeR * 1.03F), yMid, s0 * (ridgeR * 1.03F), 255, 184, 48, aCrownMid,
                    c1 * (ridgeR * 1.03F), yMid, s1 * (ridgeR * 1.03F), 255, 184, 48, aCrownMid,
                    c1 * (ridgeR * 1.06F), yTop, s1 * (ridgeR * 1.06F), 217, 119, 6, 0,
                    c0 * (ridgeR * 1.06F), yTop, s0 * (ridgeR * 1.06F), 217, 119, 6, 0);

            // Slightly outward-tilted outer flared rim (bright at base, fading cleanly to 0 upward)
            emitDoubleSidedQuad(vc, pose,
                    c0 * outerR, yBase, s0 * outerR, 255, 184, 48, aTiltedBase,
                    c1 * outerR, yBase, s1 * outerR, 255, 184, 48, aTiltedBase,
                    c1 * tiltedTopR, yBase + tiltedHeight, s1 * tiltedTopR, 255, 246, 204, 0,
                    c0 * tiltedTopR, yBase + tiltedHeight, s0 * tiltedTopR, 255, 246, 204, 0);
        }
    }

    private static void renderAdditiveRingCrest(
            VertexConsumer vc,
            Matrix4f mat,
            float outerR,
            float innerR,
            float y,
            int r, int g, int b,
            float alpha
    ) {
        int aOut = clampAlpha(alpha);
        for (int i = 0; i < RING_SEGMENTS; i++) {
            float a0 = (i * Mth.TWO_PI) / RING_SEGMENTS;
            float a1 = ((i + 1) * Mth.TWO_PI) / RING_SEGMENTS;

            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            vc.addVertex(mat, c0 * outerR, y, s0 * outerR).setColor(r, g, b, aOut);
            vc.addVertex(mat, c1 * outerR, y, s1 * outerR).setColor(r, g, b, aOut);
            vc.addVertex(mat, c1 * innerR, y, s1 * innerR).setColor(r, g, b, 0);
            vc.addVertex(mat, c0 * innerR, y, s0 * innerR).setColor(r, g, b, 0);
        }
    }

    private static void renderPerimeterElectricRing(
            VertexConsumer vc,
            Matrix4f mat,
            float radius,
            float baseY,
            float halfW,
            int r, int g, int b,
            float alpha,
            int seed
    ) {
        int segs = 28;
        int a = clampAlpha(alpha);
        float firstX = 0.0F;
        float firstY = 0.0F;
        float firstZ = 0.0F;
        float prevX = 0.0F;
        float prevY = 0.0F;
        float prevZ = 0.0F;

        for (int i = 0; i <= segs; i++) {
            int idx = i % segs;
            float ang = (idx * Mth.TWO_PI) / segs;
            float radJitter = signedHash(seed + idx * 29) * 0.14F;
            float yJitter = Math.abs(signedHash(seed + idx * 53 + 7)) * 0.14F;
            float curR = radius + radJitter;
            float x = Mth.cos(ang) * curR;
            float z = Mth.sin(ang) * curR;
            float y = baseY + yJitter;

            if (i == 0) {
                firstX = x;
                firstY = y;
                firstZ = z;
            } else {
                float tx = (i == segs) ? firstX : x;
                float ty = (i == segs) ? firstY : y;
                float tz = (i == segs) ? firstZ : z;
                vc.addVertex(mat, prevX, prevY + halfW, prevZ).setColor(r, g, b, a);
                vc.addVertex(mat, tx, ty + halfW, tz).setColor(r, g, b, a);
                vc.addVertex(mat, tx, ty - halfW, tz).setColor(r, g, b, a);
                vc.addVertex(mat, prevX, prevY - halfW, prevZ).setColor(r, g, b, a);
            }
            prevX = x;
            prevY = y;
            prevZ = z;
        }
    }

    /**
     * Renders a pronounced 3D zigzag main lightning bolt (8-10 segments with guaranteed alternating
     * lateral X/Z kinks so it reads crisply from sky to ground without saturating into a white block)
     * plus 3-4 thin forked secondary branches angling outward toward the shockwave rim.
     */
    private static void renderZigzagLightningBolt(
            VertexConsumer solidVc,
            VertexConsumer glowVc,
            PoseStack.Pose pose,
            Matrix4f mat,
            float centerX,
            float centerZ,
            float height,
            float impactRadius,
            int segments,
            int branchCount,
            float baseThickness,
            float alpha,
            int seed
    ) {
        float[] px = new float[segments + 1];
        float[] py = new float[segments + 1];
        float[] pz = new float[segments + 1];

        // Pronounced lateral zigzag amplitude with alternating polarity so adjacent nodes always kink sharply
        float minKink = Math.min(0.65F, 0.28F + height * 0.028F);
        float maxKink = Math.min(1.45F, 0.56F + height * 0.068F);
        float baseAxisAng = (signedHash(seed + 13) + 1.0F) * Mth.PI;

        for (int i = 0; i <= segments; i++) {
            float t = (float) i / segments; // 0 = ground impact, 1 = sky entry
            if (i == 0) {
                px[i] = centerX;
                py[i] = 0.06F;
                pz[i] = centerZ;
            } else {
                float parity = (i % 2 == 0) ? 1.0F : -1.0F;
                float amp = Mth.lerp(Math.abs(signedHash(seed + i * 37)), minKink, maxKink);
                // Keep sky entry slightly offset too so the top never snaps vertically straight
                float env = (i == segments) ? 0.72F : (0.55F + 0.45F * Mth.sin(t * Mth.PI));
                float segAng = baseAxisAng + signedHash(seed + i * 71 + 19) * 0.85F;
                float lat = parity * amp * env;

                px[i] = centerX + Mth.cos(segAng) * lat;
                py[i] = 0.06F + t * height;
                pz[i] = centerZ + Mth.sin(segAng) * lat;
            }
        }

        // Taper cleanly as bolt fades; thinner translucent golden halo + sharp cream-white core (no white-out block)
        float widthScale = 0.50F + 0.50F * alpha;
        float haloHalf = baseThickness * 0.96F * widthScale;
        float coreHalf = baseThickness * 0.42F * widthScale;

        for (int i = 0; i < segments; i++) {
            float segT = (float) i / segments;
            float heightFade = 1.0F - segT * 0.22F;
            // Translucent emissive golden halo (#FFB830) avoids additive white clipping
            int segHaloA = clampAlpha(alpha * 0.42F * heightFade);
            // Crisp cream-white core (#FFF6CC) with controlled alpha so every kink stays razor-sharp
            int segCoreA = clampAlpha(alpha * 0.78F * heightFade);

            emitTranslucentCrossedBoltSegment(solidVc, pose,
                    px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1],
                    haloHalf, 255, 184, 48, segHaloA);

            emitCrossedBoltSegment(glowVc, mat,
                    px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1],
                    coreHalf, 255, 246, 204, segCoreA);
        }

        // 3-4 thin secondary branches fanning out at angles toward the outer impact rim
        for (int b = 0; b < branchCount; b++) {
            int nodeIdx = Mth.clamp(2 + Math.round((float) b * (segments - 3) / Math.max(1, branchCount - 1)), 2, segments - 1);
            int branchSeed = seed ^ ((b + 1) * 0x27D4EB2D);
            float spreadAngle = (b * Mth.TWO_PI / branchCount) + signedHash(branchSeed + 5) * 0.55F;
            boolean cyanTint = (b % 2 == 0);
            float targetReach = Math.max(1.6F, impactRadius * (0.70F + 0.25F * Math.abs(signedHash(branchSeed + 17))));
            renderSecondaryBranch(
                    glowVc, mat,
                    px[nodeIdx], py[nodeIdx], pz[nodeIdx],
                    centerX + Mth.cos(spreadAngle) * targetReach,
                    centerZ + Mth.sin(spreadAngle) * targetReach,
                    baseThickness * 0.28F * widthScale,
                    cyanTint ? 124 : 255,
                    cyanTint ? 232 : 210,
                    cyanTint ? 255 : 112,
                    alpha * 0.72F,
                    branchSeed
            );
        }
    }

    private static void renderSecondaryBranch(
            VertexConsumer vc,
            Matrix4f mat,
            float startX, float startY, float startZ,
            float targetX, float targetZ,
            float halfThick,
            int r, int g, int b,
            float baseAlpha,
            int seed
    ) {
        float targetY = 0.08F + Math.abs(signedHash(seed + 9)) * 0.65F;
        int subSegs = 4;
        float cx = startX;
        float cy = startY;
        float cz = startZ;

        for (int i = 1; i <= subSegs; i++) {
            float t = (float) i / subSegs;
            float env = Mth.sin(t * Mth.PI);
            float jX = signedHash(seed + i * 29) * 0.36F * env;
            float jY = signedHash(seed + i * 43 + 3) * 0.20F * env;
            float jZ = signedHash(seed + i * 61 + 11) * 0.36F * env;

            float nx = Mth.lerp(t, startX, targetX) + jX;
            float ny = Math.max(0.06F, Mth.lerp(t, startY, targetY) + jY);
            float nz = Mth.lerp(t, startZ, targetZ) + jZ;

            int segAlpha = clampAlpha(baseAlpha * (1.0F - t * 0.68F));
            float segThick = halfThick * (1.0F - t * 0.42F);
            emitCrossedBoltSegment(vc, mat, cx, cy, cz, nx, ny, nz, segThick, r, g, b, segAlpha);

            cx = nx;
            cy = ny;
            cz = nz;
        }
    }

    private static void emitTranslucentCrossedBoltSegment(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float halfW,
            int r, int g, int b, int a
    ) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-4F) {
            return;
        }
        float dirX = dx / len;
        float dirY = dy / len;
        float dirZ = dz / len;

        float refX = Math.abs(dirY) > 0.92F ? 1.0F : 0.0F;
        float refY = Math.abs(dirY) > 0.92F ? 0.0F : 1.0F;
        float refZ = 0.0F;

        float aX = dirY * refZ - dirZ * refY;
        float aY = dirZ * refX - dirX * refZ;
        float aZ = dirX * refY - dirY * refX;
        float aLen = Mth.sqrt(aX * aX + aY * aY + aZ * aZ);
        if (aLen < 1.0E-4F) {
            return;
        }
        aX /= aLen;
        aY /= aLen;
        aZ /= aLen;

        float bX = dirY * aZ - dirZ * aY;
        float bY = dirZ * aX - dirX * aZ;
        float bZ = dirX * aY - dirY * aX;

        emitDoubleSidedQuad(vc, pose,
                x0 + aX * halfW, y0 + aY * halfW, z0 + aZ * halfW, r, g, b, a,
                x1 + aX * halfW, y1 + aY * halfW, z1 + aZ * halfW, r, g, b, a,
                x1 - aX * halfW, y1 - aY * halfW, z1 - aZ * halfW, r, g, b, a,
                x0 - aX * halfW, y0 - aY * halfW, z0 - aZ * halfW, r, g, b, a);

        emitDoubleSidedQuad(vc, pose,
                x0 + bX * halfW, y0 + bY * halfW, z0 + bZ * halfW, r, g, b, a,
                x1 + bX * halfW, y1 + bY * halfW, z1 + bZ * halfW, r, g, b, a,
                x1 - bX * halfW, y1 - bY * halfW, z1 - bZ * halfW, r, g, b, a,
                x0 - bX * halfW, y0 - bY * halfW, z0 - bZ * halfW, r, g, b, a);
    }

    /**
     * Renders crisp thin ascending electric spark streaks rising from around the ground impact zone.
     */
    private static void renderAscendingSparkStreaks(
            VertexConsumer vc,
            Matrix4f mat,
            float centerX,
            float centerZ,
            float ringRadius,
            float progress,
            float baseAlpha,
            int sparkCount,
            int seed
    ) {
        for (int i = 0; i < sparkCount; i++) {
            int s = seed + i * 97;
            float angle = ((i + 0.5F * signedHash(s + 3)) * Mth.TWO_PI) / sparkCount;
            float radialFrac = 0.22F + 0.62F * Math.abs(signedHash(s + 11));
            float r = Math.min(ringRadius * 0.92F, 0.35F + radialFrac * ringRadius);
            float riseSpeed = 1.6F + 1.4F * Math.abs(signedHash(s + 19));

            float x = centerX + Mth.cos(angle) * r + signedHash(s + 29) * 0.15F * progress;
            float z = centerZ + Mth.sin(angle) * r + signedHash(s + 41) * 0.15F * progress;
            float yBottom = 0.08F + progress * riseSpeed;
            float streakLen = 0.22F + 0.20F * (1.0F - progress);
            float yTop = yBottom + streakLen;

            boolean isGold = (i % 2 == 0);
            int cr = isGold ? 255 : 124;
            int cg = isGold ? 216 : 232;
            int cb = isGold ? 112 : 255;
            int a = clampAlpha(baseAlpha * 0.85F * (1.0F - progress * 0.45F));

            emitCrossedBoltSegment(vc, mat, x, yBottom, z, x, yTop, z, 0.020F, cr, cg, cb, a);
        }
    }

    private static void emitCrossedBoltSegment(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float halfW,
            int r, int g, int b, int a
    ) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-4F) {
            return;
        }
        float dirX = dx / len;
        float dirY = dy / len;
        float dirZ = dz / len;

        float refX = Math.abs(dirY) > 0.92F ? 1.0F : 0.0F;
        float refY = Math.abs(dirY) > 0.92F ? 0.0F : 1.0F;
        float refZ = 0.0F;

        float aX = dirY * refZ - dirZ * refY;
        float aY = dirZ * refX - dirX * refZ;
        float aZ = dirX * refY - dirY * refX;
        float aLen = Mth.sqrt(aX * aX + aY * aY + aZ * aZ);
        if (aLen < 1.0E-4F) {
            return;
        }
        aX /= aLen;
        aY /= aLen;
        aZ /= aLen;

        float bX = dirY * aZ - dirZ * aY;
        float bY = dirZ * aX - dirX * aZ;
        float bZ = dirX * aY - dirY * aX;

        // Plane A
        vc.addVertex(mat, x0 + aX * halfW, y0 + aY * halfW, z0 + aZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x1 + aX * halfW, y1 + aY * halfW, z1 + aZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x1 - aX * halfW, y1 - aY * halfW, z1 - aZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x0 - aX * halfW, y0 - aY * halfW, z0 - aZ * halfW).setColor(r, g, b, a);

        // Perpendicular Plane B
        vc.addVertex(mat, x0 + bX * halfW, y0 + bY * halfW, z0 + bZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x1 + bX * halfW, y1 + bY * halfW, z1 + bZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x1 - bX * halfW, y1 - bY * halfW, z1 - bZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x0 - bX * halfW, y0 - bY * halfW, z0 - bZ * halfW).setColor(r, g, b, a);
    }

    private static void emitDoubleSidedQuad(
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

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - (inv * inv * inv);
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
        float maxRadius = 4.0F;
        int charges;
        boolean isMini;
        int seed;
        float progress;
        int crackleBucket;
        float boltOffsetX;
        float boltOffsetZ;
    }
}
