package com.elementalregalia.client;

import com.elementalregalia.client.renderer.EmberVfxWorldRenderer;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.registry.ModNetworking;
import com.elementalregalia.set.ember.EmberRangerPlayerData;
import com.elementalregalia.set.ember.SpawnEmberVfxPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Client-side input controller, bow animation tracker, and state/VFX sync receiver for
 * {@code ember_recurve_bow}:
 * - Left-click quick tap (release < 6 ticks) or partial hold (6..29 ticks): sends {@link ModNetworking.EmberQuickShotPayload}
 *   respecting the 6-tick minimum cadence with no auto-fire while holding.
 * - Left-click hold >= 6 ticks: enters thermal charge up to 30 ticks (1.5s), emitting a subtle sound + ember sparks cue at 30 ticks.
 * - Release at >= 30 ticks: sends {@link ModNetworking.EmberThermalShotPayload}.
 * - Tracks smooth interpolated per-player bow recoil, thermal tension, and Prey Mark evade-leap animations.
 */
public final class EmberRangerClientHandler {
    private static final int CHARGE_ENTER_TICKS = 6;
    private static final int FULL_CHARGE_TICKS = EmberRangerPlayerData.MAX_THERMAL_CHARGE_TICKS;
    private static final long MIN_QUICK_SHOT_INTERVAL_TICKS = 6L;

    private static final int QUICK_RECOIL_DURATION_TICKS = 6;
    private static final int HEAVY_RECOIL_DURATION_TICKS = 8;
    private static final int EVADE_LEAP_DURATION_TICKS = EmberRangerPlayerData.EVADE_LEAP_ANIM_TICKS;

    private static final DustParticleOptions CHARGE_GLOW_DUST = new DustParticleOptions(0xFFB830, 0.70F);

    private static int leftHoldTicks = 0;
    private static boolean wasAttackDown = false;
    private static boolean notifiedChargeReady = false;
    private static boolean sentChargingTrue = false;
    private static long lastLocalQuickShotTick = -1000L;
    private static int localThermalChargeTicks = 0;

    private static final Map<UUID, BowRecoilEntry> ACTIVE_RECOILS = new HashMap<>();
    private static final Map<UUID, BowEvadeEntry> ACTIVE_EVADES = new HashMap<>();
    private static final Map<UUID, Integer> LAST_SYNCED_SHOT_SEQ = new HashMap<>();
    private static final Map<UUID, Integer> LAST_SYNCED_EVADE_TICKS = new HashMap<>();

    private EmberRangerClientHandler() {
    }

    public record BowRecoilSnapshot(float progress, int shotKind) {
    }

    private static final class BowRecoilEntry {
        final int shotKind;
        final int durationTicks;
        int elapsedTicks = 0;
        boolean startedThisTick = true;

        BowRecoilEntry(int shotKind, int durationTicks) {
            this.shotKind = shotKind;
            this.durationTicks = Math.max(1, durationTicks);
        }
    }

    private static final class BowEvadeEntry {
        final int durationTicks;
        int elapsedTicks = 0;
        boolean startedThisTick = true;

        BowEvadeEntry(int durationTicks) {
            this.durationTicks = Math.max(1, durationTicks);
        }
    }

