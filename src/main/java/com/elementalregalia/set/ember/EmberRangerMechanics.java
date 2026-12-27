package com.elementalregalia.set.ember;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.set.SetTracker;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.registry.ModNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Server-side combat mechanics for {@link EmberRecurveBowItem} ("Ráfaga de Caza" &
 * "Flechas de Rastreo Térmico") and full-set passive "Instinto de Brasa"
 * (requires all 4 {@code ember_ranger_*} pieces + {@code ember_recurve_bow}).
 */
public final class EmberRangerMechanics {
    public static final ResourceLocation INSTINCT_SPEED_MODIFIER_ID =
            ElementalRegalia.id("ember_ranger_instinct_speed");

    public static final double INSTINCT_SPEED_BONUS = 0.15;
    public static final int MOBILITY_BOOST_TICKS = 15;

    public static final long QUICK_SHOT_COOLDOWN_TICKS = 6L;
    public static final long THERMAL_SHOT_COOLDOWN_TICKS = 20L;
    public static final long COMBO_WINDOW_TICKS = 30L;

    public static final float DOUBLE_SHOT_DAMAGE = 3.5f;
    public static final float PRECISION_SHOT_DAMAGE = 4.5f;
    public static final float FINISHER_SHOT_DAMAGE = 6.5f;
    public static final float THERMAL_PRIMARY_DAMAGE = 9.0f;
    public static final float THERMAL_HOMING_DAMAGE = 4.0f;

    public static final int TRACKER_GLOW_TICKS = 80;
    public static final float IGNITED_BONUS_FIRE_DAMAGE = 2.0f;
    public static final double IGNITED_EXPLOSION_RADIUS = 2.0;
    public static final float IGNITED_EXPLOSION_DAMAGE = 2.5f;

    private static final DustParticleOptions ORANGE_ASH_DUST = new DustParticleOptions(0xFF6B1A, 0.85f);

    private EmberRangerMechanics() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(EmberRangerMechanics::onServerTick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(EmberRangerMechanics::onAllowDamage);
        ElementalRegalia.LOGGER.debug("Registered Ember Ranger bow combat and Instinto de Brasa mechanics.");
    }

    public static boolean hasFullSet(Player player) {
        return SetTracker.isWearingSet(player, EmberRangerSet.ID);
    }

    public static boolean hasFullSynergy(Player player) {
        return hasFullSet(player) && player.getMainHandItem().is(ModItems.EMBER_RECURVE_BOW);
    }

    private static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        EmberRangerPlayerData data = ModAttachments.getEmberData(player);
        ServerLevel level = player.serverLevel();
        long gameTime = level.getGameTime();
        boolean holdingBow = player.getMainHandItem().is(ModItems.EMBER_RECURVE_BOW);
        boolean fullSynergy = hasFullSynergy(player);
        boolean needsSync = false;

        // 1. Cancel thermal charge if bow is no longer held
        if (!holdingBow && (data.isChargingThermal() || data.getThermalChargeTicks() > 0)) {
            data.setChargingThermal(false);
            data.setThermalChargeTicks(0);
            needsSync = true;
        } else if (data.isChargingThermal()) {
            int nextCharge = Math.min(EmberRangerPlayerData.MAX_THERMAL_CHARGE_TICKS, data.getThermalChargeTicks() + 1);
            if (nextCharge != data.getThermalChargeTicks()) {
                data.setThermalChargeTicks(nextCharge);
                if (nextCharge == EmberRangerPlayerData.MAX_THERMAL_CHARGE_TICKS || nextCharge % 5 == 0) {
                    needsSync = true;
                }
            }
        }

        // 2. Expire 5-shot combo window after 30 ticks (1.5s) when Puntas Encendidas is not active
        if (data.getShotComboIndex() > 0
                && !data.isIgnitedTipsActive()
                && (gameTime - data.getLastShotTick()) > COMBO_WINDOW_TICKS) {
            data.setShotComboIndex(0);
            needsSync = true;
        }

        // 3. Puntas Encendidas countdown (requires full synergy); reset combo when it expires
        if (data.getIgnitedTipsTicks() > 0) {
            if (!fullSynergy) {
                data.setIgnitedTipsTicks(0);
                data.setShotComboIndex(0);
                needsSync = true;
            } else {
                data.decrementIgnitedTips();
                if (data.getIgnitedTipsTicks() == 0) {
                    data.setShotComboIndex(0);
                }
                needsSync = true;
            }
        }

        // 4. Ability cooldown & evade leap countdown (always syncs the final 1 -> 0 transition)
        if (data.decrementAbilityCooldown()) {
            needsSync = true;
        }
        if (data.decrementEvadeLeap()) {
            needsSync = true;
        }

