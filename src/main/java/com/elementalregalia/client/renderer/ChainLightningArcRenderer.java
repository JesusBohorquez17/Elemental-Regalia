package com.elementalregalia.client.renderer;

import com.elementalregalia.entity.vfx.ChainLightningArcEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * 1.21.4 procedural 3D jagged lightning bolt renderer for {@link ChainLightningArcEntity}:
 * - Replaces particle placeholders with genuine crossed-plane 3D polygonal zigzag ribbons.
 * - Outer golden glow (#FFD166) + blazing white-gold inner core (#FFF6CC) + forked blue-white tendrils (#7CE8FF).
 */
public class ChainLightningArcRenderer extends EntityRenderer<ChainLightningArcEntity, ChainLightningArcRenderer.State> {
    public ChainLightningArcRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRender(ChainLightningArcEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public void extractRenderState(ChainLightningArcEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.endDx = entity.getEndDx();
        state.endDy = entity.getEndDy();
        state.endDz = entity.getEndDz();
        state.seed = entity.getSeed();
        state.thickness = entity.getThickness();

        int lifetime = Math.max(1, entity.getLifetimeTicks());
        float age = entity.tickCount + partialTick;
        state.progress = Mth.clamp(age / lifetime, 0.0F, 1.0F);
        state.crackleBucket = (int) (age * 0.5F);
    }

    @Override
    public void render(State state, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float dx = state.endDx;
        float dy = state.endDy;
        float dz = state.endDz;
        float dist = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 0.05F) {
            return;
        }

        float fadeOut = 1.0F - Mth.clamp((state.progress - 0.30F) / 0.70F, 0.0F, 1.0F);
        float alpha = fadeOut * fadeOut;
        if (alpha <= 0.01F) {
            return;
        }

        // Orthonormal basis perpendicular to the bolt direction
        float dirX = dx / dist;
        float dirY = dy / dist;
        float dirZ = dz / dist;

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

        int segments = Mth.clamp(Math.round(dist * 2.6F), 6, 16);
        float[] px = new float[segments + 1];
        float[] py = new float[segments + 1];
        float[] pz = new float[segments + 1];

        int activeSeed = state.seed ^ (state.crackleBucket * 0x9E3779B9);
        float maxOffset = Math.min(0.42F, 0.14F + dist * 0.065F);

        for (int i = 0; i <= segments; i++) {
            float t = (float) i / segments;
            float env = Mth.sin(t * Mth.PI);
            float offA = (i == 0 || i == segments) ? 0.0F : signedHash(activeSeed + i * 37) * maxOffset * env;
            float offB = (i == 0 || i == segments) ? 0.0F : signedHash(activeSeed + i * 71 + 13) * maxOffset * env;

            px[i] = dx * t + aX * offA + bX * offB;
            py[i] = dy * t + aY * offA + bY * offB;
            pz[i] = dz * t + aZ * offA + bZ * offB;
        }

        VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();

        float outerHalf = state.thickness * 1.35F;
        float coreHalf = state.thickness * 0.55F;
        int outerAlpha = Mth.clamp((int) (alpha * 175.0F), 0, 255);
        int coreAlpha = Mth.clamp((int) (alpha * 255.0F), 0, 255);

        // Main jagged bolt: golden outer halo (#FFD166) + blazing white-gold core (#FFF6CC)
        for (int i = 0; i < segments; i++) {
            emitCrossedSegment(vc, mat,
                    px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1],
                    aX, aY, aZ, bX, bY, bZ,
                    outerHalf, 255, 209, 102, outerAlpha);

            emitCrossedSegment(vc, mat,
                    px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1],
                    aX, aY, aZ, bX, bY, bZ,
                    coreHalf, 255, 246, 204, coreAlpha);
        }

        // Two crisp forked secondary electric tendrils branching from mid-bolt
        int branchIdx1 = Math.max(1, segments / 3);
        int branchIdx2 = Math.min(segments - 1, (segments * 2) / 3);
        renderForkBranch(vc, mat,
                px[branchIdx1], py[branchIdx1], pz[branchIdx1],
                dirX, dirY, dirZ, aX, aY, aZ, bX, bY, bZ,
                dist * 0.24F, state.thickness * 0.45F,
                124, 232, 255, Mth.clamp((int) (alpha * 210.0F), 0, 255),
                activeSeed ^ 0x13579BDF);

        renderForkBranch(vc, mat,
                px[branchIdx2], py[branchIdx2], pz[branchIdx2],
                dirX, dirY, dirZ, aX, aY, aZ, bX, bY, bZ,
                dist * 0.20F, state.thickness * 0.40F,
                255, 209, 102, Mth.clamp((int) (alpha * 190.0F), 0, 255),
                activeSeed ^ 0x2468ACE1);
    }

    private static void renderForkBranch(
            VertexConsumer vc,
            Matrix4f mat,
            float startX, float startY, float startZ,
            float dirX, float dirY, float dirZ,
            float aX, float aY, float aZ,
            float bX, float bY, float bZ,
            float length,
            float halfThick,
            int r, int g, int b, int baseAlpha,
            int seed
    ) {
        float forkA = signedHash(seed + 3) * 0.9F;
        float forkB = signedHash(seed + 7) * 0.9F;
        float fDirX = dirX * 0.65F + aX * forkA + bX * forkB;
        float fDirY = dirY * 0.65F + aY * forkA + bY * forkB;
        float fDirZ = dirZ * 0.65F + aZ * forkA + bZ * forkB;
        float fLen = Mth.sqrt(fDirX * fDirX + fDirY * fDirY + fDirZ * fDirZ);
        if (fLen < 1.0E-4F) {
            return;
        }
        fDirX /= fLen;
        fDirY /= fLen;
        fDirZ /= fLen;

        int subSegs = 3;
        float cx = startX;
        float cy = startY;
        float cz = startZ;

        for (int i = 1; i <= subSegs; i++) {
            float t = (float) i / subSegs;
            float jA = signedHash(seed + i * 23) * 0.16F;
            float jB = signedHash(seed + i * 41) * 0.16F;
            float nx = startX + fDirX * (length * t) + aX * jA + bX * jB;
            float ny = startY + fDirY * (length * t) + aY * jA + bY * jB;
            float nz = startZ + fDirZ * (length * t) + aZ * jA + bZ * jB;

            int segAlpha = Mth.clamp((int) (baseAlpha * (1.0F - (t * 0.65F))), 0, 255);
            emitCrossedSegment(vc, mat, cx, cy, cz, nx, ny, nz, aX, aY, aZ, bX, bY, bZ,
                    halfThick * (1.0F - t * 0.35F), r, g, b, segAlpha);
            cx = nx;
            cy = ny;
            cz = nz;
        }
    }

    private static void emitCrossedSegment(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float aX, float aY, float aZ,
            float bX, float bY, float bZ,
            float halfW,
            int r, int g, int b, int a
    ) {
        // Plane A
        vc.addVertex(mat, x0 + aX * halfW, y0 + aY * halfW, z0 + aZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x1 + aX * halfW, y1 + aY * halfW, z1 + aZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x1 - aX * halfW, y1 - aY * halfW, z1 - aZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x0 - aX * halfW, y0 - aY * halfW, z0 - aZ * halfW).setColor(r, g, b, a);

        // Perpendicular Plane B for full 3D visibility from every angle
        vc.addVertex(mat, x0 + bX * halfW, y0 + bY * halfW, z0 + bZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x1 + bX * halfW, y1 + bY * halfW, z1 + bZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x1 - bX * halfW, y1 - bY * halfW, z1 - bZ * halfW).setColor(r, g, b, a);
        vc.addVertex(mat, x0 - bX * halfW, y0 - bY * halfW, z0 - bZ * halfW).setColor(r, g, b, a);
    }

    private static float signedHash(int n) {
        int x = n * 0x27D4EB2D;
        x = (x ^ (x >>> 15)) * 0x85EBCA6B;
        x = x ^ (x >>> 13);
        return ((x & 0xFFFF) / 32767.5F) - 1.0F;
    }

    public static final class State extends EntityRenderState {
        float endDx;
        float endDy;
        float endDz;
        int seed;
        float thickness = ChainLightningArcEntity.DEFAULT_THICKNESS;
        float progress;
        int crackleBucket;
    }
}
