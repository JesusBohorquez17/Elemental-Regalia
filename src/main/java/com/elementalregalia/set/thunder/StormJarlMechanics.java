package com.elementalregalia.set.thunder;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.set.SetTracker;
import com.elementalregalia.entity.vfx.ChainLightningArcEntity;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModEntities;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.registry.ModNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Full-set passive mechanics for the Storm Jarl set ("Furia del Valhalla"):
 * - Constitucion del Norte (4/4): +50% total knockback resistance (0.4 base armor + 0.1 passive),
 *   full immunity to {@link DamageTypes#LIGHTNING_BOLT}, healing 4.0 HP and granting Strength I (160 ticks) on lightning hit.
 * - Sobrecarga Estatica (0..5, requires 4/4 + thunderfang_axe): +1 per charged hit (>=75%, +2 on Hachazo del Jarl),
 *   +1 per melee hit received (10-tick internal cooldown), decays 1 charge every 50 ticks after 200 ticks out of combat.
 *   Grants +6% physical damage per charge (disabled when holding a shield in offhand) and ambient ELECTRIC_SPARK particles.
 * - Rayo en Cadena (at 5 charges): jumps to up to 2 nearby hostile enemies (4.5 blocks), dealing 4.0 electric damage
 *   with temporary ELECTRIC_SPARK particle arcs between targets.
 * - Contraataque Trueno: taking melee damage in full set opens a 40-tick window empowering the next axe hit.
 */
public final class StormJarlMechanics {
    public static final ResourceLocation NORTHERN_CONSTITUTION_KB_ID =
            ElementalRegalia.id("storm_jarl_northern_constitution_kb");

    // 4 pieces give 0.4 base knockback resistance; +0.1 brings total to 0.5 (+50% total)
    public static final double PASSIVE_KNOCKBACK_RESISTANCE_BONUS = 0.10;
    public static final float LIGHTNING_HEAL_AMOUNT = 4.0f;
    public static final int LIGHTNING_STRENGTH_TICKS = 160;

    public static final float DAMAGE_BONUS_PER_CHARGE = 0.06f;
    public static final float MIN_ATTACK_STRENGTH_FOR_CHARGE = 0.75f;
    public static final int HIT_CHARGE_COOLDOWN_TICKS = 10;
    public static final int OVERLOAD_DECAY_DELAY_TICKS = 200;
    public static final int OVERLOAD_DECAY_INTERVAL_TICKS = 50;

    public static final double CHAIN_LIGHTNING_RADIUS = 4.5;
    public static final int CHAIN_LIGHTNING_MAX_TARGETS = 2;
    public static final float CHAIN_LIGHTNING_DAMAGE = 4.0f;

    private StormJarlMechanics() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(StormJarlMechanics::onServerTick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(StormJarlMechanics::onAllowDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(StormJarlMechanics::onAfterDamage);
        ElementalRegalia.LOGGER.debug("Registered Storm Jarl passive mechanics (Furia del Valhalla).");
    }

    public static boolean hasFullSet(Player player) {
        return SetTracker.isWearingSet(player, StormJarlSet.ID);
    }

    public static boolean hasFullSynergy(Player player) {
        return hasFullSet(player) && player.getMainHandItem().is(ModItems.THUNDERFANG_AXE);
    }

    public static boolean isHoldingShieldInOffhand(Player player) {
        return player.getOffhandItem().getItem() instanceof ShieldItem;
    }

    /**
     * Computes the Overload physical damage multiplier (+6% per charge, max +30%).
     * Requires full set + thunderfang_axe and is disabled when carrying a shield in offhand.
     */
    public static float getOverloadDamageMultiplier(ServerPlayer player) {
        if (!hasFullSynergy(player) || isHoldingShieldInOffhand(player)) {
            return 1.0f;
        }
        int charges = ModAttachments.getStormData(player).getOverloadCharges();
        return 1.0f + (DAMAGE_BONUS_PER_CHARGE * charges);
    }

    private static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    public static void tickPlayer(ServerPlayer player) {
        StormJarlPlayerData data = ModAttachments.getStormData(player);
        ServerLevel level = player.serverLevel();
        long gameTime = level.getGameTime();
        boolean fullSet = hasFullSet(player);
        boolean needsSync = false;

        // 1. Constitucion del Norte (+50% total knockback resistance)
        updateKnockbackResistanceModifier(player, data, fullSet);

        // 2. Contraataque Trueno window & Lightning Judgement cooldown countdown
        if (data.decrementCounterWindow()) {
            needsSync = true;
        }
        if (data.decrementJudgementCooldown()) {
            needsSync = true;
        }

        // 3. Overload charge decay: after 200 ticks out of combat, lose 1 charge every 50 ticks
        if (data.getOverloadCharges() > 0) {
            if (gameTime - data.getLastOverloadTick() >= OVERLOAD_DECAY_DELAY_TICKS
                    && gameTime - data.getLastDecayTick() >= OVERLOAD_DECAY_INTERVAL_TICKS) {
                data.setOverloadCharges(data.getOverloadCharges() - 1);
                data.setLastDecayTick(gameTime);
                needsSync = true;
            } else if (fullSet && (gameTime % 5L == 0L)) {
                spawnOverloadSparkParticles(level, player, data.getOverloadCharges());
            }
        }

        data.setHadFullSetLastTick(fullSet);

        if (needsSync) {
            ModNetworking.syncStormState(player);
        }
    }

    private static void updateKnockbackResistanceModifier(
            ServerPlayer player,
            StormJarlPlayerData data,
            boolean fullSet
    ) {
        AttributeInstance kbAttr = player.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kbAttr == null) {
            return;
        }
        boolean hasModifier = kbAttr.hasModifier(NORTHERN_CONSTITUTION_KB_ID);
        if (fullSet == data.hadFullSetLastTick() && fullSet == hasModifier) {
            return;
        }
        if (fullSet) {
            if (!hasModifier) {
                kbAttr.addTransientModifier(new AttributeModifier(
                        NORTHERN_CONSTITUTION_KB_ID,
                        PASSIVE_KNOCKBACK_RESISTANCE_BONUS,
                        AttributeModifier.Operation.ADD_VALUE
                ));
            }
        } else if (hasModifier) {
            kbAttr.removeModifier(NORTHERN_CONSTITUTION_KB_ID);
        }
    }

    /**
     * Constitucion del Norte: complete immunity to {@link DamageTypes#LIGHTNING_BOLT}.
     * When struck by lightning in full set, heals 4.0 HP and grants Strength I for 160 ticks.
     */
    private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer player) || !hasFullSet(player)) {
            return true;
        }
        if (source.is(DamageTypes.LIGHTNING_BOLT)) {
            player.heal(LIGHTNING_HEAL_AMOUNT);
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, LIGHTNING_STRENGTH_TICKS, 0));

            ServerLevel level = player.serverLevel();
            level.playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.TRIDENT_THUNDER.value(),
                    SoundSource.PLAYERS,
                    0.85f,
                    1.20f
            );
            spawnElectricBurst(level, player.position().add(0.0, player.getBbHeight() * 0.55, 0.0), 14, 0.55);
            return false;
        }
        return true;
    }

    /**
     * On receiving melee damage in full set:
     * - Opens the 40-tick Contraataque Trueno window.
     * - If also wielding thunderfang_axe (full synergy), grants +1 Overload charge (10-tick internal cooldown).
     */
    private static void onAfterDamage(
            LivingEntity entity,
            DamageSource source,
            float baseDamageTaken,
            float damageTaken,
            boolean blocked
    ) {
        if (blocked || damageTaken <= 0.0f || !(entity instanceof ServerPlayer player)) {
            return;
        }
        if (!hasFullSet(player) || !isMeleeDamage(source)) {
            return;
        }

        ServerLevel level = player.serverLevel();
        long gameTime = level.getGameTime();
        StormJarlPlayerData data = ModAttachments.getStormData(player);

        // Open Contraataque Trueno window (40 ticks)
        data.setCounterWindowTicks(BerserkerCombatStyle.COUNTER_WINDOW_TICKS);
        data.setLastOverloadTick(gameTime);

        // Mandatory synergy for Overload charges
        if (hasFullSynergy(player) && (gameTime - data.getLastHitChargeTick()) >= HIT_CHARGE_COOLDOWN_TICKS) {
            data.addOverloadCharges(1, gameTime);
            data.setLastHitChargeTick(gameTime);
            spawnElectricBurst(level, player.position().add(0.0, player.getBbHeight() * 0.55, 0.0), 6, 0.40);
        }

        ModNetworking.syncStormState(player);
    }

    private static boolean isMeleeDamage(DamageSource source) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_LIGHTNING)
                || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return false;
        }
        return source.getDirectEntity() instanceof LivingEntity;
    }

    /**
     * Called by {@code CombatStyleHandler} when a {@code thunderfang_axe} strike hits at least one enemy.
     * - Triggers Chain Lightning when at 5 Overload charges (requires full synergy).
     * - Grants +1 Overload charge (or +2 on Hachazo del Jarl) if attackStrength >= 75%.
     */
    public static void onThunderfangHit(
            ServerPlayer attacker,
            LivingEntity primaryHitTarget,
            float attackStrength,
            boolean isFinisher
    ) {
        if (!hasFullSynergy(attacker)) {
            return;
        }

        ServerLevel level = attacker.serverLevel();
        long gameTime = level.getGameTime();
        StormJarlPlayerData data = ModAttachments.getStormData(attacker);
        data.setLastOverloadTick(gameTime);

        boolean hadMaxCharges = data.getOverloadCharges() >= StormJarlPlayerData.MAX_OVERLOAD_CHARGES;

        if (attackStrength >= MIN_ATTACK_STRENGTH_FOR_CHARGE) {
            int chargesToGrant = isFinisher ? 2 : 1;
            data.addOverloadCharges(chargesToGrant, gameTime);
        }

        if (hadMaxCharges && primaryHitTarget != null && primaryHitTarget.isAlive()) {
            triggerChainLightning(level, attacker, primaryHitTarget);
        }
    }

    /**
     * Chain Lightning (at 5 Overload charges): arcs from the hit target to up to 2 nearby hostile enemies
     * within 4.5 blocks, dealing 4.0 electric damage and tracing temporary ELECTRIC_SPARK particle lines.
     */
    private static void triggerChainLightning(
            ServerLevel level,
            ServerPlayer attacker,
            LivingEntity originTarget
    ) {
        AABB searchBox = originTarget.getBoundingBox().inflate(CHAIN_LIGHTNING_RADIUS);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                candidate -> isChainLightningTarget(attacker, originTarget, candidate)
        );
        if (candidates.isEmpty()) {
            return;
        }

        candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(originTarget)));
        int limit = Math.min(CHAIN_LIGHTNING_MAX_TARGETS, candidates.size());

        DamageSource electricDamage = new DamageSource(
                level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.LIGHTNING_BOLT),
                attacker
        );

        Vec3 fromPos = originTarget.position().add(0.0, originTarget.getBbHeight() * 0.55, 0.0);
        boolean chainedAny = false;

        for (int i = 0; i < limit; i++) {
            LivingEntity secondary = candidates.get(i);
            if (secondary.hurtServer(level, electricDamage, CHAIN_LIGHTNING_DAMAGE)) {
                chainedAny = true;
                Vec3 toPos = secondary.position().add(0.0, secondary.getBbHeight() * 0.55, 0.0);
                ChainLightningArcEntity bolt = new ChainLightningArcEntity(ModEntities.CHAIN_LIGHTNING_ARC, level);
                bolt.configure(
                        fromPos,
                        toPos,
                        level.random.nextInt(),
                        ChainLightningArcEntity.DEFAULT_THICKNESS,
                        ChainLightningArcEntity.DEFAULT_LIFETIME_TICKS
                );
                level.addFreshEntity(bolt);
                spawnElectricBurst(level, toPos, 6, 0.30);
            }
        }

        if (chainedAny) {
            level.playSound(
                    null,
                    originTarget.getX(), originTarget.getY(), originTarget.getZ(),
                    SoundEvents.LIGHTNING_BOLT_IMPACT,
                    SoundSource.PLAYERS,
                    0.55f,
                    1.65f
            );
        }
    }

    private static boolean isChainLightningTarget(
            ServerPlayer attacker,
            LivingEntity originTarget,
            LivingEntity candidate
    ) {
        if (candidate == attacker || candidate == originTarget || !candidate.isAlive() || candidate.isSpectator()) {
            return false;
        }
        if (!(candidate instanceof Enemy)) {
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
        return candidate.distanceToSqr(originTarget) <= (CHAIN_LIGHTNING_RADIUS * CHAIN_LIGHTNING_RADIUS);
    }

    public static void spawnElectricLineParticles(ServerLevel level, Vec3 start, Vec3 end) {
        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density <= 0.0f) {
            return;
        }
        double dist = start.distanceTo(end);
        int steps = Math.max(4, Math.round((float) (dist * 5.0 * density)));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double x = start.x + (end.x - start.x) * t;
            double y = start.y + (end.y - start.y) * t + Math.sin(t * Math.PI) * 0.15;
            double z = start.z + (end.z - start.z) * t;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 1, 0.04, 0.04, 0.04, 0.01);
        }
    }

    public static void spawnElectricBurst(ServerLevel level, Vec3 center, int baseCount, double spread) {
        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density <= 0.0f) {
            return;
        }
        int count = Math.max(1, Math.round(baseCount * density));
        level.sendParticles(
                ParticleTypes.ELECTRIC_SPARK,
                center.x, center.y, center.z,
                count,
                spread, spread * 0.75, spread,
                0.08
        );
    }

    private static void spawnOverloadSparkParticles(ServerLevel level, ServerPlayer player, int charges) {
        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density <= 0.0f) {
            return;
        }
        int count = Math.max(1, Math.round(charges * density));
        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.65, 0.0);
        level.sendParticles(
                ParticleTypes.ELECTRIC_SPARK,
                center.x, center.y, center.z,
                count,
                0.42, 0.38, 0.42,
                0.03
        );
    }
}
