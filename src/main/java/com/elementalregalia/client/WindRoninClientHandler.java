package com.elementalregalia.client;

import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.combat.AttackStep;
import com.elementalregalia.core.combat.SpawnWindSlashVfxPayload;
import com.elementalregalia.core.set.SetTracker;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModNetworking;
import com.elementalregalia.set.thunder.StormJarlPlayerData;
import com.elementalregalia.set.wind.RoninPlayerData;
import com.elementalregalia.set.wind.WindRoninSet;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Client-side networking receivers, directional wind slash arc particles,
 * and double-jump input handling for the Wind Ronin set.
 */
public final class WindRoninClientHandler {
    private static final DustParticleOptions CYAN_SLASH_DUST = new DustParticleOptions(0x38ECFF, 1.15f);
    private static final DustParticleOptions BATTO_FLASH_DUST = new DustParticleOptions(0xA6FFFF, 1.40f);

    private static boolean wasJumpDown = false;
    private static boolean canAirJump = false;

    private WindRoninClientHandler() {
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SyncCombatStatePayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    ClientLevel level = context.client().level;
                    Player targetPlayer = null;
                    if (level != null) {
                        Entity entity = level.getEntity(payload.entityId());
                        if (entity instanceof Player found) {
                            targetPlayer = found;
                        }
                    }
                    if (targetPlayer == null) {
                        targetPlayer = context.client().player;
                    }
                    if (targetPlayer != null) {
                        RoninPlayerData data = ModAttachments.getRoninData(targetPlayer);
                        data.applySyncedState(
                                payload.gustCharges(),
                                payload.comboIndex(),
                                payload.isSheathed(),
                                payload.sheathingTicks(),
                                payload.dashTicksRemaining()
                        );
                        ClientCombatAnimState.onCombatStateSynced(targetPlayer, data);
                    }
                })
        );

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SyncStormStatePayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    ClientLevel level = context.client().level;
                    Player targetPlayer = null;
                    if (level != null) {
                        Entity entity = level.getEntity(payload.entityId());
                        if (entity instanceof Player found) {
                            targetPlayer = found;
                        }
                    }
                    if (targetPlayer == null) {
                        targetPlayer = context.client().player;
                    }
                    if (targetPlayer != null) {
                        StormJarlPlayerData stormData = ModAttachments.getStormData(targetPlayer);
                        stormData.applySyncedState(
                                payload.overloadCharges(),
                                payload.comboIndex(),
                                payload.counterWindowTicks(),
                                payload.slamPendingTicks(),
                                payload.judgementCooldownTicks(),
                                payload.judgementCooldownMaxTicks()
                        );
                    }
                })
        );

        ClientPlayNetworking.registerGlobalReceiver(SpawnWindSlashVfxPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    ClientCombatAnimState.onSlashPayloadReceived(payload, context.client().player);
                    ClientLevel level = context.client().level;
                    if (level != null) {
                        spawnDirectionalSlashArcParticles(level, payload);
                    }
                })
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientCombatAnimState.tick(client);

            LocalPlayer player = client.player;
            if (player != null && !client.isPaused()) {
                ModAttachments.getStormData(player).tickClientTimers();
            }
            if (player == null || client.isPaused() || client.screen != null) {
                canAirJump = false;
                wasJumpDown = false;
                return;
            }

            boolean isJumpDown = client.options.keyJump.isDown();
            if (player.onGround() || player.isInWater() || player.isFallFlying()) {
                canAirJump = false;
                wasJumpDown = isJumpDown;
                return;
            }

            if (!isJumpDown) {
                canAirJump = true;
            }
            if (isJumpDown && !wasJumpDown && canAirJump) {
                if (canAttemptAirJump(player)) {
                    ClientPlayNetworking.send(ModNetworking.AirJumpPayload.INSTANCE);
                }
                canAirJump = false;
            }
            wasJumpDown = isJumpDown;
        });
    }

    /**
     * Renders directional wind-blade arc particles oriented to the attack's yaw, pitch, and roll.
     * Milestone 4 connects this payload to the 3D GeckoLib {@code wind_slash_arc} VFX entity.
     */
    private static void spawnDirectionalSlashArcParticles(ClientLevel level, SpawnWindSlashVfxPayload payload) {
        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density <= 0.0f) {
            return;
        }

        double yawRad = Math.toRadians(payload.yaw());
        double pitchRad = Math.toRadians(payload.pitch());
        double cosPitch = Math.cos(pitchRad);
        Vec3 forward = new Vec3(
                -Math.sin(yawRad) * cosPitch,
                -Math.sin(pitchRad),
                Math.cos(yawRad) * cosPitch
        ).normalize();

        Vec3 worldUp = Math.abs(forward.y) > 0.98
                ? new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad))
                : new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp).normalize();
        Vec3 up = right.cross(forward).normalize();

        Vec3 center = new Vec3(payload.x(), payload.y(), payload.z());
        AttackStep.HitShape shape = payload.hitShape();

        if (shape == AttackStep.HitShape.THRUST) {
            int points = Math.max(4, Math.round(9 * density));
            Vec3 start = center.subtract(forward.scale(0.8));
            for (int i = 0; i <= points; i++) {
                double t = (double) i / points;
                Vec3 pos = start.add(forward.scale(t * 2.2));
                level.addParticle(CYAN_SLASH_DUST, pos.x, pos.y, pos.z, forward.x * 0.08, forward.y * 0.08, forward.z * 0.08);
            }
            level.addParticle(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 0.0, 0.0, 0.0);
            return;
        }

        double rollRad = Math.toRadians(payload.vfxRollDegrees());
        // Tangent axis along the rotated slash plane (0 deg = horizontal right, 90 deg = vertical up)
        Vec3 planeAxis = right.scale(Math.cos(rollRad)).add(up.scale(Math.sin(rollRad))).normalize();

        double arcSpanDeg = shape == AttackStep.HitShape.OVERHEAD_CLEAVE
                ? 115.0
                : Math.max(70.0, Math.min(160.0, payload.sweepAngleDegrees()));
        double halfArcRad = Math.toRadians(arcSpanDeg * 0.5);
        double radius = payload.batto() ? 1.65 : (shape == AttackStep.HitShape.OVERHEAD_CLEAVE ? 1.55 : 1.35);

        // Pivot slightly behind the arc center so the curved crescent bows forward
        Vec3 arcOrigin = center.subtract(forward.scale(radius * 0.72));
        int segments = Math.max(6, Math.round((payload.batto() ? 18 : 13) * density));

        for (int i = 0; i <= segments; i++) {
            double frac = (double) i / segments;
            double theta = -halfArcRad + frac * (halfArcRad * 2.0);
            Vec3 dir = forward.scale(Math.cos(theta)).add(planeAxis.scale(Math.sin(theta)));
            Vec3 pos = arcOrigin.add(dir.scale(radius));

            DustParticleOptions dust = (payload.batto() && (i % 2 == 0)) ? BATTO_FLASH_DUST : CYAN_SLASH_DUST;
            level.addParticle(dust, pos.x, pos.y, pos.z, dir.x * 0.05, dir.y * 0.05, dir.z * 0.05);

            if (i == segments / 2 || (payload.batto() && (i == segments / 4 || i == (segments * 3) / 4))) {
                level.addParticle(ParticleTypes.SWEEP_ATTACK, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
            }
            if (payload.batto() && i % 3 == 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, dir.x * 0.14, dir.y * 0.14, dir.z * 0.14);
            }
        }

        if (shape == AttackStep.HitShape.OVERHEAD_CLEAVE) {
            level.addParticle(ParticleTypes.GUST, center.x, center.y - 0.15, center.z, 0.0, 0.08, 0.0);
        }
    }

    private static boolean canAttemptAirJump(LocalPlayer player) {
        if (player.onGround()
                || player.isInWater()
                || player.isFallFlying()
                || player.getAbilities().flying
                || player.isPassenger()
                || player.onClimbable()
                || player.isSpectator()) {
            return false;
        }
        if (!SetTracker.isWearingSet(player, WindRoninSet.ID)) {
            return false;
        }
        return ModAttachments.getRoninData(player).getGustCharges() >= 1;
    }
}
