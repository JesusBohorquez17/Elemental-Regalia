package com.elementalregalia.entity.vfx;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;

/**
 * Short-lived, non-collidable 3D emissive greataxe cleave arc VFX entity
 * synchronized 1:1 with the 3 Berserker del Norte combo steps:
 * - Step 0: Horizontal sweep (100 deg, reach 3.4)
 * - Step 1: Diagonal ascending hook (90 deg, reach 3.3)
 * - Step 2: Vertical overhead cleave (55 deg, reach 3.2)
 */
public class ThunderCleaveArcEntity extends Entity {
    public static final int STEP_HORIZONTAL = 0;
    public static final int STEP_DIAGONAL = 1;
    public static final int STEP_VERTICAL = 2;

    public static final int DEFAULT_LIFETIME_TICKS = 8;
    public static final int FINISHER_LIFETIME_TICKS = 10;

    private static final EntityDataAccessor<Integer> STEP_INDEX =
            SynchedEntityData.defineId(ThunderCleaveArcEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ARC_YAW =
            SynchedEntityData.defineId(ThunderCleaveArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ARC_PITCH =
            SynchedEntityData.defineId(ThunderCleaveArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SWEEP_ANGLE =
            SynchedEntityData.defineId(ThunderCleaveArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> REACH =
            SynchedEntityData.defineId(ThunderCleaveArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> IS_COUNTER =
            SynchedEntityData.defineId(ThunderCleaveArcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LIFETIME_TICKS =
            SynchedEntityData.defineId(ThunderCleaveArcEntity.class, EntityDataSerializers.INT);

    public ThunderCleaveArcEntity(EntityType<? extends ThunderCleaveArcEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void configure(
            int stepIndex,
            float yaw,
            float pitch,
            float sweepAngleDegrees,
            float reach,
            boolean isCounter,
            int lifetimeTicks
    ) {
        this.setStepIndex(stepIndex);
        this.setArcYaw(yaw);
        this.setArcPitch(pitch);
        this.setSweepAngle(sweepAngleDegrees);
        this.setReach(reach);
        this.setCounter(isCounter);
        this.setLifetimeTicks(lifetimeTicks);
        this.setYRot(yaw);
        this.setXRot(pitch);
        this.yRotO = yaw;
        this.xRotO = pitch;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STEP_INDEX, STEP_HORIZONTAL);
        builder.define(ARC_YAW, 0.0F);
        builder.define(ARC_PITCH, 0.0F);
        builder.define(SWEEP_ANGLE, 100.0F);
        builder.define(REACH, 3.4F);
        builder.define(IS_COUNTER, false);
        builder.define(LIFETIME_TICKS, DEFAULT_LIFETIME_TICKS);
    }

    public int getStepIndex() {
        return Mth.clamp(this.entityData.get(STEP_INDEX), STEP_HORIZONTAL, STEP_VERTICAL);
    }

    public void setStepIndex(int stepIndex) {
        this.entityData.set(STEP_INDEX, Mth.clamp(stepIndex, STEP_HORIZONTAL, STEP_VERTICAL));
    }

    public float getArcYaw() {
        return this.entityData.get(ARC_YAW);
    }

    public void setArcYaw(float yaw) {
        this.entityData.set(ARC_YAW, yaw);
    }

    public float getArcPitch() {
        return this.entityData.get(ARC_PITCH);
    }

    public void setArcPitch(float pitch) {
        this.entityData.set(ARC_PITCH, pitch);
    }

    public float getSweepAngle() {
        return this.entityData.get(SWEEP_ANGLE);
    }

    public void setSweepAngle(float sweepAngle) {
        this.entityData.set(SWEEP_ANGLE, Mth.clamp(sweepAngle, 20.0F, 180.0F));
    }

    public float getReach() {
        return this.entityData.get(REACH);
    }

    public void setReach(float reach) {
        this.entityData.set(REACH, Mth.clamp(reach, 1.0F, 6.0F));
    }

    public boolean isCounter() {
        return this.entityData.get(IS_COUNTER);
    }

    public void setCounter(boolean counter) {
        this.entityData.set(IS_COUNTER, counter);
    }

    public int getLifetimeTicks() {
        return Math.max(1, this.entityData.get(LIFETIME_TICKS));
    }

    public void setLifetimeTicks(int lifetimeTicks) {
        this.entityData.set(LIFETIME_TICKS, Math.max(1, lifetimeTicks));
    }

    @Override
    public void tick() {
        this.noPhysics = true;
        super.tick();
        if (!this.level().isClientSide() && this.tickCount >= this.getLifetimeTicks()) {
            this.discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < (64.0 * 64.0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("StepIndex")) {
            this.setStepIndex(tag.getInt("StepIndex"));
        }
        if (tag.contains("ArcYaw")) {
            this.setArcYaw(tag.getFloat("ArcYaw"));
        }
        if (tag.contains("ArcPitch")) {
            this.setArcPitch(tag.getFloat("ArcPitch"));
        }
        if (tag.contains("SweepAngle")) {
            this.setSweepAngle(tag.getFloat("SweepAngle"));
        }
        if (tag.contains("Reach")) {
            this.setReach(tag.getFloat("Reach"));
        }
        if (tag.contains("IsCounter")) {
            this.setCounter(tag.getBoolean("IsCounter"));
        }
        if (tag.contains("LifetimeTicks")) {
            this.setLifetimeTicks(tag.getInt("LifetimeTicks"));
        }
        if (tag.contains("AgeTicks")) {
            this.tickCount = Math.max(0, tag.getInt("AgeTicks"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("StepIndex", this.getStepIndex());
        tag.putFloat("ArcYaw", this.getArcYaw());
        tag.putFloat("ArcPitch", this.getArcPitch());
        tag.putFloat("SweepAngle", this.getSweepAngle());
        tag.putFloat("Reach", this.getReach());
        tag.putBoolean("IsCounter", this.isCounter());
        tag.putInt("LifetimeTicks", this.getLifetimeTicks());
        tag.putInt("AgeTicks", this.tickCount);
    }
}
