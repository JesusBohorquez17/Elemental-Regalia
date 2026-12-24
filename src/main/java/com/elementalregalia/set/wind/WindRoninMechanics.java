package com.elementalregalia.set.wind;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.combat.IaijutsuCombatStyle;
import com.elementalregalia.core.set.SetTracker;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.registry.ModNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Full-set passive mechanics for the Wind Ronin set ("Flujo del Vendaval"):
 * - Light Step (+15% movement speed & fall damage immunity with wind VFX/SFX)
 * - Gust Charges (0..5, +8% attack speed per charge, decay after 160 ticks every 40 ticks)
 * - Ukenagashi deflection (5% per charge against physical/projectile damage, no knockback)
 * - Server-validated Air Jump (consumes 1 Gust Charge for mid-air leap)
 * - Aerial Execution hit feedback (+35% damage computed in TyphoonWhisperItem)
 */
public final class WindRoninMechanics {
    public static final ResourceLocation LIGHT_STEP_SPEED_ID =
            ElementalRegalia.id("wind_ronin_light_step_speed");
    public static final ResourceLocation GUST_ATTACK_SPEED_ID =
            ElementalRegalia.id("wind_ronin_gust_attack_speed");

    public static final double LIGHT_STEP_SPEED_BONUS = 0.15;
    public static final double ATTACK_SPEED_PER_CHARGE = 0.08;
    public static final int GUST_DECAY_DELAY_TICKS = 160;
    public static final int GUST_DECAY_INTERVAL_TICKS = 40;
    public static final float MIN_ATTACK_STRENGTH_FOR_CHARGE = 0.75f;
    public static final float FALL_VFX_MIN_DISTANCE = 3.5f;
    public static final double AIR_JUMP_VERTICAL_VELOCITY = 0.62;
    public static final double AIR_JUMP_HORIZONTAL_BOOST = 0.25;

    private static final DustParticleOptions CYAN_WIND_DUST = new DustParticleOptions(0x38ECFF, 1.15f);

    private WindRoninMechanics() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(WindRoninMechanics::onServerTick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(WindRoninMechanics::onAllowDamage);
        ElementalRegalia.LOGGER.debug("Registered Wind Ronin passive mechanics and Noto/Batto sheathing cycle.");
    }

    private static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    public static void tickPlayer(ServerPlayer player) {
        RoninPlayerData data = ModAttachments.getRoninData(player);
        long gameTime = player.serverLevel().getGameTime();
        boolean fullSet = SetTracker.isWearingSet(player, WindRoninSet.ID);
        boolean needsSync = false;

        data.decrementInvulnerableTicks();

        // 1. Light Step (+15% movement speed) - update attribute only when set state changes
        updateLightStepModifier(player, data, fullSet);

        // 2. Gust Charge decay: after 160 ticks without hitting, lose 1 charge every 40 ticks
        if (data.getGustCharges() > 0) {
            if (gameTime - data.getLastCombatTick() >= GUST_DECAY_DELAY_TICKS
                    && gameTime - data.getLastDecayTick() >= GUST_DECAY_INTERVAL_TICKS) {
                data.setGustCharges(data.getGustCharges() - 1);
                data.setLastDecayTick(gameTime);
                needsSync = true;
            }
        }

        // 3. Gust Charge attack speed (+8% per charge, max +40%) - update only when charges or set state change
        int effectiveCharges = fullSet ? data.getGustCharges() : 0;
        updateAttackSpeedModifier(player, data, effectiveCharges);

        // 4. Automatic Noto / Batto sheathing cycle for Typhoon Whisper
        if (tickNotoSheathingCycle(player, data, gameTime)) {
            needsSync = true;
        }

        data.setHadFullSetLastTick(fullSet);

        if (needsSync) {
            ModNetworking.syncCombatState(player);
        }
    }