        // 5. Mobility boost (+15% speed for 15 ticks after shooting or while holding left-click charge)
        data.decrementMobilityBoost();
        boolean speedActive = fullSynergy && (data.getMobilityBoostTicks() > 0 || data.isChargingThermal());
        updateInstinctSpeedModifier(player, speedActive);

        // 5. Sentido de Rastreador subtle orange ash particles on currently tracked glowing target
        if (fullSynergy && data.getTrackedTargetId() != -1 && gameTime % 6L == 0L) {
            Entity tracked = level.getEntity(data.getTrackedTargetId());
            if (tracked instanceof LivingEntity living && living.isAlive() && living.hasEffect(MobEffects.GLOWING)) {
                spawnTrackerAshParticles(level, living, 2);
            } else {
                data.setTrackedTargetId(-1);
            }
        }

        if (needsSync) {
            ModNetworking.syncEmberState(player);
        }
    }

    private static void updateInstinctSpeedModifier(ServerPlayer player, boolean active) {
        AttributeInstance speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr == null) {
            return;
        }
        boolean hasModifier = speedAttr.hasModifier(INSTINCT_SPEED_MODIFIER_ID);
        if (active == hasModifier) {
            return;
        }
        if (active) {
            speedAttr.addTransientModifier(new AttributeModifier(
                    INSTINCT_SPEED_MODIFIER_ID,
                    INSTINCT_SPEED_BONUS,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
        } else {
            speedAttr.removeModifier(INSTINCT_SPEED_MODIFIER_ID);
        }
    }

    /**
     * Instinto de Brasa: immunity to own/environmental fire damage (ON_FIRE, IN_FIRE, HOT_FLOOR).
     */
    private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer player) || !hasFullSynergy(player)) {
            return true;
        }
        if (source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.HOT_FLOOR)) {
            if (player.isOnFire()) {
                player.clearFire();
            }
            return false;
        }
        return true;
    }

    /**
     * Handles C2S {@link ModNetworking.EmberChargeStatePayload} for thermal charge tracking & speed boost.
     */
    public static void handleChargeState(ServerPlayer player, boolean charging) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        EmberRangerPlayerData data = ModAttachments.getEmberData(player);
        if (charging && player.getMainHandItem().is(ModItems.EMBER_RECURVE_BOW)) {
            data.setChargingThermal(true);
            if (data.getThermalChargeTicks() < 6) {
                data.setThermalChargeTicks(6);
            }
        } else {
            data.setChargingThermal(false);
            data.setThermalChargeTicks(0);
        }
        ModNetworking.syncEmberState(player);
    }

    /**
     * Handles C2S {@link ModNetworking.EmberQuickShotPayload} — "Ráfaga de Caza" (5-step combo).
     */
    public static void handleQuickShot(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        ItemStack bowStack = player.getMainHandItem();
        if (!bowStack.is(ModItems.EMBER_RECURVE_BOW)) {
            return;
        }

        ServerLevel level = player.serverLevel();
        long gameTime = level.getGameTime();
        EmberRangerPlayerData data = ModAttachments.getEmberData(player);

        if ((gameTime - data.getLastQuickShotTick()) < QUICK_SHOT_COOLDOWN_TICKS) {
            return;
        }

        if ((gameTime - data.getLastShotTick()) > COMBO_WINDOW_TICKS) {
            data.setShotComboIndex(0);
        }

        int step = data.getShotComboIndex();
        boolean fullSynergy = hasFullSynergy(player);
        boolean ignitedTips = fullSynergy && data.isIgnitedTipsActive();

        // Consumes 1 durability (no inventory arrows consumed)
        bowStack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

        if (step == 0 || step == 3) {
            // Pasos 1 y 4: 2 flechas QUICK ligeramente juntas (3.5 daño c/u)
            spawnEmberArrow(level, player, bowStack, EmberArrowEntity.Mode.QUICK, DOUBLE_SHOT_DAMAGE, ignitedTips, 2.95f, 0.25f, -1.15f, 0.0f, -0.10);
            spawnEmberArrow(level, player, bowStack, EmberArrowEntity.Mode.QUICK, DOUBLE_SHOT_DAMAGE, ignitedTips, 2.95f, 0.25f, 1.15f, 0.0f, 0.10);
        } else if (step == 1 || step == 2) {
            // Pasos 2 y 3: 1 flecha QUICK (4.5 daño)
            spawnEmberArrow(level, player, bowStack, EmberArrowEntity.Mode.QUICK, PRECISION_SHOT_DAMAGE, ignitedTips, 3.15f, 0.15f, 0.0f, 0.0f, 0.0);
        } else {
            // Paso 5 (comboIndex == 4): 1 flecha INCENDIARY_FINISHER (6.5 daño)
            spawnEmberArrow(level, player, bowStack, EmberArrowEntity.Mode.INCENDIARY_FINISHER, FINISHER_SHOT_DAMAGE, ignitedTips, 3.25f, 0.15f, 0.0f, 0.0f, 0.0);
            if (fullSynergy) {
                data.setIgnitedTipsTicks(EmberRangerPlayerData.MAX_IGNITED_TIPS_TICKS);
                level.playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.FIRECHARGE_USE,
                        SoundSource.PLAYERS,
                        0.60f,
                        1.45f
                );
                Vec3 lowMuzzle = player.position().add(0.0, 0.95, 0.0).add(player.getLookAngle().scale(1.25));
                level.sendParticles(ParticleTypes.SMALL_FLAME, lowMuzzle.x, lowMuzzle.y, lowMuzzle.z, 3, 0.14, 0.10, 0.14, 0.03);
            }
        }

        // Advance 0..4 combo cycle & update timestamps/mobility
        data.setShotComboIndex((step + 1) % 5);
        data.setLastShotTick(gameTime);
        data.setLastQuickShotTick(gameTime);
        data.setMobilityBoostTicks(MOBILITY_BOOST_TICKS);
        data.setChargingThermal(false);
        data.setThermalChargeTicks(0);
        data.recordShotEvent(step == 4 ? EmberRangerPlayerData.SHOT_KIND_FINISHER : EmberRangerPlayerData.SHOT_KIND_QUICK);

        float pitch = step == 4 ? 0.92f : (1.12f + step * 0.06f);
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARROW_SHOOT,
                SoundSource.PLAYERS,
                0.85f,
                pitch
        );

        ModNetworking.syncEmberState(player);
    }

    /**
     * Handles C2S {@link ModNetworking.EmberThermalShotPayload} — "Flechas de Rastreo Térmico".
     */
    public static void handleThermalShot(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        ItemStack bowStack = player.getMainHandItem();
        if (!bowStack.is(ModItems.EMBER_RECURVE_BOW)) {
            return;
        }

        ServerLevel level = player.serverLevel();
        long gameTime = level.getGameTime();
        EmberRangerPlayerData data = ModAttachments.getEmberData(player);

        if ((gameTime - data.getLastThermalShotTick()) < THERMAL_SHOT_COOLDOWN_TICKS) {
            return;
        }

        boolean fullSynergy = hasFullSynergy(player);
        boolean ignitedTips = fullSynergy && data.isIgnitedTipsActive();

        bowStack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);

        // 1 Flecha Principal recta y veloz (9.0 daño)
        spawnEmberArrow(level, player, bowStack, EmberArrowEntity.Mode.QUICK, THERMAL_PRIMARY_DAMAGE, ignitedTips, 3.55f, 0.05f, 0.0f, 0.0f, 0.0);

        // 3 Flechas THERMAL_HOMING (4.0 daño c/u) en ligero abanico que se curvan buscando enemigos
        spawnEmberArrow(level, player, bowStack, EmberArrowEntity.Mode.THERMAL_HOMING, THERMAL_HOMING_DAMAGE, ignitedTips, 2.35f, 0.15f, -9.5f, -2.5f, -0.22);
        spawnEmberArrow(level, player, bowStack, EmberArrowEntity.Mode.THERMAL_HOMING, THERMAL_HOMING_DAMAGE, ignitedTips, 2.40f, 0.15f, 0.0f, -5.5f, 0.0);
        spawnEmberArrow(level, player, bowStack, EmberArrowEntity.Mode.THERMAL_HOMING, THERMAL_HOMING_DAMAGE, ignitedTips, 2.35f, 0.15f, 9.5f, -2.5f, 0.22);

        data.setLastThermalShotTick(gameTime);
        data.setLastShotTick(gameTime);
        data.setMobilityBoostTicks(MOBILITY_BOOST_TICKS);
        data.setChargingThermal(false);
        data.setThermalChargeTicks(0);
        data.recordShotEvent(EmberRangerPlayerData.SHOT_KIND_THERMAL);

        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARROW_SHOOT,
                SoundSource.PLAYERS,
                1.0f,
                0.88f
        );
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.BLAZE_SHOOT,
                SoundSource.PLAYERS,
                0.55f,
                1.35f
        );

        Vec3 lowMuzzle = player.position().add(0.0, 0.95, 0.0).add(player.getLookAngle().scale(1.25));
        level.sendParticles(ParticleTypes.SMALL_FLAME, lowMuzzle.x, lowMuzzle.y, lowMuzzle.z, 4, 0.18, 0.12, 0.18, 0.04);

        ModNetworking.syncEmberState(player);
    }

    private static void spawnEmberArrow(
            ServerLevel level,
            ServerPlayer shooter,
            ItemStack bowStack,
            EmberArrowEntity.Mode mode,
            float damage,
            boolean ignitedTips,
            float velocity,
            float inaccuracy,
            float yawOffsetDeg,
            float pitchOffsetDeg,
            double lateralOffset
    ) {
        EmberArrowEntity arrow = new EmberArrowEntity(level, shooter, bowStack);
        arrow.configure(mode, damage, ignitedTips);

        if (lateralOffset != 0.0) {
            Vec3 look = shooter.getLookAngle();
            Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
            if (right.lengthSqr() > 1.0e-4) {
                right = right.normalize().scale(lateralOffset);
                arrow.setPos(arrow.getX() + right.x, arrow.getY() + right.y, arrow.getZ() + right.z);
            }
        }

        arrow.shootFromRotation(
                shooter,
                shooter.getXRot() + pitchOffsetDeg,
                shooter.getYRot() + yawOffsetDeg,
                0.0F,
                velocity,
                inaccuracy
        );
        level.addFreshEntity(arrow);
    }

    /**
     * Sentido de Rastreador: the last enemy damaged by an EmberArrowEntity receives
     * MobEffects.GLOWING for 80 ticks (4s) and subtle orange ash particles.
     */
    public static void onEmberArrowHitTarget(ServerPlayer shooter, LivingEntity target) {
        if (!hasFullSynergy(shooter) || !target.isAlive()) {
            return;
        }
        EmberRangerPlayerData data = ModAttachments.getEmberData(shooter);
        data.setTrackedTargetId(target.getId());
        target.addEffect(new MobEffectInstance(MobEffects.GLOWING, TRACKER_GLOW_TICKS, 0, false, false, true));
        spawnTrackerAshParticles(shooter.serverLevel(), target, 6);
    }

    /**
     * Puntas Encendidas mini ember explosion on impact: radius 2.0 blocks, 2.5 AoE fire damage,
     * never destroys blocks.
     */
    public static void triggerIgnitedMiniExplosion(
            ServerLevel level,
            Entity arrow,
            @Nullable Entity owner,
            Vec3 center
    ) {
        AABB box = new AABB(center, center).inflate(IGNITED_EXPLOSION_RADIUS);
        List<LivingEntity> victims = level.getEntitiesOfClass(
                LivingEntity.class,
                box,
                candidate -> isValidExplosionVictim(owner, center, candidate)
        );

        DamageSource fireSource = new DamageSource(
                level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.ON_FIRE),
                arrow,
                owner
        );

        for (LivingEntity victim : victims) {
            victim.invulnerableTime = 0;
            if (victim.hurtServer(level, fireSource, IGNITED_EXPLOSION_DAMAGE)) {
                victim.igniteForSeconds(2.0f);
            }
        }

        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density > 0.0f) {
            int flames = Math.max(3, Math.round(10 * density));
            int smoke = Math.max(2, Math.round(6 * density));
            level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z, flames, 0.45, 0.35, 0.45, 0.09);
            level.sendParticles(ParticleTypes.SMOKE, center.x, center.y, center.z, smoke, 0.40, 0.30, 0.40, 0.04);
            level.sendParticles(ORANGE_ASH_DUST, center.x, center.y, center.z, flames, 0.50, 0.35, 0.50, 0.02);
        }

        level.playSound(
                null,
                center.x, center.y, center.z,
                SoundEvents.FIRECHARGE_USE,
                SoundSource.PLAYERS,
                0.45f,
                1.55f
        );
    }

    private static boolean isValidExplosionVictim(@Nullable Entity owner, Vec3 center, LivingEntity candidate) {
        if (!candidate.isAlive() || candidate.isSpectator() || candidate == owner) {
            return false;
        }
        if (owner != null) {
            if (owner.isAlliedTo(candidate)) {
                return false;
            }
            if (owner instanceof LivingEntity livingOwner && candidate instanceof TamableAnimal tamable && tamable.isOwnedBy(livingOwner)) {
                return false;
            }
            if (candidate instanceof OwnableEntity ownable && owner.getUUID().equals(ownable.getOwnerUUID())) {
                return false;
            }
        }
        Vec3 closest = candidate.position().add(0.0, candidate.getBbHeight() * 0.5, 0.0);
        return closest.distanceToSqr(center) <= (IGNITED_EXPLOSION_RADIUS * IGNITED_EXPLOSION_RADIUS);
    }

    private static void spawnTrackerAshParticles(ServerLevel level, LivingEntity target, int baseCount) {
        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density <= 0.0f) {
            return;
        }
        int count = Math.max(1, Math.round(baseCount * density));
        Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        level.sendParticles(ORANGE_ASH_DUST, center.x, center.y, center.z, count, 0.30, 0.40, 0.30, 0.015);
    }
}
