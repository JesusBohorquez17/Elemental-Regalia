package com.elementalregalia.set.wind;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.entity.vfx.CycloneVortexEntity;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModEntities;
import com.elementalregalia.registry.ModNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the Typhoon Whisper active ability: "Tajo de Ciclón" (Cyclone Slash).
 *
 * Phase 1 (0–4 ticks): Iai preparation stance (brief slowness, sheathingTicks = 4, metallic koiguchi click).
 * Phase 2 (4–7 ticks): Safe ClipContext raycasted 7-block straight dash, invulnerability during dash + 5 extra ticks,
 *                      strikes enemies within 1.8 blocks (4.0 physical damage + vy = 0.35), marks hit targets.
 * Phase 3 (+10 ticks after dash, if gustCharges >= 1): Consumes all charges (N), schedules DelayedCycloneSlash
 *                      for 2.5 * N elemental damage (partial armor penetration) + Levitation III (16 ticks).
 */
public final class CycloneSlashHandler {
    private static final int DEFAULT_IAI_PREP_TICKS = 4;
    private static final int SHEATHED_IAI_PREP_TICKS = 2;
    private static final int DASH_DURATION_TICKS = 3;
    private static final int POST_DASH_EXTRA_INVULNERABLE_TICKS = 5;
    private static final int DELAYED_BURST_TICKS = 10;
    private static final double DASH_HIT_RADIUS = 1.8;
    private static final double DASH_WALL_PULLBACK = 0.5;
    private static final double DASH_CHEST_HEIGHT = 0.9;
    private static final double DASH_HEAD_HEIGHT = 1.6;
    private static final double DASH_TARGET_LAUNCH_VY = 0.35;
    private static final int BURST_LEVITATION_TICKS = 16;
    private static final int BURST_LEVITATION_AMPLIFIER = 2; // Levitation III

    private static final DustParticleOptions CYAN_CYCLONE_DUST = new DustParticleOptions(0x33F0FF, 1.35f);

    private static final Map<UUID, ActiveCycloneCast> ACTIVE_CASTS = new HashMap<>();
    private static final List<DelayedCycloneSlash> DELAYED_SLASHES = new ArrayList<>();