    /**
     * Manages automatic sheathing (Noto) when switching to Typhoon Whisper or after 60 ticks (3.0s)
     * without attacking or casting Cyclone Slash.
     */
    private static boolean tickNotoSheathingCycle(ServerPlayer player, RoninPlayerData data, long gameTime) {
        boolean holdingKatana = player.getMainHandItem().is(ModItems.TYPHOON_WHISPER);
        boolean wasHolding = data.wasHoldingKatanaLastTick();
        boolean changed = false;

        if (holdingKatana) {
            if (!wasHolding) {
                // Newly switched to Typhoon Whisper: start sheathed in katana_saya (Noto)
                data.setComboIndex(0);
                data.setLastKatanaActionTick(gameTime);
                if (!data.isSheathed()) {
                    data.setSheathed(true);
                }
                playNotoSheatheSound(player.serverLevel(), player);
                changed = true;
            } else if (!data.isSheathed()) {
                if (CycloneSlashHandler.isCasting(player)
                        || data.getDashTicksRemaining() > 0
                        || data.getSheathingTicks() > 0) {
                    data.setLastKatanaActionTick(gameTime);
                } else {
                    long idleTicks = gameTime - data.getLastKatanaActionTick();
                    if (IaijutsuCombatStyle.INSTANCE.shouldAutoSheath(idleTicks, false)) {
                        data.setSheathed(true);
                        data.setComboIndex(0);
                        playNotoSheatheSound(player.serverLevel(), player);
                        changed = true;
                    }
                }
            }
        } else if (wasHolding) {
            // Unequipped or switched away from Typhoon Whisper: blade rests in katana_saya
            if (!data.isSheathed() || data.getComboIndex() != 0) {
                data.setSheathed(true);
                data.setComboIndex(0);
                changed = true;
            }
        }

        data.setHoldingKatanaLastTick(holdingKatana);
        return changed;
    }

