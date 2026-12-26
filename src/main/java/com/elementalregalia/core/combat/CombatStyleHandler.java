package com.elementalregalia.core.combat;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.entity.vfx.ThunderCleaveArcEntity;
import com.elementalregalia.entity.vfx.ThunderShockwaveEntity;
import com.elementalregalia.entity.vfx.WindSlashArcEntity;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModEffects;
import com.elementalregalia.registry.ModEntities;
import com.elementalregalia.registry.ModNetworking;
import com.elementalregalia.set.thunder.BerserkerCombatStyle;
import com.elementalregalia.set.thunder.StormJarlMechanics;
import com.elementalregalia.set.thunder.StormJarlPlayerData;
import com.elementalregalia.set.wind.RoninPlayerData;
import com.elementalregalia.set.wind.WindRoninMechanics;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Server-authoritative Combat Style Engine:
 * - Advances {@code comboIndex} within the style's combo window (24 ticks / 1.2s) and resets on expiration.
 * - Executes directional arc/cone hit detection per {@link AttackStep.HitShape}
 *   ({@code HORIZONTAL_SWEEP}, {@code DIAGONAL_SLASH*}, {@code OVERHEAD_CLEAVE}, {@code THRUST}).
 * - Applies Batto lightning draw bonuses (+20% damage, +0.5 reach, +2 Gust Charges on hit) and Kirioroshi launch.
 * - Broadcasts {@link SpawnWindSlashVfxPayload} to the attacker and tracking clients.
 */
public final class CombatStyleHandler {
    private static final double MIN_CLOSE_HIT_DISTANCE = 0.65;
    private static final ThreadLocal<Boolean> EXECUTING_STYLE_ATTACK = ThreadLocal.withInitial(() -> false);

