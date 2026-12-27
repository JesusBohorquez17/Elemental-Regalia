package com.elementalregalia.client.renderer;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.registry.ModEffects;
import com.elementalregalia.set.ember.SpawnEmberVfxPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * 1.21.4 client-side 3D emissive world VFX renderer for the Ember Ranger (Montaraz de la Brasa):
 * - Renders a pulsing 3D orange runic target sigil (inspired by {@code docs/references/ember_ranger/action.jpg})
 *   over the chest and head of every entity carrying {@link ModEffects#PREY_MARK}, interpolated with
 *   {@code partialTick} and rendered full-bright so targets read clearly even in dark forests or caves.
 * - Renders clean 3D ember shockwave rings, spark streaks, and arcing propagation trails dispatched by
 *   {@link SpawnEmberVfxPayload} without blinding the camera.
 */
public final class EmberVfxWorldRenderer {
    private static final ResourceLocation VFX_WHITE = ElementalRegalia.id("textures/entity/thunder_vfx_white.png");
    private static final DustParticleOptions EMBER_DUST = new DustParticleOptions(0xFF6B1A, 0.90F);
    private static final DustParticleOptions AMBER_DUST = new DustParticleOptions(0xFFB830, 0.72F);

    private static final double MAX_SIGIL_DISTANCE_SQR = 48.0 * 48.0;
    private static final int RING_SEGMENTS = 32;

    private static final Map<Integer, Integer> MARKED_ENTITIES = new HashMap<>();
    private static final List<ActiveEmberVfx> ACTIVE_VFX = new ArrayList<>();

    private EmberVfxWorldRenderer() {
    }

    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(EmberVfxWorldRenderer::onRenderAfterEntities);
        ClientTickEvents.END_CLIENT_TICK.register(EmberVfxWorldRenderer::onClientTick);
    }

    public static void updatePreyMark(int entityId, int durationTicks) {
        if (durationTicks <= 0) {
            MARKED_ENTITIES.remove(entityId);
        } else {
            MARKED_ENTITIES.put(entityId, durationTicks);
        }
    }

    public static void spawnVfx(ClientLevel level, SpawnEmberVfxPayload payload) {
        Vec3 origin = new Vec3(payload.x(), payload.y(), payload.z());
        Vec3 target = new Vec3(payload.targetX(), payload.targetY(), payload.targetZ());
        int seed = level.random.nextInt();

        switch (payload.effectType()) {
            case SpawnEmberVfxPayload.TYPE_FLARE_BURST -> {
                ACTIVE_VFX.add(new ActiveEmberVfx(
                        SpawnEmberVfxPayload.TYPE_FLARE_BURST,
                        origin, target,
                        Math.max(2.0F, payload.radius()),
                        14,
                        seed
                ));
                spawnFlareBurstParticles(level, origin, payload.radius());
            }
            case SpawnEmberVfxPayload.TYPE_MARK_DETONATION -> {
                ACTIVE_VFX.add(new ActiveEmberVfx(
                        SpawnEmberVfxPayload.TYPE_MARK_DETONATION,
                        origin, target,
                        Math.max(1.5F, payload.radius()),
                        10,
                        seed
                ));
                spawnDetonationParticles(level, origin);
            }
            case SpawnEmberVfxPayload.TYPE_MARK_SPREAD -> {
                ACTIVE_VFX.add(new ActiveEmberVfx(
                        SpawnEmberVfxPayload.TYPE_MARK_SPREAD,
                        origin, target,
                        1.0F,
                        12,
                        seed
                ));
                spawnSpreadTrailParticles(level, origin, target);
            }
            default -> {
            }
        }
    }

    public static void clear() {
        MARKED_ENTITIES.clear();
        ACTIVE_VFX.clear();
    }

    private static void onClientTick(Minecraft client) {
        if (client.level == null) {
            clear();
            return;
        }
        if (client.isPaused()) {
            return;
        }

        if (!MARKED_ENTITIES.isEmpty()) {
            Iterator<Map.Entry<Integer, Integer>> it = MARKED_ENTITIES.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<Integer, Integer> entry = it.next();
                int next = entry.getValue() - 1;
                Entity entity = client.level.getEntity(entry.getKey());
                if (next <= 0 || !(entity instanceof LivingEntity living) || !living.isAlive()) {
                    it.remove();
                } else {
                    entry.setValue(next);
                }
            }
        }

        if (!ACTIVE_VFX.isEmpty()) {
            Iterator<ActiveEmberVfx> it = ACTIVE_VFX.iterator();
            while (it.hasNext()) {
                ActiveEmberVfx vfx = it.next();
                vfx.ageTicks++;
                if (vfx.ageTicks >= vfx.lifetimeTicks) {
                    it.remove();
                }
            }
        }
    }

    private static void onRenderAfterEntities(WorldRenderContext context) {
        ClientLevel level = context.world();
        PoseStack poseStack = context.matrixStack();
        MultiBufferSource consumers = context.consumers();
        if (level == null || poseStack == null || consumers == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        boolean hasMarked = !MARKED_ENTITIES.isEmpty()
                || (client.player != null && client.player.hasEffect(ModEffects.PREY_MARK));
        if (!hasMarked && ACTIVE_VFX.isEmpty()) {
            return;
        }

        Camera camera = context.camera();
        Vec3 camPos = camera.getPosition();
        float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
        float timeTicks = level.getGameTime() + partialTick;

        Vector3f camRight = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation());
        Vector3f camUp = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation());

        VertexConsumer solidVc = consumers.getBuffer(RenderType.entityTranslucentEmissive(VFX_WHITE));
        VertexConsumer glowVc = consumers.getBuffer(RenderType.lightning());

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        // 1. Render 3D emissive runic Prey Mark sigils on every marked entity
        boolean firstPerson = client.options.getCameraType().isFirstPerson();
        for (Map.Entry<Integer, Integer> entry : MARKED_ENTITIES.entrySet()) {
            Entity raw = level.getEntity(entry.getKey());
            if (!(raw instanceof LivingEntity target) || !target.isAlive() || target.isInvisible()) {
                continue;
            }
            if (firstPerson && target == client.player) {
                continue;
            }
            renderPreyMarkSigilOnEntity(
                    solidVc, glowVc, pose, mat,
                    target, entry.getValue(),
                    camPos, camRight, camUp,
                    partialTick, timeTicks
            );
        }

        // Also support local player in 3rd-person if marked via /effect give before sync
        if (!firstPerson && client.player != null && client.player.hasEffect(ModEffects.PREY_MARK)
                && !MARKED_ENTITIES.containsKey(client.player.getId())) {
            renderPreyMarkSigilOnEntity(
                    solidVc, glowVc, pose, mat,
                    client.player, 60,
                    camPos, camRight, camUp,
                    partialTick, timeTicks
            );
        }

        // 2. Render active 3D ember bursts, detonations, and mark-spread trails
        for (ActiveEmberVfx vfx : ACTIVE_VFX) {
            float progress = Mth.clamp((vfx.ageTicks + partialTick) / (float) vfx.lifetimeTicks, 0.0F, 1.0F);
            switch (vfx.type) {
                case SpawnEmberVfxPayload.TYPE_FLARE_BURST ->
                        renderFlareBurst3D(solidVc, glowVc, pose, mat, vfx, progress);
                case SpawnEmberVfxPayload.TYPE_MARK_DETONATION ->
                        renderDetonation3D(solidVc, glowVc, pose, mat, vfx, progress);
                case SpawnEmberVfxPayload.TYPE_MARK_SPREAD ->
                        renderSpreadTrail3D(solidVc, glowVc, pose, mat, vfx, progress, camRight, camUp);
                default -> {
                }
            }
        }

        poseStack.popPose();
    }

    /**
     * Renders the 3D emissive orange runic target sigil (chest reticle + compact overhead halo)
     * inspired by {@code docs/references/ember_ranger/action.jpg}, smoothly interpolated with {@code partialTick}.
     */
    private static void renderPreyMarkSigilOnEntity(
            VertexConsumer solidVc,
            VertexConsumer glowVc,
            PoseStack.Pose pose,
            Matrix4f mat,
            LivingEntity target,
            int remainingTicks,
            Vec3 camPos,
            Vector3f camRight,
            Vector3f camUp,
            float partialTick,
            float timeTicks
    ) {
        double ex = Mth.lerp(partialTick, target.xo, target.getX());
        double ey = Mth.lerp(partialTick, target.yo, target.getY());
        double ez = Mth.lerp(partialTick, target.zo, target.getZ());

        double dx = camPos.x - ex;
        double dy = camPos.y - (ey + target.getBbHeight() * 0.58);
        double dz = camPos.z - ez;
        double distSqr = dx * dx + dy * dy + dz * dz;
        if (distSqr > MAX_SIGIL_DISTANCE_SQR || distSqr < 0.09) {
            return;
        }
        double invDist = 1.0 / Math.sqrt(distSqr);
        double toCamX = dx * invDist;
        double toCamY = dy * invDist;
        double toCamZ = dz * invDist;

        float phase = target.getId() * 0.67F;
        float pulse = 0.5F + 0.5F * Mth.sin(timeTicks * 0.22F + phase);
        float expiryFade = remainingTicks < 16 ? Mth.clamp(remainingTicks / 16.0F, 0.25F, 1.0F) : 1.0F;
        float alpha = (0.78F + 0.20F * pulse) * expiryFade;

        // --- A. Chest Runic Reticle (billboarded slightly in front of torso so it never clips) ---
        double chestForward = target.getBbWidth() * 0.54 + 0.14;
        float chestX = (float) (ex + toCamX * chestForward);
        float chestY = (float) (ey + target.getBbHeight() * 0.56 + toCamY * 0.06);
        float chestZ = (float) (ez + toCamZ * chestForward);

        float baseScale = Mth.clamp(target.getBbWidth() * 0.52F, 0.28F, 0.68F);
        float chestRadius = baseScale * (0.95F + 0.08F * pulse);
        float rotAngle = (timeTicks * 0.045F) + phase;

        // Outer rotating segmented runic octagon ring (#FF6B1A)
        renderBillboardSegmentedRing(
                solidVc, pose,
                chestX, chestY, chestZ,
                camRight, camUp,
                chestRadius, chestRadius * 0.78F,
                rotAngle, 8,
                255, 107, 26, clampAlpha(alpha * 0.88F)
        );
        // Inner upright glowing amber diamond (#FFB830 -> #FFF0CC)
        renderBillboardDiamondOutline(
                glowVc, mat,
                chestX, chestY, chestZ,
                camRight, camUp,
                chestRadius * 0.68F, chestRadius * 0.11F,
                255, 184, 48, clampAlpha(alpha * 0.92F)
        );
        // 4 crisp hunter crosshair ticks pointing inward
        renderBillboardCrosshairTicks(
                glowVc, mat,
                chestX, chestY, chestZ,
                camRight, camUp,
                chestRadius * 0.48F, chestRadius * 1.12F, chestRadius * 0.065F,
                255, 240, 204, clampAlpha(alpha * 0.95F)
        );
        // Bright ember core diamond
        renderBillboardFilledDiamond(
                glowVc, mat,
                chestX, chestY, chestZ,
                camRight, camUp,
                chestRadius * 0.18F,
                255, 240, 204, clampAlpha(alpha * 0.96F)
        );

        // --- B. Overhead Compact Runic Halo (readable in dark forests/caves & behind crowds) ---
        float bob = 0.04F * Mth.sin(timeTicks * 0.18F + phase);
        float headX = (float) ex;
        float headY = (float) (ey + target.getBbHeight() + 0.32 + bob);
        float headZ = (float) ez;
        float headRadius = Mth.clamp(target.getBbWidth() * 0.34F, 0.19F, 0.42F) * (0.96F + 0.06F * pulse);

        renderBillboardDiamondOutline(
                solidVc, pose,
                headX, headY, headZ,
                camRight, camUp,
                headRadius, headRadius * 0.24F,
                255, 107, 26, clampAlpha(alpha * 0.90F)
        );
        renderBillboardDiamondOutline(
                glowVc, mat,
                headX, headY, headZ,
                camRight, camUp,
                headRadius * 0.72F, headRadius * 0.12F,
                255, 240, 204, clampAlpha(alpha * 0.95F)
        );
        renderBillboardFilledDiamond(
                glowVc, mat,
                headX, headY, headZ,
                camRight, camUp,
                headRadius * 0.24F,
                255, 184, 48, clampAlpha(alpha * 0.92F)
        );
    }

    private static void renderFlareBurst3D(
            VertexConsumer solidVc,
            VertexConsumer glowVc,
            PoseStack.Pose pose,
            Matrix4f mat,
            ActiveEmberVfx vfx,
            float progress
    ) {
        float fadeIn = Mth.clamp(progress / 0.10F, 0.0F, 1.0F);
        float fadeOut = 1.0F - Mth.clamp((progress - 0.20F) / 0.80F, 0.0F, 1.0F);
        float alpha = fadeIn * fadeOut * fadeOut;
        if (alpha <= 0.01F) {
            return;
        }

        float ease = easeOutCubic(progress);
        float cx = (float) vfx.origin.x;
        float cy = (float) vfx.origin.y;
        float cz = (float) vfx.origin.z;

        float outerR = Mth.lerp(ease, 0.45F, vfx.radius);
        float innerR = outerR * 0.84F;
        float crownH = Mth.lerp(progress, 0.48F, 0.22F);

        // Translucent warm orange-amber expanding scan ring
        renderHorizontalEmberRing(
                solidVc, pose,
                cx, cy, cz,
                outerR, innerR, crownH,
                255, 107, 26, 255, 184, 48,
                alpha * 0.72F
        );
        // Leading bright amber crest
        renderAdditiveHorizontalRing(
                glowVc, mat,
                cx, cy + 0.04F, cz,
                outerR, outerR * 0.90F,
                255, 240, 204,
                alpha * 0.78F
        );
        // Secondary trailing inner echo ring
        if (progress > 0.12F) {
            float trailR = outerR * 0.62F;
            renderAdditiveHorizontalRing(
                    glowVc, mat,
                    cx, cy + 0.02F, cz,
                    trailR, trailR * 0.86F,
                    255, 107, 26,
                    alpha * 0.48F
            );
        }
    }

    private static void renderDetonation3D(
            VertexConsumer solidVc,
            VertexConsumer glowVc,
            PoseStack.Pose pose,
            Matrix4f mat,
            ActiveEmberVfx vfx,
            float progress
    ) {
        float fadeIn = Mth.clamp(progress / 0.12F, 0.0F, 1.0F);
        float fadeOut = 1.0F - Mth.clamp((progress - 0.18F) / 0.82F, 0.0F, 1.0F);
        float alpha = fadeIn * fadeOut * fadeOut;
        if (alpha <= 0.01F) {
            return;
        }

        float ease = easeOutCubic(progress);
        float cx = (float) vfx.origin.x;
        float cy = (float) vfx.origin.y;
        float cz = (float) vfx.origin.z;

        float outerR = Mth.lerp(ease, 0.30F, vfx.radius);
        float innerR = outerR * 0.74F;

        renderHorizontalEmberRing(
                solidVc, pose,
                cx, cy, cz,
                outerR, innerR, 0.34F * (1.0F - progress * 0.35F),
                255, 107, 26, 255, 184, 48,
                alpha * 0.82F
        );
        renderAdditiveHorizontalRing(
                glowVc, mat,
                cx, cy + 0.03F, cz,
                outerR, outerR * 0.84F,
                255, 240, 204,
                alpha * 0.85F
        );

        // 10 crisp 3D outward ember streaks
        int streaks = 10;
        for (int i = 0; i < streaks; i++) {
            int s = vfx.seed + i * 73;
            float yaw = (i * Mth.TWO_PI / streaks) + signedHash(s + 3) * 0.25F;
            float pitch = signedHash(s + 11) * 0.55F;
            float cosP = Mth.cos(pitch);
            float dx = Mth.cos(yaw) * cosP;
            float dy = Mth.sin(pitch) + 0.18F;
            float dz = Mth.sin(yaw) * cosP;

            float headDist = Mth.lerp(ease, 0.22F, vfx.radius * 0.96F);
            float tailDist = Math.max(0.10F, headDist - (0.48F * (1.0F - progress * 0.45F)));
            int a = clampAlpha(alpha * 0.88F);
            emitCrossedSegment(
                    glowVc, mat,
                    cx + dx * tailDist, cy + dy * tailDist, cz + dz * tailDist,
                    cx + dx * headDist, cy + dy * headDist, cz + dz * headDist,
                    0.026F,
                    255, i % 2 == 0 ? 184 : 107, i % 2 == 0 ? 48 : 26, a
            );
        }
    }

    private static void renderSpreadTrail3D(
            VertexConsumer solidVc,
            VertexConsumer glowVc,
            PoseStack.Pose pose,
            Matrix4f mat,
            ActiveEmberVfx vfx,
            float progress,
            Vector3f camRight,
            Vector3f camUp
    ) {
        Vec3 p0 = vfx.origin;
        Vec3 p2 = vfx.target;
        Vec3 mid = p0.add(p2).scale(0.5).add(0.0, 0.65 + Math.min(0.8, p0.distanceTo(p2) * 0.08), 0.0);

        // Luminous arcing ribbon zipping from p0 -> p2
        float headT = Mth.clamp(progress * 1.45F, 0.0F, 1.0F);
        float tailT = Mth.clamp((progress - 0.18F) * 1.25F, 0.0F, headT);
        float trailAlpha = 1.0F - Mth.clamp((progress - 0.55F) / 0.45F, 0.0F, 1.0F);

        int steps = 14;
        if (headT > tailT + 0.01F && trailAlpha > 0.02F) {
            Vec3 prev = evalQuadBezier(p0, mid, p2, tailT);
            for (int i = 1; i <= steps; i++) {
                float frac = (float) i / steps;
                float t = Mth.lerp(frac, tailT, headT);
                Vec3 curr = evalQuadBezier(p0, mid, p2, t);

                float width = Mth.lerp(frac, 0.022F, 0.055F);
                int aOuter = clampAlpha(trailAlpha * frac * 0.82F);
                int aCore = clampAlpha(trailAlpha * frac * 0.95F);

                emitCrossedSegment(
                        glowVc, mat,
                        (float) prev.x, (float) prev.y, (float) prev.z,
                        (float) curr.x, (float) curr.y, (float) curr.z,
                        width, 255, 107, 26, aOuter
                );
                emitCrossedSegment(
                        glowVc, mat,
                        (float) prev.x, (float) prev.y, (float) prev.z,
                        (float) curr.x, (float) curr.y, (float) curr.z,
                        width * 0.48F, 255, 240, 204, aCore
                );
                prev = curr;
            }
        }

        // Arrival sigil flash on the newly marked target
        if (progress > 0.42F) {
            float arrivalP = Mth.clamp((progress - 0.42F) / 0.58F, 0.0F, 1.0F);
            float arrivalAlpha = (1.0F - arrivalP) * (1.0F - arrivalP);
            float r = Mth.lerp(easeOutCubic(arrivalP), 0.18F, 0.85F);
            renderBillboardDiamondOutline(
                    solidVc, pose,
                    (float) p2.x, (float) p2.y, (float) p2.z,
                    camRight, camUp,
                    r, 0.06F,
                    255, 184, 48, clampAlpha(arrivalAlpha * 0.92F)
            );
        }
    }

    // =========================================================================
    // CLEAN PARTICLE HELPERS (non-blinding, density-scaled)
    // =========================================================================

    private static void spawnFlareBurstParticles(ClientLevel level, Vec3 center, float radius) {
        float density = Math.max(0.0F, ModConfig.get().particleDensity);
        if (density <= 0.0F) {
            return;
        }
        int sparkCount = Math.max(8, Math.min(28, Math.round(18 * density)));
        int ashCount = Math.max(4, Math.min(14, Math.round(9 * density)));
        float ringScale = Math.min(radius * 0.25F, 1.8F);

        for (int i = 0; i < sparkCount; i++) {
            double ang = (Math.PI * 2.0 * i) / sparkCount + level.random.nextDouble() * 0.25;
            double spd = (0.14 + level.random.nextDouble() * 0.18) * (ringScale * 0.65);
            double vx = Math.cos(ang) * spd;
            double vz = Math.sin(ang) * spd;
            double vy = 0.03 + level.random.nextDouble() * 0.12;
            level.addParticle(i % 3 == 0 ? ParticleTypes.FLAME : EMBER_DUST, center.x, center.y, center.z, vx, vy, vz);
        }

        // Light ash smoke ring (low opacity, never blinds camera)
        for (int i = 0; i < ashCount; i++) {
            double ang = (Math.PI * 2.0 * i) / ashCount;
            double ox = Math.cos(ang) * 0.45;
            double oz = Math.sin(ang) * 0.45;
            level.addParticle(ParticleTypes.SMOKE, center.x + ox, center.y + 0.1, center.z + oz, ox * 0.18, 0.04, oz * 0.18);
        }
    }

    private static void spawnDetonationParticles(ClientLevel level, Vec3 center) {
        float density = Math.max(0.0F, ModConfig.get().particleDensity);
        if (density <= 0.0F) {
            return;
        }
        int sparkCount = Math.max(6, Math.min(20, Math.round(14 * density)));
        for (int i = 0; i < sparkCount; i++) {
            double ang = (Math.PI * 2.0 * i) / sparkCount + level.random.nextDouble() * 0.3;
            double spd = 0.12 + level.random.nextDouble() * 0.14;
            double vx = Math.cos(ang) * spd;
            double vz = Math.sin(ang) * spd;
            double vy = 0.04 + level.random.nextDouble() * 0.10;
            level.addParticle(i % 2 == 0 ? ParticleTypes.FLAME : AMBER_DUST, center.x, center.y, center.z, vx, vy, vz);
        }
        int smokeCount = Math.max(3, Math.min(8, Math.round(5 * density)));
        for (int i = 0; i < smokeCount; i++) {
            double ang = (Math.PI * 2.0 * i) / smokeCount;
            level.addParticle(ParticleTypes.SMOKE, center.x, center.y, center.z, Math.cos(ang) * 0.08, 0.03, Math.sin(ang) * 0.08);
        }
    }

    private static void spawnSpreadTrailParticles(ClientLevel level, Vec3 from, Vec3 to) {
        float density = Math.max(0.0F, ModConfig.get().particleDensity);
        if (density <= 0.0F) {
            return;
        }
        Vec3 mid = from.add(to).scale(0.5).add(0.0, 0.65, 0.0);
        int samples = Math.max(5, Math.min(16, Math.round(10 * density)));
        for (int i = 0; i <= samples; i++) {
            float t = (float) i / samples;
            Vec3 p = evalQuadBezier(from, mid, to, t);
            level.addParticle(i % 2 == 0 ? EMBER_DUST : ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, 0.0, 0.015, 0.0);
        }
    }

    // =========================================================================
    // 3D GEOMETRY PRIMITIVES
    // =========================================================================

    private static void renderBillboardSegmentedRing(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float cx, float cy, float cz,
            Vector3f right, Vector3f up,
            float outerR, float innerR,
            float rotAngle,
            int segments,
            int r, int g, int b, int a
    ) {
        float arcStep = Mth.TWO_PI / segments;
        float arcSpan = arcStep * 0.68F;
        for (int i = 0; i < segments; i++) {
            float a0 = rotAngle + i * arcStep;
            float a1 = a0 + arcSpan;

            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            float x0 = cx + (right.x * c0 + up.x * s0) * outerR;
            float y0 = cy + (right.y * c0 + up.y * s0) * outerR;
            float z0 = cz + (right.z * c0 + up.z * s0) * outerR;

            float x1 = cx + (right.x * c1 + up.x * s1) * outerR;
            float y1 = cy + (right.y * c1 + up.y * s1) * outerR;
            float z1 = cz + (right.z * c1 + up.z * s1) * outerR;

            float x2 = cx + (right.x * c1 + up.x * s1) * innerR;
            float y2 = cy + (right.y * c1 + up.y * s1) * innerR;
            float z2 = cz + (right.z * c1 + up.z * s1) * innerR;

            float x3 = cx + (right.x * c0 + up.x * s0) * innerR;
            float y3 = cy + (right.y * c0 + up.y * s0) * innerR;
            float z3 = cz + (right.z * c0 + up.z * s0) * innerR;

            emitDoubleSidedTexturedQuad(vc, pose, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a);
        }
    }

    private static void renderBillboardDiamondOutline(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float cx, float cy, float cz,
            Vector3f right, Vector3f up,
            float radius, float thickness,
            int r, int g, int b, int a
    ) {
        float innerR = Math.max(0.01F, radius - thickness);
        float[][] dirs = {{0.0F, 1.0F}, {1.0F, 0.0F}, {0.0F, -1.0F}, {-1.0F, 0.0F}};
        for (int i = 0; i < 4; i++) {
            float[] d0 = dirs[i];
            float[] d1 = dirs[(i + 1) & 3];

            float x0 = cx + (right.x * d0[0] + up.x * d0[1]) * radius;
            float y0 = cy + (right.y * d0[0] + up.y * d0[1]) * radius;
            float z0 = cz + (right.z * d0[0] + up.z * d0[1]) * radius;

            float x1 = cx + (right.x * d1[0] + up.x * d1[1]) * radius;
            float y1 = cy + (right.y * d1[0] + up.y * d1[1]) * radius;
            float z1 = cz + (right.z * d1[0] + up.z * d1[1]) * radius;

            float x2 = cx + (right.x * d1[0] + up.x * d1[1]) * innerR;
            float y2 = cy + (right.y * d1[0] + up.y * d1[1]) * innerR;
            float z2 = cz + (right.z * d1[0] + up.z * d1[1]) * innerR;

            float x3 = cx + (right.x * d0[0] + up.x * d0[1]) * innerR;
            float y3 = cy + (right.y * d0[0] + up.y * d0[1]) * innerR;
            float z3 = cz + (right.z * d0[0] + up.z * d0[1]) * innerR;

            emitDoubleSidedTexturedQuad(vc, pose, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a);
        }
    }

    private static void renderBillboardDiamondOutline(
            VertexConsumer vc,
            Matrix4f mat,
            float cx, float cy, float cz,
            Vector3f right, Vector3f up,
            float radius, float thickness,
            int r, int g, int b, int a
    ) {
        float innerR = Math.max(0.01F, radius - thickness);
        float[][] dirs = {{0.0F, 1.0F}, {1.0F, 0.0F}, {0.0F, -1.0F}, {-1.0F, 0.0F}};
        for (int i = 0; i < 4; i++) {
            float[] d0 = dirs[i];
            float[] d1 = dirs[(i + 1) & 3];

            float x0 = cx + (right.x * d0[0] + up.x * d0[1]) * radius;
            float y0 = cy + (right.y * d0[0] + up.y * d0[1]) * radius;
            float z0 = cz + (right.z * d0[0] + up.z * d0[1]) * radius;

            float x1 = cx + (right.x * d1[0] + up.x * d1[1]) * radius;
            float y1 = cy + (right.y * d1[0] + up.y * d1[1]) * radius;
            float z1 = cz + (right.z * d1[0] + up.z * d1[1]) * radius;

            float x2 = cx + (right.x * d1[0] + up.x * d1[1]) * innerR;
            float y2 = cy + (right.y * d1[0] + up.y * d1[1]) * innerR;
            float z2 = cz + (right.z * d1[0] + up.z * d1[1]) * innerR;

            float x3 = cx + (right.x * d0[0] + up.x * d0[1]) * innerR;
            float y3 = cy + (right.y * d0[0] + up.y * d0[1]) * innerR;
            float z3 = cz + (right.z * d0[0] + up.z * d0[1]) * innerR;

            emitDoubleSidedAdditiveQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a);
        }
    }

    private static void renderBillboardCrosshairTicks(
            VertexConsumer vc,
            Matrix4f mat,
            float cx, float cy, float cz,
            Vector3f right, Vector3f up,
            float innerDist, float outerDist, float halfW,
            int r, int g, int b, int a
    ) {
        float[][] axes = {{1.0F, 0.0F, 0.0F, 1.0F}, {-1.0F, 0.0F, 0.0F, 1.0F}, {0.0F, 1.0F, 1.0F, 0.0F}, {0.0F, -1.0F, 1.0F, 0.0F}};
        for (float[] ax : axes) {
            float dirX = right.x * ax[0] + up.x * ax[1];
            float dirY = right.y * ax[0] + up.y * ax[1];
            float dirZ = right.z * ax[0] + up.z * ax[1];

            float perpX = (right.x * ax[2] + up.x * ax[3]) * halfW;
            float perpY = (right.y * ax[2] + up.y * ax[3]) * halfW;
            float perpZ = (right.z * ax[2] + up.z * ax[3]) * halfW;

            float x0 = cx + dirX * innerDist + perpX;
            float y0 = cy + dirY * innerDist + perpY;
            float z0 = cz + dirZ * innerDist + perpZ;

            float x1 = cx + dirX * outerDist + perpX;
            float y1 = cy + dirY * outerDist + perpY;
            float z1 = cz + dirZ * outerDist + perpZ;

            float x2 = cx + dirX * outerDist - perpX;
            float y2 = cy + dirY * outerDist - perpY;
            float z2 = cz + dirZ * outerDist - perpZ;

            float x3 = cx + dirX * innerDist - perpX;
            float y3 = cy + dirY * innerDist - perpY;
            float z3 = cz + dirZ * innerDist - perpZ;

            emitDoubleSidedAdditiveQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a);
        }
    }

    private static void renderBillboardFilledDiamond(
            VertexConsumer vc,
            Matrix4f mat,
            float cx, float cy, float cz,
            Vector3f right, Vector3f up,
            float radius,
            int r, int g, int b, int a
    ) {
        float x0 = cx + up.x * radius;
        float y0 = cy + up.y * radius;
        float z0 = cz + up.z * radius;

        float x1 = cx + right.x * radius;
        float y1 = cy + right.y * radius;
        float z1 = cz + right.z * radius;

        float x2 = cx - up.x * radius;
        float y2 = cy - up.y * radius;
        float z2 = cz - up.z * radius;

        float x3 = cx - right.x * radius;
        float y3 = cy - right.y * radius;
        float z3 = cz - right.z * radius;

        emitDoubleSidedAdditiveQuad(vc, mat, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a);
    }

    private static void renderHorizontalEmberRing(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float cx, float cy, float cz,
            float outerR, float innerR, float crownH,
            int rOut, int gOut, int bOut,
            int rIn, int gIn, int bIn,
            float alpha
    ) {
        int aRim = clampAlpha(alpha * 0.85F);
        int aBase = clampAlpha(alpha * 0.65F);

        for (int i = 0; i < RING_SEGMENTS; i++) {
            float a0 = (i * Mth.TWO_PI) / RING_SEGMENTS;
            float a1 = ((i + 1) * Mth.TWO_PI) / RING_SEGMENTS;

            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            // Flat expanding ring disc
            emitDoubleSidedGradientQuad(vc, pose,
                    cx + c0 * outerR, cy + 0.04F, cz + s0 * outerR, rIn, gIn, bIn, aRim,
                    cx + c1 * outerR, cy + 0.04F, cz + s1 * outerR, rIn, gIn, bIn, aRim,
                    cx + c1 * innerR, cy + 0.03F, cz + s1 * innerR, rOut, gOut, bOut, 0,
                    cx + c0 * innerR, cy + 0.03F, cz + s0 * innerR, rOut, gOut, bOut, 0);

            // Low vertical translucent ember crown fading cleanly to 0 at top
            float topR = outerR * 1.05F;
            emitDoubleSidedGradientQuad(vc, pose,
                    cx + c0 * outerR, cy + 0.04F, cz + s0 * outerR, rOut, gOut, bOut, aBase,
                    cx + c1 * outerR, cy + 0.04F, cz + s1 * outerR, rOut, gOut, bOut, aBase,
                    cx + c1 * topR, cy + 0.04F + crownH, cz + s1 * topR, rIn, gIn, bIn, 0,
                    cx + c0 * topR, cy + 0.04F + crownH, cz + s0 * topR, rIn, gIn, bIn, 0);
        }
    }

    private static void renderAdditiveHorizontalRing(
            VertexConsumer vc,
            Matrix4f mat,
            float cx, float cy, float cz,
            float outerR, float innerR,
            int r, int g, int b,
            float alpha
    ) {
        int a = clampAlpha(alpha);
        for (int i = 0; i < RING_SEGMENTS; i++) {
            float a0 = (i * Mth.TWO_PI) / RING_SEGMENTS;
            float a1 = ((i + 1) * Mth.TWO_PI) / RING_SEGMENTS;

            float c0 = Mth.cos(a0);
            float s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1);
            float s1 = Mth.sin(a1);

            vc.addVertex(mat, cx + c0 * outerR, cy, cz + s0 * outerR).setColor(r, g, b, a);
            vc.addVertex(mat, cx + c1 * outerR, cy, cz + s1 * outerR).setColor(r, g, b, a);
            vc.addVertex(mat, cx + c1 * innerR, cy, cz + s1 * innerR).setColor(r, g, b, 0);
            vc.addVertex(mat, cx + c0 * innerR, cy, cz + s0 * innerR).setColor(r, g, b, 0);

            vc.addVertex(mat, cx + c0 * innerR, cy, cz + s0 * innerR).setColor(r, g, b, 0);
            vc.addVertex(mat, cx + c1 * innerR, cy, cz + s1 * innerR).setColor(r, g, b, 0);
            vc.addVertex(mat, cx + c1 * outerR, cy, cz + s1 * outerR).setColor(r, g, b, a);
            vc.addVertex(mat, cx + c0 * outerR, cy, cz + s0 * outerR).setColor(r, g, b, a);
        }
    }

    private static void emitCrossedSegment(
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

        emitDoubleSidedAdditiveQuad(vc, mat,
                x0 + aX * halfW, y0 + aY * halfW, z0 + aZ * halfW,
                x1 + aX * halfW, y1 + aY * halfW, z1 + aZ * halfW,
                x1 - aX * halfW, y1 - aY * halfW, z1 - aZ * halfW,
                x0 - aX * halfW, y0 - aY * halfW, z0 - aZ * halfW,
                r, g, b, a);

        emitDoubleSidedAdditiveQuad(vc, mat,
                x0 + bX * halfW, y0 + bY * halfW, z0 + bZ * halfW,
                x1 + bX * halfW, y1 + bY * halfW, z1 + bZ * halfW,
                x1 - bX * halfW, y1 - bY * halfW, z1 - bZ * halfW,
                x0 - bX * halfW, y0 - bY * halfW, z0 - bZ * halfW,
                r, g, b, a);
    }

    private static void emitDoubleSidedTexturedQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a
    ) {
        emitDoubleSidedGradientQuad(vc, pose,
                x0, y0, z0, r, g, b, a,
                x1, y1, z1, r, g, b, a,
                x2, y2, z2, r, g, b, a,
                x3, y3, z3, r, g, b, a);
    }

    private static void emitDoubleSidedGradientQuad(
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

    private static void emitDoubleSidedAdditiveQuad(
            VertexConsumer vc,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            int r, int g, int b, int a
    ) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);

        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a);
    }

    private static Vec3 evalQuadBezier(Vec3 p0, Vec3 p1, Vec3 p2, float t) {
        float u = 1.0F - t;
        double x = u * u * p0.x + 2.0 * u * t * p1.x + t * t * p2.x;
        double y = u * u * p0.y + 2.0 * u * t * p1.y + t * t * p2.y;
        double z = u * u * p0.z + 2.0 * u * t * p1.z + t * t * p2.z;
        return new Vec3(x, y, z);
    }

    private static float easeOutCubic(float t) {
        float inv = 1.0F - Mth.clamp(t, 0.0F, 1.0F);
        return 1.0F - inv * inv * inv;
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

    private static final class ActiveEmberVfx {
        final int type;
        final Vec3 origin;
        final Vec3 target;
        final float radius;
        final int lifetimeTicks;
        final int seed;
        int ageTicks = 0;

        ActiveEmberVfx(int type, Vec3 origin, Vec3 target, float radius, int lifetimeTicks, int seed) {
            this.type = type;
            this.origin = origin;
            this.target = target;
            this.radius = radius;
            this.lifetimeTicks = lifetimeTicks;
            this.seed = seed;
        }
    }
}