    private static void playNotoSheatheSound(ServerLevel level, ServerPlayer player) {
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_IRON.value(),
                SoundSource.PLAYERS,
                0.65f,
                1.50f
        );
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_CHAIN.value(),
                SoundSource.PLAYERS,
                0.45f,
                1.70f
        );
    }

    public static void refreshAttackSpeedModifier(ServerPlayer player) {
        RoninPlayerData data = ModAttachments.getRoninData(player);
        int effectiveCharges = SetTracker.isWearingSet(player, WindRoninSet.ID) ? data.getGustCharges() : 0;
        updateAttackSpeedModifier(player, data, effectiveCharges);
    }

    private static void updateLightStepModifier(ServerPlayer player, RoninPlayerData data, boolean fullSet) {
        AttributeInstance speedAttr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speedAttr == null) {
            return;
        }
        boolean hasModifier = speedAttr.hasModifier(LIGHT_STEP_SPEED_ID);
        if (fullSet == data.hadFullSetLastTick() && fullSet == hasModifier) {
            return;
        }
        if (fullSet) {
            if (!hasModifier) {
                speedAttr.addTransientModifier(new AttributeModifier(
                        LIGHT_STEP_SPEED_ID,
                        LIGHT_STEP_SPEED_BONUS,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                ));
            }
        } else if (hasModifier) {
            speedAttr.removeModifier(LIGHT_STEP_SPEED_ID);
        }
    }

    private static void updateAttackSpeedModifier(ServerPlayer player, RoninPlayerData data, int effectiveCharges) {
        AttributeInstance attackSpeedAttr = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attackSpeedAttr == null) {
            return;
        }
        boolean hasModifier = attackSpeedAttr.hasModifier(GUST_ATTACK_SPEED_ID);
        if (effectiveCharges == data.getLastAttackSpeedChargeApplied()
                && ((effectiveCharges > 0) == hasModifier)) {
            return;
        }

        if (effectiveCharges > 0) {
            attackSpeedAttr.addOrUpdateTransientModifier(new AttributeModifier(
                    GUST_ATTACK_SPEED_ID,
                    ATTACK_SPEED_PER_CHARGE * effectiveCharges,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
            ));
        } else if (hasModifier) {
            attackSpeedAttr.removeModifier(GUST_ATTACK_SPEED_ID);
        }
        data.setLastAttackSpeedChargeApplied(effectiveCharges);
    }

    /**
     * Called by {@code CombatStyleHandler} once per directional strike that hits at least one enemy.
     * Grants +1 Gust Charge (or +2 total when triggered from a Batto lightning draw) if charged >= 75%.
     */
    public static void onCombatStyleHit(ServerPlayer attacker, float attackStrength, boolean wasBatto) {
        ServerLevel level = attacker.serverLevel();
        long gameTime = level.getGameTime();
        RoninPlayerData data = ModAttachments.getRoninData(attacker);
        data.setLastCombatTick(gameTime);

        if (SetTracker.isWearingSet(attacker, WindRoninSet.ID) && attackStrength >= MIN_ATTACK_STRENGTH_FOR_CHARGE) {
            int chargesToGrant = wasBatto ? 2 : 1;
            data.addGustCharges(chargesToGrant, gameTime, GUST_DECAY_DELAY_TICKS, GUST_DECAY_INTERVAL_TICKS);
            refreshAttackSpeedModifier(attacker);
        }
    }

    /**
     * Fallback hook if Typhoon Whisper hurts an entity outside {@code CombatStyleHandler}.
     */
    public static void onTyphoonWhisperHit(ServerPlayer attacker, LivingEntity target) {
        ServerLevel level = attacker.serverLevel();
        long gameTime = level.getGameTime();
        RoninPlayerData data = ModAttachments.getRoninData(attacker);

        float attackStrength = data.consumePendingAttackStrength(gameTime);
        if (SetTracker.isWearingSet(attacker, WindRoninSet.ID) && attackStrength >= MIN_ATTACK_STRENGTH_FOR_CHARGE) {
            boolean changed = data.addGustCharges(1, gameTime, GUST_DECAY_DELAY_TICKS, GUST_DECAY_INTERVAL_TICKS);
            refreshAttackSpeedModifier(attacker);
            if (changed) {
                ModNetworking.syncCombatState(attacker);
            }
        }

        // Aerial Execution visual feedback (damage bonus applied in TyphoonWhisperItem#getAttackDamageBonus)
        boolean aerialHit = data.consumePendingAerialHit(gameTime)
                || (!target.onGround() && !target.isInWater());
        if (aerialHit) {
            spawnAerialExecutionParticles(level, target);
        }
    }

    private static boolean onAllowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer player)) {
            return true;
        }

        RoninPlayerData data = ModAttachments.getRoninData(player);

        // Invulnerability window during Cyclone Slash dash + 5 extra ticks
        if (data.getInvulnerableTicks() > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }

        if (!SetTracker.isWearingSet(player, WindRoninSet.ID)) {
            return true;
        }

        ServerLevel level = player.serverLevel();

        // Paso Ligero: complete immunity to fall damage
        if (source.is(DamageTypes.FALL)) {
            if (player.fallDistance > FALL_VFX_MIN_DISTANCE) {
                spawnWindRingParticles(level, player.position().add(0.0, 0.1, 0.0), 1.1, 14, true);
                level.playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BREEZE_IDLE_AIR,
                        SoundSource.PLAYERS,
                        0.9f,
                        1.15f
                );
            }
            player.resetFallDistance();
            return false;
        }

        // Ukenagashi: 5% * gustCharges (configurable, default max 25%) to deflect physical & projectile damage
        int charges = data.getGustCharges();
        if (charges > 0 && isDeflectableByUkenagashi(source)) {
            float perCharge = Math.max(0.0f, ModConfig.get().ukenagashiChancePerCharge);
            float chance = Math.min(0.95f, perCharge * Math.min(charges, RoninPlayerData.MAX_GUST_CHARGES));
            if (chance > 0.0f && player.getRandom().nextFloat() < chance) {
                level.playSound(
                        null,
                        player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BREEZE_DEFLECT,
                        SoundSource.PLAYERS,
                        1.0f,
                        1.15f
                );
                spawnUkenagashiParticles(level, player);
                return false;
            }
        }

        return true;
    }

    /**
     * Allows deflecting physical entity attacks and projectiles while excluding fire,
     * poison/magic, wither, void, sonic boom, drowning, freezing, lightning, and environmental hazards.
     */
    private static boolean isDeflectableByUkenagashi(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypeTags.IS_FREEZING)
                || source.is(DamageTypeTags.IS_LIGHTNING)
                || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypes.MAGIC)
                || source.is(DamageTypes.INDIRECT_MAGIC)
                || source.is(DamageTypes.WITHER)
                || source.is(DamageTypes.SONIC_BOOM)
                || source.is(DamageTypes.STARVE)
                || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.DRAGON_BREATH)
                || source.is(DamageTypes.THORNS)) {
            return false;
        }

        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            return true;
        }

        return source.getDirectEntity() != null
                && !source.is(DamageTypeTags.BYPASSES_ARMOR)
                && !source.is(DamageTypeTags.WITCH_RESISTANT_TO);
    }

    /**
     * Server-validated handler for {@link ModNetworking.AirJumpPayload}.
     */
    public static void handleAirJumpRequest(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return;
        }
        if (player.onGround()
                || player.isInWater()
                || player.isFallFlying()
                || player.getAbilities().flying
                || player.isPassenger()
                || player.onClimbable()) {
            return;
        }
        if (!SetTracker.isWearingSet(player, WindRoninSet.ID)) {
            return;
        }

        RoninPlayerData data = ModAttachments.getRoninData(player);
        if (data.getGustCharges() < 1) {
            return;
        }

        data.setGustCharges(data.getGustCharges() - 1);
        refreshAttackSpeedModifier(player);
        player.resetFallDistance();

        Vec3 look = player.getLookAngle();
        Vec3 horizontalLook = new Vec3(look.x, 0.0, look.z);
        Vec3 horizontalBoost = horizontalLook.lengthSqr() > 1.0E-4
                ? horizontalLook.normalize().scale(AIR_JUMP_HORIZONTAL_BOOST)
                : Vec3.ZERO;

        Vec3 currentVel = player.getDeltaMovement();
        player.setDeltaMovement(
                currentVel.x + horizontalBoost.x,
                AIR_JUMP_VERTICAL_VELOCITY,
                currentVel.z + horizontalBoost.z
        );
        player.hurtMarked = true;

        ModNetworking.syncCombatState(player);

        ServerLevel level = player.serverLevel();
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.BREEZE_JUMP,
                SoundSource.PLAYERS,
                0.95f,
                1.1f
        );
        spawnWindRingParticles(level, player.position().add(0.0, 0.1, 0.0), 0.9, 16, true);
    }

    public static void spawnWindRingParticles(
            ServerLevel level,
            Vec3 center,
            double radius,
            int baseCount,
            boolean includeGustEmitter
    ) {
        int count = scaleParticles(baseCount);
        if (count <= 0) {
            return;
        }
        for (int i = 0; i < count; i++) {
            double angle = (Math.PI * 2.0 * i) / count;
            double dx = Math.cos(angle) * radius;
            double dz = Math.sin(angle) * radius;
            level.sendParticles(
                    ParticleTypes.CLOUD,
                    center.x + dx, center.y, center.z + dz,
                    1,
                    dx * 0.08, 0.03, dz * 0.08,
                    0.02
            );
        }
        if (includeGustEmitter) {
            level.sendParticles(
                    ParticleTypes.GUST_EMITTER_SMALL,
                    center.x, center.y + 0.1, center.z,
                    1,
                    0.0, 0.0, 0.0,
                    0.0
            );
        }
    }

    private static void spawnUkenagashiParticles(ServerLevel level, ServerPlayer player) {
        int cyanCount = scaleParticles(12);
        if (cyanCount <= 0) {
            return;
        }
        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.55, 0.0);
        level.sendParticles(CYAN_WIND_DUST, center.x, center.y, center.z, cyanCount, 0.45, 0.45, 0.45, 0.05);
        level.sendParticles(
                ParticleTypes.ELECTRIC_SPARK,
                center.x, center.y, center.z,
                Math.max(1, scaleParticles(8)),
                0.4, 0.4, 0.4,
                0.15
        );
        level.sendParticles(ParticleTypes.GUST, center.x, center.y, center.z, 1, 0.1, 0.1, 0.1, 0.0);
    }

    public static void spawnAerialExecutionParticles(ServerLevel level, LivingEntity target) {
        int critCount = scaleParticles(10);
        if (critCount <= 0) {
            return;
        }
        Vec3 center = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        level.sendParticles(ParticleTypes.CRIT, center.x, center.y, center.z, critCount, 0.35, 0.35, 0.35, 0.2);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(CYAN_WIND_DUST, center.x, center.y, center.z, Math.max(1, scaleParticles(6)), 0.3, 0.3, 0.3, 0.04);
    }

    public static int scaleParticles(int baseCount) {
        float density = Math.max(0.0f, ModConfig.get().particleDensity);
        if (density <= 0.0f) {
            return 0;
        }
        return Math.max(1, Math.round(baseCount * density));
    }
}