    public static void init() {
        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SyncEmberStatePayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    ClientLevel level = context.client().level;
                    if (level == null) {
                        return;
                    }
                    Entity entity = level.getEntity(payload.entityId());
                    if (entity instanceof Player player) {
                        EmberRangerPlayerData data = ModAttachments.getEmberData(player);
                        boolean isLocal = (player == context.client().player);
                        int thermalTicks = (isLocal && isLocallyCharging())
                                ? localThermalChargeTicks
                                : payload.thermalChargeTicks();
                        data.applyClientSync(
                                payload.shotComboIndex(),
                                payload.ignitedTipsTicks(),
                                thermalTicks,
                                payload.abilityCooldownTicks(),
                                payload.abilityCooldownMaxTicks(),
                                payload.shotEventSeq(),
                                payload.lastShotKind(),
                                payload.evadeLeapTicks()
                        );

                        UUID playerId = player.getUUID();
                        int prevSeq = LAST_SYNCED_SHOT_SEQ.getOrDefault(playerId, payload.shotEventSeq());
                        if (payload.shotEventSeq() != prevSeq && (!isLocal || !ACTIVE_RECOILS.containsKey(playerId))) {
                            triggerBowRecoil(playerId, payload.lastShotKind());
                        }
                        LAST_SYNCED_SHOT_SEQ.put(playerId, payload.shotEventSeq());

                        int prevEvade = LAST_SYNCED_EVADE_TICKS.getOrDefault(playerId, 0);
                        if (payload.evadeLeapTicks() > prevEvade && (!isLocal || !ACTIVE_EVADES.containsKey(playerId))) {
                            triggerBowEvade(playerId);
                        }
                        LAST_SYNCED_EVADE_TICKS.put(playerId, payload.evadeLeapTicks());
                    }
                })
        );

        ClientPlayNetworking.registerGlobalReceiver(ModNetworking.SyncPreyMarkPayload.TYPE, (payload, context) ->
                context.client().execute(() ->
                        EmberVfxWorldRenderer.updatePreyMark(payload.entityId(), payload.durationTicks())
                )
        );

        ClientPlayNetworking.registerGlobalReceiver(SpawnEmberVfxPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    ClientLevel level = context.client().level;
                    if (level != null) {
                        EmberVfxWorldRenderer.spawnVfx(level, payload);
                    }
                })
        );

        ClientTickEvents.END_CLIENT_TICK.register(EmberRangerClientHandler::onEndClientTick);
    }

    /**
     * Called from {@code MinecraftMixin} when {@code startAttack()} is intercepted while holding
     * {@code ember_recurve_bow}, guaranteeing ultra-fast single-tick FPS taps are never missed.
     */
    public static void onLeftClickPressed() {
        wasAttackDown = true;
    }

    /**
     * Triggered locally on right-click activation of "Marca de Presa" for zero-latency 1P/3P tilt.
     */
    public static void onLocalEvadeActivated() {
        LocalPlayer local = Minecraft.getInstance().player;
        if (local != null) {
            triggerBowEvade(local.getUUID());
            resetLocalState(local, Minecraft.getInstance().getConnection() != null);
        }
    }

    public static int getLocalThermalChargeTicks() {
        return localThermalChargeTicks;
    }

    public static boolean isLocallyCharging() {
        return leftHoldTicks >= CHARGE_ENTER_TICKS;
    }

    /**
     * Samples normalized thermal charge tension {@code [0..1]} smoothly interpolated with {@code partialTick}.
     */
    public static float sampleBowCharge(@Nullable Player player, float partialTick) {
        if (player == null || !player.getMainHandItem().is(ModItems.EMBER_RECURVE_BOW)) {
            return 0.0F;
        }
        LocalPlayer local = Minecraft.getInstance().player;
        if (player == local) {
            if (!isLocallyCharging()) {
                return 0.0F;
            }
            float raw = (leftHoldTicks - CHARGE_ENTER_TICKS) + Mth.clamp(partialTick, 0.0F, 1.0F);
            return Mth.clamp(raw / (float) (FULL_CHARGE_TICKS - CHARGE_ENTER_TICKS), 0.0F, 1.0F);
        }
        EmberRangerPlayerData data = ModAttachments.getEmberData(player);
        int ticks = data.getThermalChargeTicks();
        if (ticks <= 0) {
            return 0.0F;
        }
        return Mth.clamp((ticks - CHARGE_ENTER_TICKS + 1) / (float) (FULL_CHARGE_TICKS - CHARGE_ENTER_TICKS), 0.05F, 1.0F);
    }

    @Nullable
    public static BowRecoilSnapshot sampleBowRecoil(@Nullable UUID playerId, float partialTick) {
        if (playerId == null) {
            return null;
        }
        BowRecoilEntry entry = ACTIVE_RECOILS.get(playerId);
        if (entry == null) {
            return null;
        }
        float t = Mth.clamp((entry.elapsedTicks + Mth.clamp(partialTick, 0.0F, 1.0F)) / (float) entry.durationTicks, 0.0F, 1.0F);
        return new BowRecoilSnapshot(t, entry.shotKind);
    }

    public static float sampleBowEvade(@Nullable UUID playerId, float partialTick) {
        if (playerId == null) {
            return -1.0F;
        }
        BowEvadeEntry entry = ACTIVE_EVADES.get(playerId);
        if (entry == null) {
            return -1.0F;
        }
        return Mth.clamp((entry.elapsedTicks + Mth.clamp(partialTick, 0.0F, 1.0F)) / (float) entry.durationTicks, 0.0F, 1.0F);
    }

    private static void triggerBowRecoil(UUID playerId, int shotKind) {
        int duration = shotKind == EmberRangerPlayerData.SHOT_KIND_QUICK
                ? QUICK_RECOIL_DURATION_TICKS
                : HEAVY_RECOIL_DURATION_TICKS;
        ACTIVE_RECOILS.put(playerId, new BowRecoilEntry(shotKind, duration));
    }

    private static void triggerBowEvade(UUID playerId) {
        ACTIVE_EVADES.put(playerId, new BowEvadeEntry(EVADE_LEAP_DURATION_TICKS));
    }

    private static void onEndClientTick(Minecraft client) {
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        if (player == null || level == null) {
            resetLocalState(null, false);
            clearTransientAnimations();
            return;
        }

        if (!client.isPaused()) {
            advanceBowAnimations();
            spawnIgnitedAmbientParticles(client, level, player);
        }

        boolean canShootBow = !player.isSpectator()
                && client.screen == null
                && player.getMainHandItem().is(ModItems.EMBER_RECURVE_BOW);

        if (!canShootBow) {
            resetLocalState(player, client.getConnection() != null);
            return;
        }

        boolean attackDown = client.options.keyAttack.isDown();
        long gameTime = level.getGameTime();
        EmberRangerPlayerData localData = ModAttachments.getEmberData(player);

        if (attackDown) {
            leftHoldTicks++;
            wasAttackDown = true;

            if (leftHoldTicks >= CHARGE_ENTER_TICKS) {
                localThermalChargeTicks = Math.min(FULL_CHARGE_TICKS, leftHoldTicks);
                localData.setThermalChargeTicks(localThermalChargeTicks);

                if (!sentChargingTrue) {
                    sentChargingTrue = true;
                    ClientPlayNetworking.send(new ModNetworking.EmberChargeStatePayload(true));
                }

                if (leftHoldTicks < FULL_CHARGE_TICKS && leftHoldTicks % 4 == 0) {
                    spawnSubtleChargeSpark(level, player, false);
                } else if (leftHoldTicks == FULL_CHARGE_TICKS && !notifiedChargeReady) {
                    notifiedChargeReady = true;
                    player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.55f, 1.50f);
                    player.playSound(SoundEvents.FIRECHARGE_USE, 0.28f, 1.80f);
                    spawnSubtleChargeSpark(level, player, true);
                } else if (leftHoldTicks > FULL_CHARGE_TICKS && leftHoldTicks % 6 == 0) {
                    spawnSubtleChargeSpark(level, player, false);
                }
            } else {
                localThermalChargeTicks = 0;
                localData.setThermalChargeTicks(0);
            }
        } else if (wasAttackDown) {
            int held = leftHoldTicks;
            int predictedStep = localData.getShotComboIndex();
            resetLocalState(player, true);

            if (held >= FULL_CHARGE_TICKS) {
                triggerBowRecoil(player.getUUID(), EmberRangerPlayerData.SHOT_KIND_THERMAL);
                ClientPlayNetworking.send(ModNetworking.EmberThermalShotPayload.INSTANCE);
            } else if ((gameTime - lastLocalQuickShotTick) >= MIN_QUICK_SHOT_INTERVAL_TICKS) {
                lastLocalQuickShotTick = gameTime;
                int kind = predictedStep == 4
                        ? EmberRangerPlayerData.SHOT_KIND_FINISHER
                        : EmberRangerPlayerData.SHOT_KIND_QUICK;
                triggerBowRecoil(player.getUUID(), kind);
                ClientPlayNetworking.send(ModNetworking.EmberQuickShotPayload.INSTANCE);
            }
        }
    }

    private static void advanceBowAnimations() {
        if (!ACTIVE_RECOILS.isEmpty()) {
            Iterator<Map.Entry<UUID, BowRecoilEntry>> it = ACTIVE_RECOILS.entrySet().iterator();
            while (it.hasNext()) {
                BowRecoilEntry entry = it.next().getValue();
                if (entry.startedThisTick) {
                    entry.startedThisTick = false;
                    continue;
                }
                entry.elapsedTicks++;
                if (entry.elapsedTicks >= entry.durationTicks) {
                    it.remove();
                }
            }
        }

        if (!ACTIVE_EVADES.isEmpty()) {
            Iterator<Map.Entry<UUID, BowEvadeEntry>> it = ACTIVE_EVADES.entrySet().iterator();
            while (it.hasNext()) {
                BowEvadeEntry entry = it.next().getValue();
                if (entry.startedThisTick) {
                    entry.startedThisTick = false;
                    continue;
                }
                entry.elapsedTicks++;
                if (entry.elapsedTicks >= entry.durationTicks) {
                    it.remove();
                }
            }
        }
    }

    private static void clearTransientAnimations() {
        ACTIVE_RECOILS.clear();
        ACTIVE_EVADES.clear();
        LAST_SYNCED_SHOT_SEQ.clear();
        LAST_SYNCED_EVADE_TICKS.clear();
    }

    private static void resetLocalState(@Nullable LocalPlayer player, boolean sendStopCharge) {
        if (sentChargingTrue && sendStopCharge) {
            ClientPlayNetworking.send(new ModNetworking.EmberChargeStatePayload(false));
        }
        leftHoldTicks = 0;
        wasAttackDown = false;
        notifiedChargeReady = false;
        sentChargingTrue = false;
        localThermalChargeTicks = 0;
        if (player != null) {
            ModAttachments.getEmberData(player).setThermalChargeTicks(0);
        }
    }

    private static void spawnIgnitedAmbientParticles(Minecraft client, ClientLevel level, LocalPlayer localPlayer) {
        long gameTime = level.getGameTime();
        if (gameTime % 5L != 0L) {
            return;
        }
        boolean firstPerson = client.options.getCameraType().isFirstPerson();
        for (Player target : level.players()) {
            if (!target.isAlive() || target.isSpectator() || target.isInvisible()) {
                continue;
            }
            // Never spawn ambient flames around the local player in first-person camera
            if (firstPerson && target == localPlayer) {
                continue;
            }
            if (ModAttachments.getEmberData(target).getIgnitedTipsTicks() <= 0) {
                continue;
            }
            double angle = (gameTime * 0.25) + (target.getId() * 1.13);
            double radius = 0.50 + level.random.nextDouble() * 0.14;
            double px = target.getX() + Math.cos(angle) * radius;
            double pz = target.getZ() + Math.sin(angle) * radius;
            // Strictly waist/feet height (y + 0.15 .. y + 0.92), never near head/camera
            double py = target.getY() + 0.15 + level.random.nextDouble() * 0.77;
            level.addParticle(ParticleTypes.SMALL_FLAME, px, py, pz, 0.0, 0.012, 0.0);
        }
    }

    private static void spawnSubtleChargeSpark(ClientLevel level, LocalPlayer player, boolean readyBurst) {
        if (Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            return;
        }
        Vec3 look = player.getLookAngle();
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() > 1.0e-4) {
            right = right.normalize().scale(0.32);
        } else {
            right = Vec3.ZERO;
        }
        Vec3 bowPos = player.position().add(0.0, 0.92, 0.0).add(look.scale(0.65)).add(right);

        if (readyBurst) {
            for (int i = 0; i < 2; i++) {
                double angle = (Math.PI * i) + level.random.nextDouble();
                level.addParticle(ParticleTypes.SMALL_FLAME, bowPos.x, bowPos.y, bowPos.z,
                        Math.cos(angle) * 0.025, 0.015, Math.sin(angle) * 0.025);
            }
            level.addParticle(CHARGE_GLOW_DUST, bowPos.x, bowPos.y, bowPos.z, 0.0, 0.01, 0.0);
        } else {
            level.addParticle(ParticleTypes.SMALL_FLAME, bowPos.x, bowPos.y, bowPos.z, 0.0, 0.010, 0.0);
        }
    }
}
