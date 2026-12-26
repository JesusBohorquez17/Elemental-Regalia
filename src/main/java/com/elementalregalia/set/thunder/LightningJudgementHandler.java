package com.elementalregalia.set.thunder;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.entity.vfx.ChainLightningArcEntity;
import com.elementalregalia.entity.vfx.ThunderShockwaveEntity;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModEffects;
import com.elementalregalia.registry.ModEntities;
import com.elementalregalia.registry.ModNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Handles the Thunderfang Greataxe active ability: "Juicio del Relámpago" (Lightning Judgement).
 * - Requires full Storm Jarl armor set (4/4) + thunderfang_axe in mainhand.
 * - Cooldown: 160 ticks (8s, configurable in YACL), synchronized via {@link ModNetworking.SyncStormStatePayload}.
 * - Execution: Short forward-upward leap (vy = 0.38) followed by a ground slam on landing (or after 6 ticks):
 *   - 0 Overload charges: 4.0-block shockwave dealing 4.0 damage, radial knockback, and Slowness I (30 ticks).
 *   - 1..5 Overload charges: Consumes all N charges; drops visual-only {@link LightningBolt} strikes on up to N
 *     distinct enemies within 6.0 blocks, dealing 6.0 electric damage, Slowness III (24 ticks), and
 *     {@link ModEffects#ELECTRIFIED} (80 ticks), accompanied by 3D {@link ThunderShockwaveEntity} pillar + ring VFX.
 */
public final class LightningJudgementHandler {
    public static final int SLAM_DELAY_TICKS = 6;
    public static final int MIN_AIR_TICKS_BEFORE_LANDING_TRIGGER = 3;
    public static final double LEAP_UPWARD_VY = 0.38;
    public static final double LEAP_FORWARD_BOOST = 0.44;

    public static final double BASE_SHOCKWAVE_RADIUS = 4.0;
    public static final double CHARGED_LIGHTNING_RADIUS = 6.0;
    public static final int BASE_SLOWNESS_TICKS = 30;
    public static final int BASE_SLOWNESS_AMPLIFIER = 0; // Slowness I
    public static final int CHARGED_SLOWNESS_TICKS = 24;
    public static final int CHARGED_SLOWNESS_AMPLIFIER = 2; // Slowness III
    public static final int ELECTRIFIED_DURATION_TICKS = 80; // 4.0s

    private static final Map<UUID, ActiveJudgementSlam> ACTIVE_SLAMS = new HashMap<>();

    private LightningJudgementHandler() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(LightningJudgementHandler::onServerTick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                ACTIVE_SLAMS.remove(handler.player.getUUID())
        );
        ElementalRegalia.LOGGER.debug("Registered Lightning Judgement active ability handler.");
    }

    public static boolean isSlamming(ServerPlayer player) {
        return player != null && ACTIVE_SLAMS.containsKey(player.getUUID());
    }

    /**
     * Attempts to activate Juicio del Relámpago on right-click with Thunderfang Greataxe.
     */
    public static boolean tryActivate(ServerPlayer player, ItemStack weaponStack) {
        if (!StormJarlSet.INSTANCE.canUseActiveAbility(player)) {
            return false;
        }
        if (player.getCooldowns().isOnCooldown(weaponStack)) {
            return false;
        }
        if (ACTIVE_SLAMS.containsKey(player.getUUID())) {
            return false;
        }

        ServerLevel level = player.serverLevel();
        StormJarlPlayerData data = ModAttachments.getStormData(player);
        int cooldownTicks = Math.max(40, ModConfig.get().lightningJudgementCooldownTicks);

        player.getCooldowns().addCooldown(weaponStack, cooldownTicks);
        data.startJudgementCooldown(cooldownTicks);
        data.setSlamPendingTicks(SLAM_DELAY_TICKS);

        // Short leap forward/upward into the slam
        double yawRad = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        Vec3 currentVel = player.getDeltaMovement();
        player.setDeltaMovement(
                currentVel.x * 0.35 + forward.x * LEAP_FORWARD_BOOST,
                Math.max(currentVel.y, LEAP_UPWARD_VY),
                currentVel.z * 0.35 + forward.z * LEAP_FORWARD_BOOST
        );
        player.hurtMarked = true;
        player.resetFallDistance();

        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_RIPTIDE_3.value(),
                SoundSource.PLAYERS,
                0.95f,
                0.75f
        );
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.PLAYERS,
                0.45f,
                1.35f
        );
        StormJarlMechanics.spawnElectricBurst(
                level,
                player.position().add(0.0, player.getBbHeight() * 0.5, 0.0),
                10,
                0.55
        );

        ACTIVE_SLAMS.put(player.getUUID(), new ActiveJudgementSlam(
                player.getUUID(),
                level.dimension(),
                SLAM_DELAY_TICKS
        ));
        ModNetworking.syncStormState(player);
        return true;
    }

    private static void onServerTick(MinecraftServer server) {
        if (ACTIVE_SLAMS.isEmpty()) {
            return;
        }

        Iterator<Map.Entry<UUID, ActiveJudgementSlam>> it = ACTIVE_SLAMS.entrySet().iterator();
        while (it.hasNext()) {
            ActiveJudgementSlam slam = it.next().getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(slam.playerId);

            if (player == null || !player.isAlive() || player.serverLevel().dimension() != slam.dimension) {
                if (player != null) {
                    ModAttachments.getStormData(player).setSlamPendingTicks(0);
                    ModNetworking.syncStormState(player);
                }
                it.remove();
                continue;
            }

            StormJarlPlayerData data = ModAttachments.getStormData(player);
            slam.ticksElapsed++;
            slam.ticksRemaining--;
            data.setSlamPendingTicks(Math.max(0, slam.ticksRemaining));
            player.resetFallDistance();

            boolean landed = slam.ticksElapsed >= MIN_AIR_TICKS_BEFORE_LANDING_TRIGGER && player.onGround();
            if (landed || slam.ticksRemaining <= 0) {
                executeSlamImpact(player, data);
                it.remove();
            }
        }
    }

    private static void executeSlamImpact(ServerPlayer player, StormJarlPlayerData data) {
        ServerLevel level = player.serverLevel();
        data.setSlamPendingTicks(0);
        player.resetFallDistance();
        player.swing(InteractionHand.MAIN_HAND, true);

        double yawRad = Math.toRadians(player.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        Vec3 impactCenter = player.position().add(forward.scale(1.15));
        // Place 3D lightning strike + shockwave VFX 2.8 blocks ahead so it never blinds first-person view
        Vec3 vfxCenter = player.position().add(forward.scale(2.8));

        int consumedCharges = data.consumeAllOverloadCharges();
        float shockwaveRadius = consumedCharges > 0
                ? (float) CHARGED_LIGHTNING_RADIUS
                : (float) BASE_SHOCKWAVE_RADIUS;

        // Spawn 3D zigzag lightning bolt + ground-hugging expanding shockwave ring VFX
        ThunderShockwaveEntity shockwave = new ThunderShockwaveEntity(ModEntities.THUNDER_SHOCKWAVE, level);
        shockwave.moveTo(vfxCenter.x, vfxCenter.y, vfxCenter.z, player.getYRot(), 0.0F);
        shockwave.configure(shockwaveRadius, consumedCharges, false, ThunderShockwaveEntity.DEFAULT_LIFETIME_TICKS);
        level.addFreshEntity(shockwave);

        // Impactful thunder + heavy ground slam SFX
        level.playSound(
                null,
                impactCenter.x, impactCenter.y, impactCenter.z,
                SoundEvents.MACE_SMASH_GROUND,
                SoundSource.PLAYERS,
                1.15f,
                0.78f
        );
        level.playSound(
                null,
                impactCenter.x, impactCenter.y, impactCenter.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER,
                SoundSource.PLAYERS,
                1.25f,
                0.92f + (0.04f * consumedCharges)
        );
        level.playSound(
                null,
                impactCenter.x, impactCenter.y, impactCenter.z,
                SoundEvents.LIGHTNING_BOLT_IMPACT,
                SoundSource.PLAYERS,
                0.95f,
                1.05f
        );

        spawnGroundDebrisAndSparks(level, impactCenter, consumedCharges);

        DamageSource shockDamageSource = level.damageSources().playerAttack(player);
        DamageSource electricDamageSource = new DamageSource(
                level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.LIGHTNING_BOLT),
                player
        );

        float baseDamage = Math.max(0.0f, ModConfig.get().lightningJudgementBaseDamage);
        float boltDamage = Math.max(0.0f, ModConfig.get().lightningJudgementBoltDamage);

        Set<UUID> struckByLightning = new HashSet<>();

        if (consumedCharges >= 1) {
            AABB boltSearch = new AABB(impactCenter, impactCenter).inflate(CHARGED_LIGHTNING_RADIUS + 0.5);
            List<LivingEntity> boltCandidates = level.getEntitiesOfClass(
                    LivingEntity.class,
                    boltSearch,
                    entity -> isValidTarget(player, level, entity, electricDamageSource)
                            && entity.position().distanceToSqr(impactCenter)
                            <= (CHARGED_LIGHTNING_RADIUS * CHARGED_LIGHTNING_RADIUS)
            );
            boltCandidates.sort(Comparator.comparingDouble(e -> e.position().distanceToSqr(impactCenter)));

            int strikeLimit = Math.min(consumedCharges, boltCandidates.size());
            Vec3 originArcPos = impactCenter.add(0.0, 0.85, 0.0);

            for (int i = 0; i < strikeLimit; i++) {
                LivingEntity target = boltCandidates.get(i);
                struckByLightning.add(target.getUUID());

                // Visual-only LightningBolt: never breaks blocks, never starts fires, never transforms mobs
                spawnVisualLightningBolt(level, target.position());

                // 3D jagged lightning arc linking impact epicenter to each struck target
                Vec3 targetMid = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
                ChainLightningArcEntity arc = new ChainLightningArcEntity(ModEntities.CHAIN_LIGHTNING_ARC, level);
                arc.configure(
                        originArcPos,
                        targetMid,
                        level.random.nextInt(),
                        0.12F,
                        ChainLightningArcEntity.DEFAULT_LIFETIME_TICKS + 2
                );
                level.addFreshEntity(arc);

                if (boltDamage > 0.0f) {
                    target.hurtServer(level, electricDamageSource, boltDamage);
                }
                if (target.isAlive()) {
                    target.addEffect(new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN,
                            CHARGED_SLOWNESS_TICKS,
                            CHARGED_SLOWNESS_AMPLIFIER
                    ));
                    target.addEffect(new MobEffectInstance(
                            ModEffects.ELECTRIFIED,
                            ELECTRIFIED_DURATION_TICKS,
                            0
                    ));
                    applyRadialPush(target, impactCenter, 0.55, 0.28);
                }
                StormJarlMechanics.spawnElectricBurst(level, targetMid, 10, 0.45);
            }

            // Note: ThunderShockwaveEntity at vfxCenter already renders the 3D zigzag lightning strike when no targets are struck
        }

        // Base 4.0-block shockwave push + Slowness I (+ base damage for enemies not already struck by a bolt)
        AABB shockSearch = new AABB(impactCenter, impactCenter).inflate(BASE_SHOCKWAVE_RADIUS + 0.5);
        List<LivingEntity> shockTargets = level.getEntitiesOfClass(
                LivingEntity.class,
                shockSearch,
                entity -> isValidTarget(player, level, entity, shockDamageSource)
                        && !struckByLightning.contains(entity.getUUID())
                        && entity.position().distanceToSqr(impactCenter)
                        <= (BASE_SHOCKWAVE_RADIUS * BASE_SHOCKWAVE_RADIUS)
        );
        for (LivingEntity target : shockTargets) {
            if (baseDamage > 0.0f) {
                target.hurtServer(level, shockDamageSource, baseDamage);
            }
            if (target.isAlive()) {
                target.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SLOWDOWN,
                        BASE_SLOWNESS_TICKS,
                        BASE_SLOWNESS_AMPLIFIER
                ));
                applyRadialPush(target, impactCenter, 0.65, 0.24);
            }
        }

        ModNetworking.syncStormState(player);
    }

    private static void spawnVisualLightningBolt(ServerLevel level, Vec3 pos) {
        LightningBolt bolt = new LightningBolt(EntityType.LIGHTNING_BOLT, level);
        bolt.moveTo(pos.x, pos.y, pos.z);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    private static void applyRadialPush(LivingEntity target, Vec3 epicenter, double horizontalStrength, double upwardVy) {
        Vec3 away = target.position().subtract(epicenter);
        Vec3 horiz = new Vec3(away.x, 0.0, away.z);
        Vec3 dir = horiz.lengthSqr() > 1.0E-4 ? horiz.normalize() : new Vec3(0.0, 0.0, 1.0);
        target.push(dir.x * horizontalStrength, upwardVy, dir.z * horizontalStrength);
        target.hurtMarked = true;
    }

    private static void spawnGroundDebrisAndSparks(ServerLevel level, Vec3 impactCenter, int charges) {
        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density <= 0.0f) {
            return;
        }

        StormJarlMechanics.spawnElectricBurst(level, impactCenter.add(0.0, 0.45, 0.0), 18 + charges * 4, 1.15);

        BlockPos below = BlockPos.containing(impactCenter.x, impactCenter.y - 0.25, impactCenter.z);
        BlockState state = level.getBlockState(below);
        if (!state.isAir()) {
            int debrisCount = Math.max(6, Math.round((14 + charges * 3) * density));
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, state),
                    impactCenter.x, impactCenter.y + 0.15, impactCenter.z,
                    debrisCount,
                    0.85, 0.15, 0.85,
                    0.18
            );
        }
    }

    private static boolean isValidTarget(
            ServerPlayer attacker,
            ServerLevel level,
            LivingEntity candidate,
            DamageSource damageSource
    ) {
        if (candidate == attacker || !candidate.isAlive() || candidate.isSpectator()) {
            return false;
        }
        if (candidate == attacker.getVehicle()) {
            return false;
        }
        if (candidate instanceof ArmorStand stand && stand.isMarker()) {
            return false;
        }
        if (candidate.isInvulnerableTo(level, damageSource)) {
            return false;
        }
        if (attacker.isAlliedTo(candidate)) {
            return false;
        }
        if (candidate instanceof TamableAnimal tamable && tamable.isOwnedBy(attacker)) {
            return false;
        }
        if (candidate instanceof OwnableEntity ownable && attacker.getUUID().equals(ownable.getOwnerUUID())) {
            return false;
        }
        if (candidate instanceof Player otherPlayer && !attacker.canHarmPlayer(otherPlayer)) {
            return false;
        }
        return true;
    }

    private static final class ActiveJudgementSlam {
        final UUID playerId;
        final ResourceKey<Level> dimension;
        int ticksRemaining;
        int ticksElapsed;

        ActiveJudgementSlam(UUID playerId, ResourceKey<Level> dimension, int ticksRemaining) {
            this.playerId = playerId;
            this.dimension = dimension;
            this.ticksRemaining = ticksRemaining;
            this.ticksElapsed = 0;
        }
    }
}