    private CycloneSlashHandler() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(CycloneSlashHandler::onServerTick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ACTIVE_CASTS.remove(handler.player.getUUID())
        );
        ElementalRegalia.LOGGER.debug("Registered Cyclone Slash active ability handler.");
    }

    public static boolean isCasting(ServerPlayer player) {
        return player != null && ACTIVE_CASTS.containsKey(player.getUUID());
    }

    /**
     * Attempts to trigger Cyclone Slash on server right-click with Typhoon Whisper.
     */
    public static boolean tryActivate(ServerPlayer player, ItemStack weaponStack) {
        if (!WindRoninSet.INSTANCE.canUseActiveAbility(player)) {
            return false;
        }
        if (player.getCooldowns().isOnCooldown(weaponStack)) {
            return false;
        }
        if (ACTIVE_CASTS.containsKey(player.getUUID())) {
            return false;
        }

        RoninPlayerData data = ModAttachments.getRoninData(player);
        int cooldownTicks = Math.max(20, ModConfig.get().cycloneSlashCooldownTicks);
        player.getCooldowns().addCooldown(weaponStack, cooldownTicks);

        // Phase 1: Iai preparation (4 ticks default; reduced to 2 ticks if already sheathed)
        int prepTicks = data.isSheathed() ? SHEATHED_IAI_PREP_TICKS : DEFAULT_IAI_PREP_TICKS;
        data.setSheathingTicks(prepTicks);
        data.setSheathed(true);
        data.setLastKatanaActionTick(player.serverLevel().getGameTime());

        player.addEffect(new MobEffectInstance(
                MobEffects.MOVEMENT_SLOWDOWN,
                prepTicks + 2,
                3,
                false,
                false,
                false
        ));

        ServerLevel level = player.serverLevel();
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_IRON.value(),
                SoundSource.PLAYERS,
                1.0f,
                1.8f
        );

        ACTIVE_CASTS.put(player.getUUID(), new ActiveCycloneCast(
                player.getUUID(),
                level.dimension(),
                prepTicks
        ));
        ModNetworking.syncCombatState(player);
        return true;
    }

    private static void onServerTick(MinecraftServer server) {
        tickActiveCasts(server);
        tickDelayedSlashes(server);
    }

    private static void tickActiveCasts(MinecraftServer server) {
        if (ACTIVE_CASTS.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<UUID, ActiveCycloneCast>> iterator = ACTIVE_CASTS.entrySet().iterator();
        while (iterator.hasNext()) {
            ActiveCycloneCast cast = iterator.next().getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(cast.playerId);

            if (player == null || !player.isAlive() || player.serverLevel().dimension() != cast.dimension) {
                if (player != null) {
                    RoninPlayerData data = ModAttachments.getRoninData(player);
                    data.setSheathingTicks(0);
                    data.setDashTicksRemaining(0);
                    ModNetworking.syncCombatState(player);
                }
                iterator.remove();
                continue;
            }

            RoninPlayerData data = ModAttachments.getRoninData(player);

            // Phase 1 countdown
            if (cast.prepTicksRemaining > 0) {
                cast.prepTicksRemaining--;
                data.setSheathingTicks(cast.prepTicksRemaining);

                if (cast.prepTicksRemaining == 0) {
                    beginDashPhase(player, data, cast);
                }
                continue;
            }

            // Phase 2 dash progression
            if (cast.dashTicksRemaining > 0) {
                advanceDashTick(player, data, cast);
                if (cast.dashTicksRemaining <= 0) {
                    finishDashPhase(player, data, cast);
                    iterator.remove();
                }
            } else {
                iterator.remove();
            }
        }
    }

    private static void beginDashPhase(ServerPlayer player, RoninPlayerData data, ActiveCycloneCast cast) {
        ServerLevel level = player.serverLevel();
        Vec3 startPos = player.position();
        Vec3 dashDir = computeDashDirection(player);
        double maxDistance = Math.max(1.0, ModConfig.get().cycloneDashDistance);
        Vec3 endPos = computeSafeDashDestination(level, player, startPos, dashDir, maxDistance);

        cast.dashStart = startPos;
        cast.dashEnd = endPos;
        cast.lastTickPos = startPos;
        cast.dashDir = dashDir;
        cast.dashTicksRemaining = DASH_DURATION_TICKS;
        cast.dashStep = 0;

        data.setSheathed(false);
        data.setSheathingTicks(0);
        data.setDashTicksRemaining(DASH_DURATION_TICKS);
        data.setInvulnerableTicks(DASH_DURATION_TICKS + POST_DASH_EXTRA_INVULNERABLE_TICKS);

        level.playSound(
                null,
                startPos.x, startPos.y, startPos.z,
                SoundEvents.TRIDENT_RIPTIDE_2.value(),
                SoundSource.PLAYERS,
                1.0f,
                1.2f
        );
        level.playSound(
                null,
                startPos.x, startPos.y, startPos.z,
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS,
                1.0f,
                1.3f
        );

        ModNetworking.syncCombatState(player);
    }

    private static void advanceDashTick(ServerPlayer player, RoninPlayerData data, ActiveCycloneCast cast) {
        ServerLevel level = player.serverLevel();
        Vec3 segStart = cast.lastTickPos;

        cast.dashStep++;
        double progress = Math.min(1.0, (double) cast.dashStep / DASH_DURATION_TICKS);
        Vec3 nextPos = cast.dashStart.lerp(cast.dashEnd, progress);

        player.teleportTo(nextPos.x, nextPos.y, nextPos.z);
        player.resetFallDistance();

        // Detect and hit enemy LivingEntities within 1.8 blocks of the full traversed segment
        hitEnemiesAlongSegment(level, player, segStart, nextPos, cast.markedTargetIds);
        spawnDashTrailParticles(level, segStart, nextPos);

        cast.lastTickPos = nextPos;
        cast.dashTicksRemaining--;
        data.setDashTicksRemaining(cast.dashTicksRemaining);
    }

    private static void finishDashPhase(ServerPlayer player, RoninPlayerData data, ActiveCycloneCast cast) {
        // Small residual horizontal exit velocity + guaranteed 5 extra ticks of invulnerability after finishing
        Vec3 horizDir = new Vec3(cast.dashDir.x, 0.0, cast.dashDir.z);
        Vec3 exitVel = horizDir.lengthSqr() > 1.0E-4
                ? horizDir.normalize().scale(0.32)
                : Vec3.ZERO;
        player.setDeltaMovement(exitVel.x, Math.max(0.06, cast.dashDir.y * 0.25), exitVel.z);
        player.hurtMarked = true;
        player.resetFallDistance();

        data.setSheathed(false);
        data.setSheathingTicks(0);
        data.setDashTicksRemaining(0);
        data.setLastKatanaActionTick(player.serverLevel().getGameTime());
        data.setInvulnerableTicks(Math.max(data.getInvulnerableTicks(), POST_DASH_EXTRA_INVULNERABLE_TICKS));

        // Phase 3: schedule DelayedCycloneSlash only if player had N >= 1 Gust Charges
        int consumedCharges = data.consumeAllGustCharges();
        if (consumedCharges >= 1) {
            WindRoninMechanics.refreshAttackSpeedModifier(player);
            DELAYED_SLASHES.add(new DelayedCycloneSlash(
                    player.getUUID(),
                    player.serverLevel().dimension(),
                    cast.dashStart,
                    cast.dashEnd,
                    new HashSet<>(cast.markedTargetIds),
                    consumedCharges,
                    DELAYED_BURST_TICKS
            ));
        }

        ModNetworking.syncCombatState(player);
    }

    /**
     * Resolves the dash direction from the player's look vector, flattening to horizontal
     * when the player is looking slightly downward (or downward while grounded) so the dash
     * does not dig into the floor.
     */
    private static Vec3 computeDashDirection(ServerPlayer player) {
        Vec3 rawLook = player.getLookAngle().normalize();
        boolean flattenToHorizontal = (player.onGround() && rawLook.y < 0.0)
                || (rawLook.y < 0.0 && rawLook.y > -0.35);
        if (!flattenToHorizontal) {
            return rawLook;
        }

        Vec3 horizontal = new Vec3(rawLook.x, 0.0, rawLook.z);
        if (horizontal.lengthSqr() > 1.0E-4) {
            return horizontal.normalize();
        }

        double yawRad = Math.toRadians(player.getYRot());
        return new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
    }

    /**
     * Uses ClipContext.Block.COLLIDER raycasts from chest (y+0.9) and head (y+1.6) height
     * to ignore non-collidable foliage (grass, flowers) and pulls back 0.5 blocks on solid hits
     * so the player never gets stuck inside walls.
     */
    private static Vec3 computeSafeDashDestination(
            ServerLevel level,
            ServerPlayer player,
            Vec3 startPos,
            Vec3 dashDir,
            double maxDistance
    ) {
        Vec3 chestStart = startPos.add(0.0, DASH_CHEST_HEIGHT, 0.0);
        Vec3 chestEnd = chestStart.add(dashDir.scale(maxDistance));
        BlockHitResult chestHit = level.clip(new ClipContext(
                chestStart, chestEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));

        Vec3 headStart = startPos.add(0.0, DASH_HEAD_HEIGHT, 0.0);
        Vec3 headEnd = headStart.add(dashDir.scale(maxDistance));
        BlockHitResult headHit = level.clip(new ClipContext(
                headStart, headEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player
        ));

        double allowedDistance = maxDistance;
        boolean hitSolid = false;

        if (chestHit.getType() != HitResult.Type.MISS) {
            double hitDist = chestStart.distanceTo(chestHit.getLocation());
            if (hitDist < allowedDistance) {
                allowedDistance = hitDist;
                hitSolid = true;
            }
        }
        if (headHit.getType() != HitResult.Type.MISS) {
            double hitDist = headStart.distanceTo(headHit.getLocation());
            if (hitDist < allowedDistance) {
                allowedDistance = hitDist;
                hitSolid = true;
            }
        }

        if (hitSolid) {
            allowedDistance = Math.max(0.0, allowedDistance - DASH_WALL_PULLBACK);
        }

        Vec3 candidate = startPos.add(dashDir.scale(allowedDistance));
        AABB baseBox = player.getBoundingBox();

        // Allow stepping cleanly over half-slabs at the destination without cutting dash distance
        if (!level.noCollision(player, baseBox.move(candidate.subtract(startPos)))) {
            Vec3 stepped = candidate.add(0.0, 0.55, 0.0);
            if (level.noCollision(player, baseBox.move(stepped.subtract(startPos)))) {
                return stepped;
            }
            while (allowedDistance > 0.0 && !level.noCollision(player, baseBox.move(candidate.subtract(startPos)))) {
                allowedDistance = Math.max(0.0, allowedDistance - 0.25);
                candidate = startPos.add(dashDir.scale(allowedDistance));
            }
        }

        return candidate;
    }

    private static void hitEnemiesAlongSegment(
            ServerLevel level,
            ServerPlayer attacker,
            Vec3 segStart,
            Vec3 segEnd,
            Set<UUID> markedTargetIds
    ) {
        AABB searchBox = new AABB(segStart, segEnd).inflate(DASH_HIT_RADIUS + 1.0);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> entity != attacker
                        && entity.isAlive()
                        && !entity.isSpectator()
                        && !attacker.isAlliedTo(entity)
                        && !markedTargetIds.contains(entity.getUUID())
        );

        if (candidates.isEmpty()) {
            return;
        }

        Vec3 rayStart = segStart.add(0.0, 0.9, 0.0);
        Vec3 rayEnd = segEnd.add(0.0, 0.9, 0.0);
        float dashDamage = Math.max(0.0f, ModConfig.get().cycloneDashDamage);
        DamageSource damageSource = level.damageSources().playerAttack(attacker);

        for (LivingEntity target : candidates) {
            Vec3 targetCenter = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            double distance = distanceToSegment(targetCenter, rayStart, rayEnd);
            if (distance <= DASH_HIT_RADIUS + target.getBbWidth() * 0.5) {
                markedTargetIds.add(target.getUUID());
                target.hurtServer(level, damageSource, dashDamage);

                Vec3 vel = target.getDeltaMovement();
                target.setDeltaMovement(vel.x, Math.max(vel.y, DASH_TARGET_LAUNCH_VY), vel.z);
                target.hurtMarked = true;
            }
        }
    }

    private static void tickDelayedSlashes(MinecraftServer server) {
        if (DELAYED_SLASHES.isEmpty()) {
            return;
        }

        Iterator<DelayedCycloneSlash> iterator = DELAYED_SLASHES.iterator();
        while (iterator.hasNext()) {
            DelayedCycloneSlash task = iterator.next();
            task.ticksRemaining--;
            if (task.ticksRemaining <= 0) {
                executeDelayedBurst(server, task);
                iterator.remove();
            }
        }
    }

    private static void executeDelayedBurst(MinecraftServer server, DelayedCycloneSlash task) {
        ServerLevel level = server.getLevel(task.dimension);
        if (level == null) {
            return;
        }

        ServerPlayer attacker = server.getPlayerList().getPlayer(task.playerId);
        float totalBurstDamage = Math.max(0.0f, ModConfig.get().cycloneBurstDamagePerCharge) * task.consumedCharges;
        float physicalPortion = totalBurstDamage * 0.5f;
        float armorPiercingPortion = totalBurstDamage * 0.5f;

        DamageSource physicalSource = attacker != null
                ? level.damageSources().playerAttack(attacker)
                : level.damageSources().generic();
        DamageSource elementalPierceSource = attacker != null
                ? level.damageSources().indirectMagic(attacker, attacker)
                : level.damageSources().magic();

        List<LivingEntity> burstTargets = new ArrayList<>();
        for (UUID targetId : task.markedTargetIds) {
            Entity entity = level.getEntity(targetId);
            if (!(entity instanceof LivingEntity target) || !target.isAlive()) {
                continue;
            }
            burstTargets.add(target);

            // Partial armor penetration: 50% physical + 50% armor-bypassing elemental damage
            if (physicalPortion > 0.0f) {
                target.invulnerableTime = 0;
                target.hurtServer(level, physicalSource, physicalPortion);
            }
            if (armorPiercingPortion > 0.0f && target.isAlive()) {
                target.invulnerableTime = 0;
                target.hurtServer(level, elementalPierceSource, armorPiercingPortion);
            }

            if (target.isAlive()) {
                target.addEffect(new MobEffectInstance(
                        MobEffects.LEVITATION,
                        BURST_LEVITATION_TICKS,
                        BURST_LEVITATION_AMPLIFIER
                ));
            }
        }

        Vec3 midpoint = task.startPos.lerp(task.endPos, 0.5);
        level.playSound(
                null,
                midpoint.x, midpoint.y + 0.8, midpoint.z,
                SoundEvents.BREEZE_WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS,
                1.1f,
                1.05f
        );
        level.playSound(
                null,
                midpoint.x, midpoint.y + 0.8, midpoint.z,
                SoundEvents.PLAYER_ATTACK_CRIT,
                SoundSource.PLAYERS,
                1.0f,
                1.2f
        );

        spawnDelayedVfx(level, task.startPos, task.endPos, burstTargets, task.consumedCharges);
    }

    /**
     * Spawns 3D {@link CycloneVortexEntity} spiraling wind vortices and burst particles
     * on every marked target (or at the central impact point when no living targets remain).
     */
    public static void spawnDelayedVfx(
            ServerLevel level,
            Vec3 startPos,
            Vec3 endPos,
            List<LivingEntity> hitTargets,
            int consumedCharges
    ) {
        int clampedCharges = Math.max(
                CycloneVortexEntity.MIN_CHARGES,
                Math.min(CycloneVortexEntity.MAX_CHARGES, consumedCharges)
        );

        if (!hitTargets.isEmpty()) {
            for (LivingEntity target : hitTargets) {
                spawnCycloneVortexEntity(level, target.position(), clampedCharges);
            }
        } else {
            Vec3 impactCenter = startPos.lerp(endPos, 0.5);
            spawnCycloneVortexEntity(level, impactCenter, clampedCharges);
        }

        int steps = Math.max(4, WindRoninMechanics.scaleParticles(6 + consumedCharges * 2));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            Vec3 pos = startPos.lerp(endPos, t).add(0.0, 0.9, 0.0);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, pos.x, pos.y, pos.z, 1, 0.15, 0.15, 0.15, 0.0);
            level.sendParticles(CYAN_CYCLONE_DUST, pos.x, pos.y, pos.z, 2, 0.35, 0.45, 0.35, 0.04);
            if (i % 2 == 0) {
                level.sendParticles(ParticleTypes.SMALL_GUST, pos.x, pos.y, pos.z, 1, 0.15, 0.15, 0.15, 0.02);
            }
        }

        int burstPerTarget = WindRoninMechanics.scaleParticles(4 + consumedCharges);
        for (LivingEntity target : hitTargets) {
            Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
            level.sendParticles(ParticleTypes.CLOUD, center.x, center.y, center.z, burstPerTarget, 0.35, 0.45, 0.35, 0.05);
            level.sendParticles(ParticleTypes.CRIT, center.x, center.y, center.z, Math.max(1, burstPerTarget / 2), 0.35, 0.35, 0.35, 0.25);
        }
    }

    private static void spawnCycloneVortexEntity(ServerLevel level, Vec3 basePos, int charges) {
        CycloneVortexEntity vortex = new CycloneVortexEntity(ModEntities.CYCLONE_VORTEX, level);
        vortex.moveTo(basePos.x, basePos.y, basePos.z, level.random.nextFloat() * 360.0F, 0.0F);
        vortex.configure(charges, CycloneVortexEntity.DEFAULT_LIFETIME_TICKS);
        level.addFreshEntity(vortex);
    }

    private static void spawnDashTrailParticles(ServerLevel level, Vec3 from, Vec3 to) {
        int samples = WindRoninMechanics.scaleParticles(5);
        if (samples <= 0) {
            return;
        }
        for (int i = 0; i <= samples; i++) {
            double t = (double) i / samples;
            Vec3 p = from.lerp(to, t).add(0.0, 0.9, 0.0);
            level.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 1, 0.2, 0.2, 0.2, 0.03);
            level.sendParticles(CYAN_CYCLONE_DUST, p.x, p.y, p.z, 1, 0.25, 0.25, 0.25, 0.02);
        }
    }

    private static double distanceToSegment(Vec3 point, Vec3 segStart, Vec3 segEnd) {
        Vec3 ab = segEnd.subtract(segStart);
        double lenSq = ab.lengthSqr();
        if (lenSq < 1.0E-6) {
            return point.distanceTo(segStart);
        }
        double t = Math.max(0.0, Math.min(1.0, point.subtract(segStart).dot(ab) / lenSq));
        Vec3 projection = segStart.add(ab.scale(t));
        return point.distanceTo(projection);
    }

    private static final class ActiveCycloneCast {
        final UUID playerId;
        final ResourceKey<Level> dimension;
        int prepTicksRemaining;
        int dashTicksRemaining;
        int dashStep;
        Vec3 dashStart = Vec3.ZERO;
        Vec3 dashEnd = Vec3.ZERO;
        Vec3 lastTickPos = Vec3.ZERO;
        Vec3 dashDir = Vec3.ZERO;
        final Set<UUID> markedTargetIds = new HashSet<>();

        ActiveCycloneCast(UUID playerId, ResourceKey<Level> dimension, int prepTicksRemaining) {
            this.playerId = playerId;
            this.dimension = dimension;
            this.prepTicksRemaining = prepTicksRemaining;
        }
    }

    public static final class DelayedCycloneSlash {
        final UUID playerId;
        final ResourceKey<Level> dimension;
        final Vec3 startPos;
        final Vec3 endPos;
        final Set<UUID> markedTargetIds;
        final int consumedCharges;
        int ticksRemaining;

        DelayedCycloneSlash(
                UUID playerId,
                ResourceKey<Level> dimension,
                Vec3 startPos,
                Vec3 endPos,
                Set<UUID> markedTargetIds,
                int consumedCharges,
                int ticksRemaining
        ) {
            this.playerId = playerId;
            this.dimension = dimension;
            this.startPos = startPos;
            this.endPos = endPos;
            this.markedTargetIds = markedTargetIds;
            this.consumedCharges = consumedCharges;
            this.ticksRemaining = ticksRemaining;
        }
    }
}
