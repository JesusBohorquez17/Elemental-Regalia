package com.elementalregalia.set.ember;

import com.elementalregalia.registry.ModEffects;
import com.elementalregalia.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * Custom high-velocity ember projectile for {@link EmberRecurveBowItem}.
 * Supports {@link Mode#QUICK}, {@link Mode#INCENDIARY_FINISHER}, and {@link Mode#THERMAL_HOMING},
 * reduced gravity (~0.02), no pickup, 20-tick ground despawn, and ignited-tips ember effects.
 */
public class EmberArrowEntity extends AbstractArrow {
    public enum Mode {
        QUICK(0),
        INCENDIARY_FINISHER(1),
        THERMAL_HOMING(2),
        SIGNAL_FLARE(3);

        private final int id;

        Mode(int id) {
            this.id = id;
        }

        public int id() {
            return id;
        }

        public static Mode byId(int id) {
            for (Mode mode : values()) {
                if (mode.id == id) {
                    return mode;
                }
            }
            return QUICK;
        }
    }

    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(EmberArrowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_IGNITED =
            SynchedEntityData.defineId(EmberArrowEntity.class, EntityDataSerializers.BOOLEAN);

    private static final double REDUCED_GRAVITY = 0.02;
    private static final double SIGNAL_FLARE_GRAVITY = 0.004;
    private static final int SIGNAL_FLARE_MAX_TICKS = 12;
    private static final int GROUND_DESPAWN_TICKS = 20;
    private static final int MAX_FLIGHT_TICKS = 140;
    private static final double HOMING_RADIUS = 14.0;
    private static final double HOMING_CONE_MIN_DOT = 0.30;
    private static final double HOMING_TURN_BLEND = 0.22;

    private float exactDamage = 4.5f;
    private int groundedTicks = 0;
    private int flightTicks = 0;
    private boolean impactTriggered = false;

    public EmberArrowEntity(EntityType<? extends EmberArrowEntity> type, Level level) {
        super(type, level);
        this.pickup = Pickup.DISALLOWED;
    }

    public EmberArrowEntity(Level level, LivingEntity owner, @Nullable ItemStack weaponStack) {
        super(
                ModEntities.EMBER_ARROW,
                owner,
                level,
                new ItemStack(Items.ARROW),
                weaponStack == null || weaponStack.isEmpty() ? null : weaponStack.copy()
        );
        this.pickup = Pickup.DISALLOWED;
    }

    public void configure(Mode mode, float exactDamage, boolean ignitedTips) {
        this.entityData.set(DATA_MODE, mode.id());
        this.entityData.set(DATA_IGNITED, ignitedTips);
        this.exactDamage = exactDamage;
        this.setBaseDamage(exactDamage);
        this.pickup = Pickup.DISALLOWED;
    }

    public Mode getMode() {
        return Mode.byId(this.entityData.get(DATA_MODE));
    }

    public boolean isIgnited() {
        return this.entityData.get(DATA_IGNITED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MODE, Mode.QUICK.id());
        builder.define(DATA_IGNITED, false);
    }

    @Override
    protected double getDefaultGravity() {
        return getMode() == Mode.SIGNAL_FLARE ? SIGNAL_FLARE_GRAVITY : REDUCED_GRAVITY;
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Items.ARROW);
    }

    @Override
    protected boolean tryPickup(Player player) {
        return false;
    }

    @Override
    protected void tickDespawn() {
        this.groundedTicks++;
        if (this.groundedTicks >= GROUND_DESPAWN_TICKS) {
            this.discard();
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.isInGround()) {
            this.flightTicks++;
            if (!this.level().isClientSide()) {
                if (getMode() == Mode.SIGNAL_FLARE && this.flightTicks >= SIGNAL_FLARE_MAX_TICKS) {
                    if (!this.impactTriggered) {
                        this.impactTriggered = true;
                        PreyMarkHandler.detonateSignalFlare((ServerLevel) this.level(), this, this.getOwner(), this.position());
                    }
                    this.discard();
                    return;
                }
                if (this.flightTicks >= MAX_FLIGHT_TICKS) {
                    this.discard();
                    return;
                }
                if (getMode() == Mode.THERMAL_HOMING) {
                    applyThermalHoming();
                }
            }

            if (this.level().isClientSide()) {
                spawnTrailParticles();
            }
        }
    }

    private void applyThermalHoming() {
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        if (speed < 0.15) {
            return;
        }
        Vec3 forward = vel.scale(1.0 / speed);
        Vec3 arrowPos = this.position();
        Entity owner = this.getOwner();

        AABB searchBox = this.getBoundingBox().inflate(HOMING_RADIUS);
        List<LivingEntity> candidates = this.level().getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                candidate -> isValidHomingTarget(owner, arrowPos, forward, candidate)
        );
        if (candidates.isEmpty()) {
            return;
        }

        candidates.sort(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(arrowPos)));
        LivingEntity target = candidates.get(0);
        Vec3 targetCenter = target.position().add(0.0, target.getBbHeight() * 0.55, 0.0);
        Vec3 toTarget = targetCenter.subtract(arrowPos);
        if (toTarget.lengthSqr() < 1.0e-5) {
            return;
        }

        Vec3 desiredDir = toTarget.normalize();
        Vec3 curvedDir = forward.lerp(desiredDir, HOMING_TURN_BLEND).normalize();
        Vec3 newVel = curvedDir.scale(speed);
        this.setDeltaMovement(newVel);

        double horiz = newVel.horizontalDistance();
        this.setYRot((float) (Mth.atan2(newVel.x, newVel.z) * (180.0 / Math.PI)));
        this.setXRot((float) (Mth.atan2(newVel.y, horiz) * (180.0 / Math.PI)));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
        this.hasImpulse = true;
    }

    private boolean isValidHomingTarget(@Nullable Entity owner, Vec3 arrowPos, Vec3 forward, LivingEntity candidate) {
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
        boolean hostile = candidate instanceof Enemy
                || (candidate instanceof Mob mob && owner != null && mob.getTarget() == owner)
                || (candidate instanceof Player other && owner instanceof Player && !owner.isAlliedTo(other) && other.canBeSeenAsEnemy());
        if (!hostile) {
            return false;
        }
        Vec3 center = candidate.position().add(0.0, candidate.getBbHeight() * 0.55, 0.0);
        Vec3 delta = center.subtract(arrowPos);
        double distSqr = delta.lengthSqr();
        if (distSqr > HOMING_RADIUS * HOMING_RADIUS || distSqr < 1.0e-4) {
            return false;
        }
        return forward.dot(delta.normalize()) >= HOMING_CONE_MIN_DOT;
    }

    private void spawnTrailParticles() {
        if (this.tickCount <= 2) {
            return;
        }
        Mode mode = getMode();
        boolean ignited = isIgnited();
        int interval = (mode == Mode.QUICK && !ignited) ? 2 : 1;
        if (this.tickCount % interval != 0) {
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        double px = this.getX() - vel.x * 0.25;
        double py = this.getY() - vel.y * 0.25;
        double pz = this.getZ() - vel.z * 0.25;

        boolean earlyTicks = this.tickCount <= 5;
        if (mode == Mode.SIGNAL_FLARE) {
            this.level().addParticle(
                    earlyTicks ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME,
                    px, py, pz,
                    -vel.x * 0.03, -vel.y * 0.03 + 0.01, -vel.z * 0.03
            );
            if (!earlyTicks) {
                this.level().addParticle(
                        ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        px, py, pz,
                        0.0, 0.012, 0.0
                );
            }
            return;
        }

        this.level().addParticle(
                (!earlyTicks && (ignited || mode != Mode.QUICK)) ? ParticleTypes.FLAME : ParticleTypes.SMALL_FLAME,
                px, py, pz,
                -vel.x * 0.02, -vel.y * 0.02 + 0.005, -vel.z * 0.02
        );

        if (this.tickCount % 3 == 0) {
            this.level().addParticle(
                    ParticleTypes.SMOKE,
                    px, py, pz,
                    0.0, 0.006, 0.0
            );
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hitResult) {
        if (this.level().isClientSide()) {
            return;
        }
        ServerLevel serverLevel = (ServerLevel) this.level();
        Entity target = hitResult.getEntity();
        Entity owner = this.getOwner();
        if (target == owner) {
            return;
        }

        Mode mode = getMode();
        if (mode == Mode.SIGNAL_FLARE) {
            if (!this.impactTriggered) {
                this.impactTriggered = true;
                PreyMarkHandler.detonateSignalFlare(serverLevel, this, owner, hitResult.getLocation());
            }
            this.discard();
            return;
        }

        boolean ignited = isIgnited();
        boolean hadPreyMark = target instanceof LivingEntity livingCheck && livingCheck.hasEffect(ModEffects.PREY_MARK);
        DamageSource arrowSource = this.damageSources().arrow(this, owner != null ? owner : this);

        float damageToDeal = this.exactDamage;
        if (ignited && target instanceof LivingEntity livingTarget) {
            float armor = (float) livingTarget.getArmorValue();
            float toughness = (float) livingTarget.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
            if (armor > 0.0f) {
                float normalPost = CombatRules.getDamageAfterAbsorb(livingTarget, damageToDeal, arrowSource, armor, toughness);
                float piercedPost = CombatRules.getDamageAfterAbsorb(livingTarget, damageToDeal, arrowSource, armor * 0.80f, toughness);
                if (normalPost > 0.01f && piercedPost > normalPost) {
                    damageToDeal *= (piercedPost / normalPost);
                }
            }
        }

        if (target instanceof LivingEntity livingTarget) {
            livingTarget.invulnerableTime = 0;
        }

        boolean hurt = target.hurtServer(serverLevel, arrowSource, damageToDeal);
        if (hurt) {
            serverLevel.playSound(
                    null,
                    this.getX(), this.getY(), this.getZ(),
                    SoundEvents.ARROW_HIT,
                    SoundSource.PLAYERS,
                    0.85f,
                    1.15f / (serverLevel.random.nextFloat() * 0.2f + 0.9f)
            );

            if (mode == Mode.THERMAL_HOMING) {
                target.igniteForSeconds(4.0f);
            }

            if (mode == Mode.INCENDIARY_FINISHER) {
                target.igniteForSeconds(3.0f);
                triggerFinisherSparkBurst(serverLevel, hitResult.getLocation());
            }

            if (ignited) {
                if (target.isAlive()) {
                    if (target instanceof LivingEntity livingTarget) {
                        livingTarget.invulnerableTime = 0;
                    }
                    DamageSource fireSource = new DamageSource(
                            serverLevel.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.ON_FIRE),
                            this,
                            owner
                    );
                    target.hurtServer(serverLevel, fireSource, EmberRangerMechanics.IGNITED_BONUS_FIRE_DAMAGE);
                    target.igniteForSeconds(3.0f);
                }
                EmberRangerMechanics.triggerIgnitedMiniExplosion(serverLevel, this, owner, hitResult.getLocation());
            }

            if (target instanceof LivingEntity livingTarget) {
                if (owner instanceof ServerPlayer shooter && hadPreyMark) {
                    PreyMarkHandler.tryTriggerMarkDetonation(serverLevel, shooter, this, livingTarget, true);
                }
                this.doPostHurtEffects(livingTarget);
                if (owner instanceof ServerPlayer shooter) {
                    EmberRangerMechanics.onEmberArrowHitTarget(shooter, livingTarget);
                }
            }

            this.impactTriggered = true;
            this.discard();
        } else {
            this.setDeltaMovement(this.getDeltaMovement().scale(-0.1));
            this.setYRot(this.getYRot() + 180.0F);
            this.yRotO += 180.0F;
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        super.onHitBlock(blockHitResult);
        if (this.level().isClientSide() || this.impactTriggered) {
            return;
        }
        this.impactTriggered = true;
        ServerLevel serverLevel = (ServerLevel) this.level();
        Vec3 hitPos = blockHitResult.getLocation();

        if (getMode() == Mode.SIGNAL_FLARE) {
            PreyMarkHandler.detonateSignalFlare(serverLevel, this, this.getOwner(), hitPos);
            this.discard();
            return;
        }

        if (getMode() == Mode.INCENDIARY_FINISHER) {
            triggerFinisherSparkBurst(serverLevel, hitPos);
        }
        if (isIgnited()) {
            EmberRangerMechanics.triggerIgnitedMiniExplosion(serverLevel, this, this.getOwner(), hitPos);
        }
    }

    private void triggerFinisherSparkBurst(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 12, 0.28, 0.24, 0.28, 0.08);
        level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 8, 0.25, 0.20, 0.25, 0.04);
        level.sendParticles(ParticleTypes.LAVA, pos.x, pos.y, pos.z, 5, 0.20, 0.15, 0.20, 0.02);
        level.playSound(
                null,
                pos.x, pos.y, pos.z,
                SoundEvents.FIRECHARGE_USE,
                SoundSource.PLAYERS,
                0.55f,
                1.45f
        );
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("EmberMode", getMode().id());
        tag.putBoolean("EmberIgnited", isIgnited());
        tag.putFloat("ExactDamage", this.exactDamage);
        tag.putInt("GroundedTicks", this.groundedTicks);
        tag.putInt("FlightTicks", this.flightTicks);
        tag.putBoolean("ImpactTriggered", this.impactTriggered);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("EmberMode")) {
            this.entityData.set(DATA_MODE, tag.getInt("EmberMode"));
        }
        if (tag.contains("EmberIgnited")) {
            this.entityData.set(DATA_IGNITED, tag.getBoolean("EmberIgnited"));
        }
        if (tag.contains("ExactDamage")) {
            this.exactDamage = tag.getFloat("ExactDamage");
        }
        this.groundedTicks = tag.getInt("GroundedTicks");
        this.flightTicks = tag.getInt("FlightTicks");
        this.impactTriggered = tag.getBoolean("ImpactTriggered");
        this.pickup = Pickup.DISALLOWED;
    }
}
