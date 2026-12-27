package com.elementalregalia.set.ember;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModEffects;
import com.elementalregalia.registry.ModNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Handles the Ember Ranger active ability "Marca de Presa" (Prey Mark):
 * - Triggered on Right Click with {@code ember_recurve_bow} while wearing all 4 {@code ember_ranger_*} pieces.
 * - Cooldown: 200 ticks (10s, configurable via {@link ModConfig#preyMarkCooldownTicks}).
 * - Execution: Backward evasive leap (horizontal -0.85, vy = 0.36, fall-damage safe) + instant
 *   {@link EmberArrowEntity.Mode#SIGNAL_FLARE} shot that bursts on impact or after 12 ticks,
 *   applying {@link ModEffects#PREY_MARK} (160 ticks / 8s) in an 8-block radius.
 * - Detonation synergy: Any player {@link EmberArrowEntity} hitting a marked entity triggers a
 *   3.0-block AoE ember blast (4.5 fire damage, no block destruction) with a 16-tick (0.8s) per-target ICD.
 * - Death propagation: Slaying a marked target transfers {@link ModEffects#PREY_MARK} (remaining duration,
 *   min 80 ticks / 4s) to the nearest valid hostile enemy within 8 blocks with a 3D ember trail.
 */
public final class PreyMarkHandler {
    public static final double EVADE_BACKWARD_IMPULSE = 0.85;
    public static final double EVADE_UPWARD_VY = 0.42;
    public static final int MAX_EVADE_FALL_SAFE_TICKS = 45;

    public static final double MARK_RADIUS = 8.0;
    public static final double DETONATION_RADIUS = 3.0;
    public static final long DETONATION_ICD_TICKS = 16L;
    public static final int MIN_PROPAGATED_DURATION_TICKS = 80;
    public static final float SIGNAL_FLARE_VELOCITY = 3.35f;

    private static final Map<UUID, EvadeSafetyState> EVADE_FALL_SAFE = new HashMap<>();
    private static final Map<UUID, Long> DETONATION_ICD = new HashMap<>();
    private static final Map<UUID, TrackedMark> TRACKED_MARKS = new HashMap<>();

    private PreyMarkHandler() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(PreyMarkHandler::onServerTick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(PreyMarkHandler::onAllowDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register(PreyMarkHandler::onEntityDeath);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                EVADE_FALL_SAFE.remove(handler.player.getUUID())
        );
        ElementalRegalia.LOGGER.debug("Registered Prey Mark active ability handler.");
    }

    /**
     * Activates "Marca de Presa" on server right-click with {@code ember_recurve_bow}.
     */
    public static boolean tryActivate(ServerPlayer player, ItemStack bowStack) {
        if (!EmberRangerSet.INSTANCE.canUseActiveAbility(player)) {
            return false;
        }
        EmberRangerPlayerData data = ModAttachments.getEmberData(player);
        if (data.getAbilityCooldownTicks() > 0) {
            return false;
        }

        ServerLevel level = player.serverLevel();
        int cooldownTicks = Math.max(40, ModConfig.get().preyMarkCooldownTicks);

        // Cooldown is tracked via EmberRangerPlayerData + HUD (avoids vanilla white cooldown overlay on the GeckoLib bow icon)
        data.startAbilityCooldown(cooldownTicks);
        data.setEvadeLeapTicks(EmberRangerPlayerData.EVADE_LEAP_ANIM_TICKS);
        data.setMobilityBoostTicks(EmberRangerMechanics.MOBILITY_BOOST_TICKS);
        data.setChargingThermal(false);
        data.setThermalChargeTicks(0);

        // Backward evasive leap opposite to horizontal facing, fall-damage safe
        double yawRad = Math.toRadians(player.getYRot());
        Vec3 backward = new Vec3(Math.sin(yawRad), 0.0, -Math.cos(yawRad));
        Vec3 currentVel = player.getDeltaMovement();
        player.setDeltaMovement(
                currentVel.x * 0.20 + backward.x * EVADE_BACKWARD_IMPULSE,
                Math.max(currentVel.y, EVADE_UPWARD_VY),
                currentVel.z * 0.20 + backward.z * EVADE_BACKWARD_IMPULSE
        );
        player.hurtMarked = true;
        player.resetFallDistance();

        EVADE_FALL_SAFE.put(player.getUUID(), new EvadeSafetyState(level.dimension()));

        // Fire fast, near-zero-gravity signal flare arrow toward player look direction
        EmberArrowEntity flare = new EmberArrowEntity(level, player, bowStack);
        flare.configure(EmberArrowEntity.Mode.SIGNAL_FLARE, 0.0f, true);
        flare.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, SIGNAL_FLARE_VELOCITY, 0.05f);
        level.addFreshEntity(flare);

        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.FIREWORK_ROCKET_LAUNCH,
                SoundSource.PLAYERS,
                0.85f,
                1.30f
        );
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.WIND_CHARGE_BURST.value(),
                SoundSource.PLAYERS,
                0.55f,
                1.45f
        );

        ModNetworking.syncEmberState(player);
        return true;
    }

    /**
     * Bursts the Signal Flare arrow in an 8-block smoke/ember cloud, applying {@link ModEffects#PREY_MARK}.
     */
    public static void detonateSignalFlare(
            ServerLevel level,
            EmberArrowEntity flare,
            @Nullable Entity owner,
            Vec3 center
    ) {
        ServerPlayer shooter = owner instanceof ServerPlayer sp ? sp : null;
        int durationTicks = Math.max(40, ModConfig.get().preyMarkDurationTicks);
        long gameTime = level.getGameTime();

        AABB searchBox = new AABB(center, center).inflate(MARK_RADIUS + 0.5);
        List<LivingEntity> targets = level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                candidate -> isValidPreyTarget(shooter, candidate)
                        && candidate.position().add(0.0, candidate.getBbHeight() * 0.5, 0.0).distanceToSqr(center)
                        <= (MARK_RADIUS * MARK_RADIUS)
        );

        UUID ownerId = shooter != null ? shooter.getUUID() : null;
        for (LivingEntity target : targets) {
            applyPreyMark(level, target, durationTicks, ownerId, gameTime);
        }

        ModNetworking.broadcastEmberVfx(level, SpawnEmberVfxPayload.flareBurst(center, (float) MARK_RADIUS));

        level.playSound(
                null,
                center.x, center.y, center.z,
                SoundEvents.FIREWORK_ROCKET_BLAST,
                SoundSource.PLAYERS,
                1.05f,
                1.10f
        );
        level.playSound(
                null,
                center.x, center.y, center.z,
                SoundEvents.FIRECHARGE_USE,
                SoundSource.PLAYERS,
                0.85f,
                0.95f
        );
    }

    /**
     * Triggers the 3.0-block AoE ember detonation when a player's {@link EmberArrowEntity}
     * hits an enemy carrying {@link ModEffects#PREY_MARK}, strictly enforcing a 16-tick (0.8s)
     * per-target internal cooldown.
     */
    public static void tryTriggerMarkDetonation(
            ServerLevel level,
            ServerPlayer shooter,
            EmberArrowEntity arrow,
            LivingEntity target,
            boolean targetHadPreyMark
    ) {
        if (!targetHadPreyMark && !target.hasEffect(ModEffects.PREY_MARK)) {
            return;
        }

        long gameTime = level.getGameTime();
        UUID targetId = target.getUUID();
        Long lastDetonationTick = DETONATION_ICD.get(targetId);
        if (lastDetonationTick != null && (gameTime - lastDetonationTick) < DETONATION_ICD_TICKS) {
            return;
        }
        DETONATION_ICD.put(targetId, gameTime);

        Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        float detonationDamage = Math.max(0.0f, ModConfig.get().preyMarkDetonationDamage);

        AABB blastBox = new AABB(center, center).inflate(DETONATION_RADIUS + 0.5);
        List<LivingEntity> victims = level.getEntitiesOfClass(
                LivingEntity.class,
                blastBox,
                candidate -> isValidDetonationVictim(shooter, center, candidate)
        );

        DamageSource fireSource = new DamageSource(
                level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.ON_FIRE),
                arrow,
                shooter
        );

        for (LivingEntity victim : victims) {
            if (detonationDamage > 0.0f) {
                victim.invulnerableTime = 0;
                if (victim.hurtServer(level, fireSource, detonationDamage)) {
                    victim.igniteForSeconds(2.5f);
                }
            }
        }

        ModNetworking.broadcastEmberVfx(level, SpawnEmberVfxPayload.markDetonation(center, (float) DETONATION_RADIUS));

        level.playSound(
                null,
                center.x, center.y, center.z,
                SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.PLAYERS,
                0.55f,
                1.55f
        );
        level.playSound(
                null,
                center.x, center.y, center.z,
                SoundEvents.FIRECHARGE_USE,
                SoundSource.PLAYERS,
                0.70f,
                1.30f
        );
    }

    /**
     * Ensures entities given {@link ModEffects#PREY_MARK} (including via commands) stay tracked
     * and synchronized to clients for 3D runic sigil rendering and death propagation.
     */
    public static void ensureMarkSynced(ServerLevel level, LivingEntity entity) {
        MobEffectInstance effect = entity.getEffect(ModEffects.PREY_MARK);
        if (effect == null || effect.getDuration() <= 0) {
            return;
        }
        long gameTime = level.getGameTime();
        UUID id = entity.getUUID();
        TrackedMark existing = TRACKED_MARKS.get(id);
        long newExpiry = gameTime + effect.getDuration();
        if (existing == null || existing.expiryTick < newExpiry - 10L) {
            TRACKED_MARKS.put(id, new TrackedMark(
                    existing != null ? existing.ownerId : null,
                    level.dimension(),
                    newExpiry
            ));
            ModNetworking.syncPreyMark(entity, effect.getDuration());
        }
    }

    private static void applyPreyMark(
            ServerLevel level,
            LivingEntity target,
            int durationTicks,
            @Nullable UUID ownerId,
            long gameTime
    ) {
        target.addEffect(new MobEffectInstance(ModEffects.PREY_MARK, durationTicks, 0, false, false, true));
        TRACKED_MARKS.put(target.getUUID(), new TrackedMark(ownerId, level.dimension(), gameTime + durationTicks));
        ModNetworking.syncPreyMark(target, durationTicks);
    }

    private static void onEntityDeath(LivingEntity entity, DamageSource damageSource) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }

        MobEffectInstance effect = entity.getEffect(ModEffects.PREY_MARK);
        TrackedMark tracked = TRACKED_MARKS.remove(entity.getUUID());
        DETONATION_ICD.remove(entity.getUUID());

        if (effect == null && tracked == null) {
            return;
        }

        ModNetworking.syncPreyMark(entity, 0);

        long gameTime = level.getGameTime();
        int remaining = effect != null
                ? effect.getDuration()
                : (int) Math.max(0L, tracked.expiryTick - gameTime);
        if (remaining <= 0) {
            return;
        }

        int propagatedDuration = Math.max(MIN_PROPAGATED_DURATION_TICKS, remaining);

        UUID ownerId = tracked != null ? tracked.ownerId : null;
        if (ownerId == null && damageSource.getEntity() instanceof ServerPlayer killer) {
            ownerId = killer.getUUID();
        }
        ServerPlayer owner = ownerId != null ? level.getServer().getPlayerList().getPlayer(ownerId) : null;

        Vec3 deathCenter = entity.position().add(0.0, entity.getBbHeight() * 0.55, 0.0);
        AABB searchBox = new AABB(deathCenter, deathCenter).inflate(MARK_RADIUS + 0.5);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                candidate -> candidate != entity
                        && isValidPreyTarget(owner, candidate)
                        && candidate.position().add(0.0, candidate.getBbHeight() * 0.5, 0.0).distanceToSqr(deathCenter)
                        <= (MARK_RADIUS * MARK_RADIUS)
        );
        if (candidates.isEmpty()) {
            return;
        }

        // Prefer nearest unmarked hostile first; fall back to nearest valid hostile if all are already marked
        candidates.sort(Comparator
                .comparing((LivingEntity e) -> e.hasEffect(ModEffects.PREY_MARK))
                .thenComparingDouble(e -> e.distanceToSqr(deathCenter)));

        LivingEntity nextTarget = candidates.get(0);
        applyPreyMark(level, nextTarget, propagatedDuration, ownerId, gameTime);

        Vec3 nextCenter = nextTarget.position().add(0.0, nextTarget.getBbHeight() * 0.55, 0.0);
        ModNetworking.broadcastEmberVfx(level, SpawnEmberVfxPayload.markSpread(deathCenter, nextCenter));

        level.playSound(
                null,
                nextCenter.x, nextCenter.y, nextCenter.z,
                SoundEvents.BLAZE_SHOOT,
                SoundSource.PLAYERS,
                0.65f,
                1.55f
        );
        level.playSound(
                null,
                nextCenter.x, nextCenter.y, nextCenter.z,
                SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS,
                0.70f,
                1.35f
        );
    }

    private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (entity instanceof ServerPlayer player
                && source.is(DamageTypes.FALL)
                && EVADE_FALL_SAFE.remove(player.getUUID()) != null) {
            player.resetFallDistance();
            return false;
        }
        return true;
    }

    private static void onServerTick(MinecraftServer server) {
        if (!EVADE_FALL_SAFE.isEmpty()) {
            Iterator<Map.Entry<UUID, EvadeSafetyState>> it = EVADE_FALL_SAFE.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, EvadeSafetyState> entry = it.next();
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                EvadeSafetyState safety = entry.getValue();
                if (player == null || !player.isAlive() || player.serverLevel().dimension() != safety.dimension) {
                    it.remove();
                    continue;
                }
                safety.ticksElapsed++;
                player.resetFallDistance();
                if ((safety.ticksElapsed >= 3 && player.onGround())
                        || safety.ticksElapsed >= MAX_EVADE_FALL_SAFE_TICKS) {
                    it.remove();
                }
            }
        }

        // Periodic lightweight cleanup of expired ICD and mark tracking entries
        if ((server.getTickCount() & 63) == 0) {
            long overworldTime = server.overworld().getGameTime();
            DETONATION_ICD.values().removeIf(lastTick -> (overworldTime - lastTick) > 200L);
            TRACKED_MARKS.values().removeIf(mark -> overworldTime > mark.expiryTick + 40L);
        }
    }

    private static boolean isValidPreyTarget(@Nullable ServerPlayer owner, LivingEntity candidate) {
        if (!candidate.isAlive() || candidate.isSpectator()) {
            return false;
        }
        if (candidate instanceof ArmorStand stand && stand.isMarker()) {
            return false;
        }
        if (owner != null) {
            if (candidate == owner || candidate == owner.getVehicle() || owner.isAlliedTo(candidate)) {
                return false;
            }
            if (candidate instanceof TamableAnimal tamable && tamable.isOwnedBy(owner)) {
                return false;
            }
            if (candidate instanceof OwnableEntity ownable && owner.getUUID().equals(ownable.getOwnerUUID())) {
                return false;
            }
            if (candidate instanceof Player otherPlayer) {
                return owner.canHarmPlayer(otherPlayer) && otherPlayer.canBeSeenAsEnemy();
            }
        } else if (candidate instanceof Player) {
            return false;
        }

        if (candidate instanceof Enemy) {
            return true;
        }
        return candidate instanceof Mob mob && owner != null && mob.getTarget() == owner;
    }

    private static boolean isValidDetonationVictim(@Nullable ServerPlayer shooter, Vec3 center, LivingEntity candidate) {
        if (!candidate.isAlive() || candidate.isSpectator()) {
            return false;
        }
        if (candidate instanceof ArmorStand stand && stand.isMarker()) {
            return false;
        }
        if (shooter != null) {
            if (candidate == shooter || candidate == shooter.getVehicle() || shooter.isAlliedTo(candidate)) {
                return false;
            }
            if (candidate instanceof TamableAnimal tamable && tamable.isOwnedBy(shooter)) {
                return false;
            }
            if (candidate instanceof OwnableEntity ownable && shooter.getUUID().equals(ownable.getOwnerUUID())) {
                return false;
            }
            if (candidate instanceof Player otherPlayer && !shooter.canHarmPlayer(otherPlayer)) {
                return false;
            }
        }
        Vec3 pos = candidate.position().add(0.0, candidate.getBbHeight() * 0.5, 0.0);
        return pos.distanceToSqr(center) <= (DETONATION_RADIUS * DETONATION_RADIUS);
    }

    private static final class EvadeSafetyState {
        final ResourceKey<Level> dimension;
        int ticksElapsed = 0;

        EvadeSafetyState(ResourceKey<Level> dimension) {
            this.dimension = dimension;
        }
    }

    private record TrackedMark(
            @Nullable UUID ownerId,
            ResourceKey<Level> dimension,
            long expiryTick
    ) {
    }
}