    private CombatStyleHandler() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(CombatStyleHandler::onServerTick);

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
                return InteractionResult.PASS;
            }
            ItemStack mainHand = player.getMainHandItem();
            if (!(mainHand.getItem() instanceof CombatStyleProvider)) {
                return InteractionResult.PASS;
            }
            // Allow breaking non-living entities (boats, minecarts, paintings, end crystals) via vanilla logic
            if (!(entity instanceof LivingEntity targetLiving)) {
                return InteractionResult.PASS;
            }
            // Let the client send ServerboundInteractPacket and reset local attack strength normally
            if (world.isClientSide()) {
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                executeStyleAttack(serverPlayer, targetLiving);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        ElementalRegalia.LOGGER.debug("Initialized CombatStyleHandler engine.");
    }

    public static boolean isExecutingStyleAttack() {
        return EXECUTING_STYLE_ATTACK.get();
    }

    private static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickComboWindow(player);
        }
    }

    /**
     * Automatically resets {@code comboIndex} to 0 when the weapon's combo window expires.
     */
    public static void tickComboWindow(ServerPlayer player) {
        long gameTime = player.serverLevel().getGameTime();

        RoninPlayerData roninData = ModAttachments.getRoninData(player);
        if (roninData.getComboIndex() != 0
                && roninData.getLastAttackTick() > 0L
                && (gameTime - roninData.getLastAttackTick()) > IaijutsuCombatStyle.INSTANCE.comboResetTicks()) {
            roninData.setComboIndex(0);
            ModNetworking.syncCombatState(player);
        }

        StormJarlPlayerData stormData = ModAttachments.getStormData(player);
        if (stormData.getComboIndex() != 0
                && stormData.getLastAttackTick() > 0L
                && (gameTime - stormData.getLastAttackTick()) > BerserkerCombatStyle.INSTANCE.comboResetTicks()) {
            stormData.setComboIndex(0);
            ModNetworking.syncStormState(player);
        }
    }

    /**
     * Executes a full server-side directional strike for the player's equipped {@link CombatStyleProvider} weapon.
     */
    public static void executeStyleAttack(ServerPlayer attacker, @Nullable LivingEntity primaryTarget) {
        if (attacker == null || !attacker.isAlive() || attacker.isSpectator()) {
            return;
        }

        ItemStack weaponStack = attacker.getMainHandItem();
        if (!(weaponStack.getItem() instanceof CombatStyleProvider provider)) {
            return;
        }

        CombatStyle style = provider.getCombatStyle();
        if (style instanceof BerserkerCombatStyle berserkerStyle) {
            executeBerserkerAttack(attacker, primaryTarget, weaponStack, berserkerStyle);
            return;
        }

        ServerLevel level = attacker.serverLevel();
        long gameTime = level.getGameTime();
        RoninPlayerData data = ModAttachments.getRoninData(attacker);

        // Ignore duplicate packets on the exact same tick or while actively casting Cyclone Slash
        if (data.getLastAttackTick() == gameTime
                || data.getDashTicksRemaining() > 0
                || data.getSheathingTicks() > 0) {
            return;
        }

        float attackStrength = attacker.getAttackStrengthScale(0.5f);
        attacker.resetAttackStrengthTicker();

        boolean wasBatto = style.supportsSheathing() && data.isSheathed();
        if (wasBatto) {
            data.setSheathed(false);
            playBattoUnsheatheSound(level, attacker);
        }

        // Resolve current AttackStep (Batto or expired combo window starts cleanly at Step 0: Nukitsuke)
        boolean comboExpired = data.getLastAttackTick() <= 0L
                || (gameTime - data.getLastAttackTick()) > style.comboResetTicks();
        int stepIndex = (wasBatto || comboExpired) ? 0 : data.getComboIndex();
        AttackStep step = style.getStep(stepIndex);

        // Advance comboIndex for the next strike within the 24-tick window
        int nextComboIndex = (stepIndex + 1) % style.stepCount();
        data.setComboIndex(nextComboIndex);
        data.setLastAttackTick(gameTime);
        data.setLastKatanaActionTick(gameTime);

        float stepDamageMult = (style instanceof IaijutsuCombatStyle iai)
                ? iai.computeStepDamageMultiplier(stepIndex, wasBatto)
                : (step.damageMultiplier() * (wasBatto ? style.sheathedDrawDamageMultiplier() : 1.0f));
        float extraReach = step.bonusReach() + (wasBatto ? style.sheathedDrawBonusReach() : 0.0f);
        double effectiveReach = attacker.entityInteractionRange() + extraReach;

        DamageSource damageSource = level.damageSources().playerAttack(attacker);
        List<LivingEntity> targets = collectTargetsInGeometry(
                level,
                attacker,
                step,
                effectiveReach,
                damageSource,
                primaryTarget
        );

        float strengthDamageScale = 0.2f + attackStrength * attackStrength * 0.8f;
        float baseAttributeDamage = (float) attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
        int hitCount = 0;

        EXECUTING_STYLE_ATTACK.set(true);
        try {
            for (LivingEntity target : targets) {
                boolean wasAirborne = !target.onGround() && !target.isInWater();

                float enchantedBase = EnchantmentHelper.modifyDamage(
                        level, weaponStack, target, damageSource, baseAttributeDamage
                );
                float enchantBonus = Math.max(0.0f, enchantedBase - baseAttributeDamage);
                float scaledDamage = (baseAttributeDamage * stepDamageMult * strengthDamageScale)
                        + (enchantBonus * (0.2f + 0.8f * attackStrength));
                float weaponPassiveBonus = weaponStack.getItem().getAttackDamageBonus(target, scaledDamage, damageSource);
                float finalDamage = Math.max(0.5f, scaledDamage + weaponPassiveBonus);

                if (target.hurtServer(level, damageSource, finalDamage)) {
                    hitCount++;
                    attacker.setLastHurtMob(target);

                    // Directional horizontal knockback
                    float sprintBonus = (attacker.isSprinting() && attackStrength > 0.85f) ? 0.35f : 0.0f;
                    float kbStrength = (0.4f * step.knockbackMultiplier() + sprintBonus)
                            * (0.4f + 0.6f * attackStrength);
                    if (kbStrength > 0.0f) {
                        double yawRad = Math.toRadians(attacker.getYRot());
                        target.knockback(kbStrength, Math.sin(yawRad), -Math.cos(yawRad));
                    }

                    // Kirioroshi (Step 3) vertical wind launch (vy = 0.35) to set up Aerial Execution
                    if (step.verticalLaunch() > 0.0f && attackStrength >= 0.5f) {
                        Vec3 vel = target.getDeltaMovement();
                        target.setDeltaMovement(vel.x, Math.max(vel.y, step.verticalLaunch()), vel.z);
                        target.hurtMarked = true;
                    }

                    EnchantmentHelper.doPostAttackEffects(level, target, damageSource);

                    if (wasAirborne || data.consumePendingAerialHit(gameTime)) {
                        WindRoninMechanics.spawnAerialExecutionParticles(level, target);
                    }
                }
            }
        } finally {
            EXECUTING_STYLE_ATTACK.set(false);
        }

        if (hitCount > 0) {
            weaponStack.hurtAndBreak(1, attacker, LivingEntity.getSlotForHand(InteractionHand.MAIN_HAND));
            attacker.causeFoodExhaustion(0.1f);
            WindRoninMechanics.onCombatStyleHit(attacker, attackStrength, wasBatto);
        }

        playStepSlashSound(level, attacker, stepIndex, step, hitCount > 0);
        if (style instanceof IaijutsuCombatStyle) {
            spawnSlashArcEntity(level, attacker, stepIndex, step, wasBatto);
        }
        broadcastSlashVfx(level, attacker, stepIndex, step, wasBatto, effectiveReach);
        ModNetworking.syncCombatState(attacker);
    }

    /**
     * Executes a server-authoritative Berserker del Norte greataxe strike for {@code thunderfang_axe}:
     * - 30-tick combo window across 3 steps (Barrido del Fiordo, Gancho de Colmillo, Hachazo del Jarl).
     * - Contraataque Trueno (+25% damage, extra knockback, metallic thunder SFX) when window is active.
     * - Overload Static bonus (+6%/charge, disabled with offhand shield) and Chain Lightning at 5 charges.
     */
    private static void executeBerserkerAttack(
            ServerPlayer attacker,
            @Nullable LivingEntity primaryTarget,
            ItemStack weaponStack,
            BerserkerCombatStyle style
    ) {
        ServerLevel level = attacker.serverLevel();
        long gameTime = level.getGameTime();
        StormJarlPlayerData data = ModAttachments.getStormData(attacker);

        if (data.getLastAttackTick() == gameTime) {
            return;
        }

        float attackStrength = attacker.getAttackStrengthScale(0.5f);
        attacker.resetAttackStrengthTicker();

        boolean comboExpired = data.getLastAttackTick() <= 0L
                || (gameTime - data.getLastAttackTick()) > style.comboResetTicks();
        int stepIndex = comboExpired ? 0 : data.getComboIndex();
        AttackStep step = style.getStep(stepIndex);

        data.setComboIndex((stepIndex + 1) % style.stepCount());
        data.setLastAttackTick(gameTime);

        boolean hasFullStormSet = StormJarlMechanics.hasFullSet(attacker);
        boolean counterActive = data.getCounterWindowTicks() > 0 && hasFullStormSet;
        float counterMult = counterActive ? BerserkerCombatStyle.COUNTER_DAMAGE_MULTIPLIER : 1.0f;
        float overloadMult = StormJarlMechanics.getOverloadDamageMultiplier(attacker);
        float totalMult = step.damageMultiplier() * overloadMult * counterMult;

        // Exact visual-to-hitbox reach without double-adding entityInteractionRange
        double effectiveReach = step.bonusReach();
        DamageSource damageSource = level.damageSources().playerAttack(attacker);
        List<LivingEntity> targets = collectTargetsInGeometry(
                level,
                attacker,
                step,
                effectiveReach,
                damageSource,
                primaryTarget
        );

        float strengthDamageScale = 0.2f + attackStrength * attackStrength * 0.8f;
        float baseAttributeDamage = (float) attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double yawRad = Math.toRadians(attacker.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
        Vec3 lateralRight = new Vec3(-forward.z, 0.0, forward.x);

        int hitCount = 0;
        LivingEntity firstHitTarget = null;

        EXECUTING_STYLE_ATTACK.set(true);
        try {
            for (LivingEntity target : targets) {
                boolean wasElectrified = hasFullStormSet && target.hasEffect(ModEffects.ELECTRIFIED);

                // Step 1 (Gancho de Colmillo): break/disable blocking shields before damage
                if (stepIndex == 1 && target instanceof Player targetPlayer && targetPlayer.isBlocking()) {
                    targetPlayer.getCooldowns().addCooldown(targetPlayer.getUseItem(), 100);
                    targetPlayer.stopUsingItem();
                    level.broadcastEntityEvent(targetPlayer, (byte) 30);
                }

                float enchantedBase = EnchantmentHelper.modifyDamage(
                        level, weaponStack, target, damageSource, baseAttributeDamage
                );
                float enchantBonus = Math.max(0.0f, enchantedBase - baseAttributeDamage);
                float scaledDamage = (baseAttributeDamage * totalMult * strengthDamageScale)
                        + (enchantBonus * (0.2f + 0.8f * attackStrength));
                float weaponPassiveBonus = weaponStack.getItem().getAttackDamageBonus(target, scaledDamage, damageSource);
                float finalDamage = Math.max(0.5f, scaledDamage + weaponPassiveBonus);

                if (target.hurtServer(level, damageSource, finalDamage)) {
                    hitCount++;
                    if (firstHitTarget == null) {
                        firstHitTarget = target;
                    }
                    attacker.setLastHurtMob(target);

                    // Remate Berserker: static lifesteal (+2.0 HP) when hitting an Electrified target in full set
                    if (wasElectrified) {
                        attacker.heal(BerserkerCombatStyle.ELECTRIFIED_LIFESTEAL_HEAL);
                        StormJarlMechanics.spawnElectricBurst(
                                level,
                                target.position().add(0.0, target.getBbHeight() * 0.55, 0.0),
                                8,
                                0.45
                        );
                    }

                    float sprintBonus = (attacker.isSprinting() && attackStrength > 0.85f) ? 0.35f : 0.0f;
                    float counterKb = counterActive ? BerserkerCombatStyle.COUNTER_EXTRA_KNOCKBACK : 0.0f;
                    float kbStrength = (0.4f * step.knockbackMultiplier() + sprintBonus + counterKb)
                            * (0.4f + 0.6f * attackStrength);
                    if (kbStrength > 0.0f) {
                        target.knockback(kbStrength, Math.sin(yawRad), -Math.cos(yawRad));
                    }

                    // Step 0 (Barrido del Fiordo): additional lateral sweep push
                    if (stepIndex == 0 && attackStrength >= 0.5f) {
                        double push = BerserkerCombatStyle.STEP0_LATERAL_PUSH * (0.4 + 0.6 * attackStrength);
                        target.push(lateralRight.x * push, 0.05, lateralRight.z * push);
                        target.hurtMarked = true;
                    }

                    // Step 2 (Hachazo del Jarl): apply Slowness II (12 ticks)
                    if (stepIndex == 2) {
                        target.addEffect(new MobEffectInstance(
                                MobEffects.MOVEMENT_SLOWDOWN,
                                BerserkerCombatStyle.FINISHER_SLOWNESS_TICKS,
                                BerserkerCombatStyle.FINISHER_SLOWNESS_AMPLIFIER
                        ));
                    }

                    EnchantmentHelper.doPostAttackEffects(level, target, damageSource);
                }
            }
        } finally {
            EXECUTING_STYLE_ATTACK.set(false);
        }

        // Step 2 (Hachazo del Jarl): mini frontal electric ground impact (2.0 blocks forward, radius 1.6 blocks)
        if (stepIndex == 2) {
            Vec3 impactCenter = attacker.position().add(forward.scale(BerserkerCombatStyle.FINISHER_IMPACT_FORWARD_OFFSET));
            Vec3 sparkCenter = impactCenter.add(0.0, 0.25, 0.0);
            StormJarlMechanics.spawnElectricBurst(level, sparkCenter, 12, 0.85);

            ThunderShockwaveEntity miniShockwave = new ThunderShockwaveEntity(ModEntities.THUNDER_SHOCKWAVE, level);
            miniShockwave.moveTo(impactCenter.x, impactCenter.y, impactCenter.z, attacker.getYRot(), 0.0F);
            miniShockwave.configure(
                    (float) BerserkerCombatStyle.FINISHER_IMPACT_RADIUS,
                    Math.max(1, data.getOverloadCharges()),
                    true,
                    ThunderShockwaveEntity.MINI_LIFETIME_TICKS
            );
            level.addFreshEntity(miniShockwave);

            AABB impactBox = new AABB(sparkCenter, sparkCenter).inflate(BerserkerCombatStyle.FINISHER_IMPACT_RADIUS);
            List<LivingEntity> impactTargets = level.getEntitiesOfClass(
                    LivingEntity.class,
                    impactBox,
                    e -> isValidTarget(attacker, level, e, damageSource)
                            && e.position().distanceToSqr(impactCenter) <= (BerserkerCombatStyle.FINISHER_IMPACT_RADIUS * BerserkerCombatStyle.FINISHER_IMPACT_RADIUS)
            );
            for (LivingEntity nearby : impactTargets) {
                nearby.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SLOWDOWN,
                        BerserkerCombatStyle.FINISHER_SLOWNESS_TICKS,
                        BerserkerCombatStyle.FINISHER_SLOWNESS_AMPLIFIER
                ));
            }
        }

        if (hitCount > 0) {
            weaponStack.hurtAndBreak(1, attacker, LivingEntity.getSlotForHand(InteractionHand.MAIN_HAND));
            attacker.causeFoodExhaustion(0.1f);

            if (counterActive) {
                data.setCounterWindowTicks(0);
                playThunderCounterSound(level, attacker);
                StormJarlMechanics.spawnElectricBurst(
                        level,
                        firstHitTarget.position().add(0.0, firstHitTarget.getBbHeight() * 0.55, 0.0),
                        16,
                        0.65
                );
            }

            StormJarlMechanics.onThunderfangHit(attacker, firstHitTarget, attackStrength, stepIndex == 2);
        }

        spawnThunderCleaveArcEntity(level, attacker, stepIndex, step, (float) effectiveReach, counterActive);
        playBerserkerStepSound(level, attacker, stepIndex, hitCount > 0);
        ModNetworking.syncStormState(attacker);
    }

    private static void spawnThunderCleaveArcEntity(
            ServerLevel level,
            ServerPlayer attacker,
            int stepIndex,
            AttackStep step,
            float effectiveReach,
            boolean isCounter
    ) {
        ThunderCleaveArcEntity arc = new ThunderCleaveArcEntity(ModEntities.THUNDER_CLEAVE_ARC, level);
        int lifetime = (stepIndex == 2)
                ? ThunderCleaveArcEntity.FINISHER_LIFETIME_TICKS
                : ThunderCleaveArcEntity.DEFAULT_LIFETIME_TICKS;
        Vec3 pivotPos = attacker.getEyePosition().add(0.0, -0.25, 0.0);
        arc.moveTo(pivotPos.x, pivotPos.y, pivotPos.z, attacker.getYRot(), attacker.getXRot());
        arc.configure(stepIndex, attacker.getYRot(), attacker.getXRot(), step.sweepAngleDegrees(), effectiveReach, isCounter, lifetime);
        level.addFreshEntity(arc);
    }

    private static void playThunderCounterSound(ServerLevel level, ServerPlayer player) {
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_THUNDER.value(),
                SoundSource.PLAYERS,
                1.0f,
                0.72f
        );
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ANVIL_LAND,
                SoundSource.PLAYERS,
                0.65f,
                0.60f
        );
    }

    private static void playBerserkerStepSound(
            ServerLevel level,
            ServerPlayer player,
            int stepIndex,
            boolean landedHit
    ) {
        float pitch = switch (stepIndex) {
            case 0 -> 0.86f;
            case 1 -> 0.94f;
            default -> 0.72f;
        };

        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS,
                1.0f,
                pitch
        );

        if (stepIndex == 2) {
            level.playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.MACE_SMASH_GROUND,
                    SoundSource.PLAYERS,
                    0.85f,
                    0.85f
            );
        }

        if (landedHit) {
            level.playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_STRONG,
                    SoundSource.PLAYERS,
                    0.95f,
                    pitch
            );
        }
    }

    /**
     * Collects all valid enemy {@link LivingEntity} targets inside the {@link AttackStep}'s 3D arc/cone geometry.
     */
    public static List<LivingEntity> collectTargetsInGeometry(
            ServerLevel level,
            ServerPlayer attacker,
            AttackStep step,
            double effectiveReach,
            DamageSource damageSource,
            @Nullable LivingEntity primaryTarget
    ) {
        Vec3 eyePos = attacker.getEyePosition();
        Vec3 lookDir = attacker.getLookAngle().normalize();
        Vec3 horizForward = computeHorizontalForward(attacker, lookDir);

        // Orthonormal basis aligned with player's view direction
        Vec3 worldUp = Math.abs(lookDir.y) > 0.98
                ? new Vec3(-Math.sin(Math.toRadians(attacker.getYRot())), 0.0, Math.cos(Math.toRadians(attacker.getYRot())))
                : new Vec3(0.0, 1.0, 0.0);
        Vec3 right = lookDir.cross(worldUp).normalize();
        Vec3 up = right.cross(lookDir).normalize();

        double maxReachSqr = effectiveReach * effectiveReach;
        AABB searchBox = attacker.getBoundingBox().inflate(effectiveReach + 0.5);
        List<LivingEntity> candidates = level.getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> isValidTarget(attacker, level, entity, damageSource)
        );

        List<LivingEntity> matches = new ArrayList<>();
        for (LivingEntity candidate : candidates) {
            Vec3 targetCenter = candidate.position().add(0.0, candidate.getBbHeight() * 0.55, 0.0);
            if (eyePos.distanceToSqr(targetCenter) > maxReachSqr) {
                continue;
            }

            AABB targetBox = candidate.getBoundingBox();
            boolean isPrimaryClicked = (primaryTarget != null && candidate == primaryTarget);
            if (!isPrimaryClicked && !matchesStepShape(eyePos, lookDir, horizForward, right, up, candidate, targetBox, step, effectiveReach)) {
                continue;
            }

            if (!hasClearSlashLineOfSight(level, attacker, eyePos, candidate)) {
                continue;
            }

            matches.add(candidate);
        }

        matches.sort(Comparator.comparingDouble(e -> e.distanceToSqr(attacker)));
        return matches;
    }

    private static boolean matchesStepShape(
            Vec3 eyePos,
            Vec3 lookDir,
            Vec3 horizForward,
            Vec3 right,
            Vec3 up,
            LivingEntity candidate,
            AABB targetBox,
            AttackStep step,
            double effectiveReach
    ) {
        Vec3 targetCenter = candidate.position().add(0.0, candidate.getBbHeight() * 0.55, 0.0);
        Vec3 toTarget = targetCenter.subtract(eyePos);
        double centerDist = toTarget.length();
        if (centerDist < MIN_CLOSE_HIT_DISTANCE) {
            return true;
        }

        double halfAngleCos = Math.cos(Math.toRadians(step.sweepAngleDegrees() / 2.0));

        return switch (step.hitShape()) {
            case HORIZONTAL_SWEEP -> {
                Vec3 horizToTarget = new Vec3(toTarget.x, 0.0, toTarget.z);
                double horizLen = horizToTarget.length();
                if (horizLen < MIN_CLOSE_HIT_DISTANCE) {
                    yield Math.abs(toTarget.y) <= 1.55;
                }
                double cos = horizToTarget.scale(1.0 / horizLen).dot(horizForward);
                double allowedVertical = 1.25 + Math.abs(lookDir.y) * effectiveReach + candidate.getBbHeight() * 0.4;
                yield cos >= halfAngleCos && Math.abs(toTarget.y) <= allowedVertical;
            }
            case DIAGONAL_SLASH, DIAGONAL_SLASH_DOWN, DIAGONAL_SLASH_UP -> {
                double rollDeg = switch (step.hitShape()) {
                    case DIAGONAL_SLASH_DOWN -> (step.vfxRollDegrees() != 0.0f ? step.vfxRollDegrees() : -45.0);
                    case DIAGONAL_SLASH_UP -> (step.vfxRollDegrees() != 0.0f ? step.vfxRollDegrees() : 45.0);
                    default -> step.vfxRollDegrees();
                };
                double rollRad = Math.toRadians(rollDeg);
                // Normal to the tilted slash plane
                Vec3 planeNormal = up.scale(Math.cos(rollRad)).subtract(right.scale(Math.sin(rollRad)));
                double offPlaneDist = Math.abs(toTarget.dot(planeNormal));
                double maxOffPlane = 0.95 + candidate.getBbHeight() * 0.35 + candidate.getBbWidth() * 0.30;

                Vec3 dirNorm = toTarget.scale(1.0 / centerDist);
                yield dirNorm.dot(lookDir) >= halfAngleCos && offPlaneDist <= maxOffPlane;
            }
            case OVERHEAD_CLEAVE -> {
                // Vertical cleave plane: strict half-angle cone + focused lateral/vertical bounds
                double forwardDot = toTarget.dot(horizForward);
                double lateralDist = Math.abs(toTarget.dot(right));
                double maxLateral = 0.85 + candidate.getBbWidth() * 0.4;
                Vec3 horizToTarget = new Vec3(toTarget.x, 0.0, toTarget.z);
                double horizCos = horizToTarget.lengthSqr() > 1.0E-4
                        ? horizToTarget.normalize().dot(horizForward)
                        : 1.0;
                yield forwardDot >= 0.0
                        && horizCos >= halfAngleCos
                        && lateralDist <= maxLateral
                        && Math.abs(toTarget.y) <= (2.10 + candidate.getBbHeight() * 0.5);
            }
            case THRUST -> {
                // Narrow precision ray/capsule along lookDir
                Vec3 rayEnd = eyePos.add(lookDir.scale(effectiveReach + 0.35));
                boolean intersectsCapsule = targetBox.inflate(0.38).clip(eyePos, rayEnd).isPresent()
                        || targetBox.inflate(0.38).contains(eyePos);
                if (intersectsCapsule) {
                    yield true;
                }
                double thrustHalfCos = Math.cos(Math.toRadians(Math.min(22.0, Math.max(10.0, step.sweepAngleDegrees() * 0.5))));
                yield toTarget.scale(1.0 / centerDist).dot(lookDir) >= thrustHalfCos;
            }
        };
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

    private static boolean hasClearSlashLineOfSight(
            ServerLevel level,
            ServerPlayer attacker,
            Vec3 eyePos,
            LivingEntity target
    ) {
        Vec3 targetMid = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        BlockHitResult midHit = level.clip(new ClipContext(
                eyePos, targetMid, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, attacker
        ));
        if (midHit.getType() == HitResult.Type.MISS) {
            return true;
        }
        Vec3 targetEye = target.getEyePosition();
        BlockHitResult eyeHit = level.clip(new ClipContext(
                eyePos, targetEye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, attacker
        ));
        return eyeHit.getType() == HitResult.Type.MISS;
    }

    private static Vec3 computeHorizontalForward(Entity entity, Vec3 lookDir) {
        Vec3 horiz = new Vec3(lookDir.x, 0.0, lookDir.z);
        if (horiz.lengthSqr() > 1.0E-4) {
            return horiz.normalize();
        }
        double yawRad = Math.toRadians(entity.getYRot());
        return new Vec3(-Math.sin(yawRad), 0.0, Math.cos(yawRad));
    }

    private static double distanceToAabb(Vec3 point, AABB box) {
        double cx = Math.max(box.minX, Math.min(point.x, box.maxX));
        double cy = Math.max(box.minY, Math.min(point.y, box.maxY));
        double cz = Math.max(box.minZ, Math.min(point.z, box.maxZ));
        double dx = point.x - cx;
        double dy = point.y - cy;
        double dz = point.z - cz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void playBattoUnsheatheSound(ServerLevel level, ServerPlayer player) {
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.TRIDENT_THROW.value(),
                SoundSource.PLAYERS,
                0.95f,
                1.70f
        );
        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_CHAIN.value(),
                SoundSource.PLAYERS,
                0.85f,
                1.85f
        );
    }

    private static void playStepSlashSound(
            ServerLevel level,
            ServerPlayer player,
            int stepIndex,
            AttackStep step,
            boolean landedHit
    ) {
        float pitch = switch (stepIndex) {
            case 0 -> 1.18f;
            case 1 -> 1.06f;
            case 2 -> 1.24f;
            default -> 0.88f;
        };

        level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS,
                0.95f,
                pitch
        );

        if (step.hitShape() == AttackStep.HitShape.OVERHEAD_CLEAVE) {
            level.playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BREEZE_SHOOT,
                    SoundSource.PLAYERS,
                    0.85f,
                    1.25f
            );
        }

        if (landedHit) {
            level.playSound(
                    null,
                    player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PLAYER_ATTACK_STRONG,
                    SoundSource.PLAYERS,
                    0.8f,
                    pitch
            );
        }
    }

    private static void spawnSlashArcEntity(
            ServerLevel level,
            ServerPlayer attacker,
            int stepIndex,
            AttackStep step,
            boolean wasBatto
    ) {
        WindSlashArcEntity slashEntity = new WindSlashArcEntity(ModEntities.WIND_SLASH_ARC, level);

        int slashType = switch (stepIndex) {
            case 1 -> WindSlashArcEntity.SLASH_DIAGONAL_DOWN;
            case 2 -> WindSlashArcEntity.SLASH_DIAGONAL_UP;
            case 3 -> WindSlashArcEntity.SLASH_VERTICAL;
            default -> switch (step.hitShape()) {
                case DIAGONAL_SLASH_DOWN -> WindSlashArcEntity.SLASH_DIAGONAL_DOWN;
                case DIAGONAL_SLASH_UP -> WindSlashArcEntity.SLASH_DIAGONAL_UP;
                case OVERHEAD_CLEAVE -> WindSlashArcEntity.SLASH_VERTICAL;
                default -> WindSlashArcEntity.SLASH_HORIZONTAL;
            };
        };

        int lifetimeTicks = (stepIndex == 3 || slashType == WindSlashArcEntity.SLASH_VERTICAL)
                ? WindSlashArcEntity.FINISHER_LIFETIME_TICKS
                : WindSlashArcEntity.DEFAULT_LIFETIME_TICKS;

        Vec3 look = attacker.getLookAngle().normalize();
        Vec3 spawnPos = attacker.getEyePosition()
                .add(0.0, -0.12, 0.0)
                .add(look.scale(1.1));

        slashEntity.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, attacker.getYRot(), attacker.getXRot());
        slashEntity.configure(slashType, attacker.getYRot(), attacker.getXRot(), wasBatto, lifetimeTicks);
        level.addFreshEntity(slashEntity);
    }

    private static void broadcastSlashVfx(
            ServerLevel level,
            ServerPlayer attacker,
            int stepIndex,
            AttackStep step,
            boolean wasBatto,
            double effectiveReach
    ) {
        Vec3 look = attacker.getLookAngle().normalize();
        double arcDistance = Math.min(2.35, Math.max(1.35, effectiveReach * 0.52));
        Vec3 origin = attacker.getEyePosition()
                .add(0.0, -0.22, 0.0)
                .add(look.scale(arcDistance));

        SpawnWindSlashVfxPayload payload = new SpawnWindSlashVfxPayload(
                attacker.getUUID(),
                stepIndex,
                origin.x,
                origin.y,
                origin.z,
                attacker.getYRot(),
                attacker.getXRot(),
                step.hitShape().ordinal(),
                step.sweepAngleDegrees(),
                step.vfxRollDegrees(),
                wasBatto
        );

        ServerPlayNetworking.send(attacker, payload);
        for (ServerPlayer watcher : PlayerLookup.tracking(attacker)) {
            if (watcher != attacker) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }
}
