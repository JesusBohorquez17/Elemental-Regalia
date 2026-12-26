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
import net.minecraft.world.phys.Vec3;

/**
 * Short-lived, non-collidable 3D polygonal jagged lightning arc entity connecting two world points
 * (spawned at origin, storing relative float delta to target endpoint for high-precision rendering).
 */
public class ChainLightningArcEntity extends Entity {
    public static final int DEFAULT_LIFETIME_TICKS = 8;
    public static final float DEFAULT_THICKNESS = 0.095F;

    private static final EntityDataAccessor<Float> END_DX =
            SynchedEntityData.defineId(ChainLightningArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> END_DY =
            SynchedEntityData.defineId(ChainLightningArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> END_DZ =
            SynchedEntityData.defineId(ChainLightningArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SEED =
            SynchedEntityData.defineId(ChainLightningArcEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> THICKNESS =
            SynchedEntityData.defineId(ChainLightningArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIFETIME_TICKS =
            SynchedEntityData.defineId(ChainLightningArcEntity.class, EntityDataSerializers.INT);

    public ChainLightningArcEntity(EntityType<? extends ChainLightningArcEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void configure(Vec3 startPos, Vec3 endPos, int seed, float thickness, int lifetimeTicks) {
        this.moveTo(startPos.x, startPos.y, startPos.z, 0.0F, 0.0F);
        this.entityData.set(END_DX, (float) (endPos.x - startPos.x));
        this.entityData.set(END_DY, (float) (endPos.y - startPos.y));
        this.entityData.set(END_DZ, (float) (endPos.z - startPos.z));
        this.entityData.set(SEED, seed);
        this.entityData.set(THICKNESS, Mth.clamp(thickness, 0.03F, 0.40F));
        this.entityData.set(LIFETIME_TICKS, Math.max(1, lifetimeTicks));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(END_DX, 0.0F);
        builder.define(END_DY, 1.0F);
        builder.define(END_DZ, 0.0F);
        builder.define(SEED, 0);
        builder.define(THICKNESS, DEFAULT_THICKNESS);
        builder.define(LIFETIME_TICKS, DEFAULT_LIFETIME_TICKS);
    }

    public float getEndDx() {
        return this.entityData.get(END_DX);
    }

    public float getEndDy() {
        return this.entityData.get(END_DY);
    }

    public float getEndDz() {
        return this.entityData.get(END_DZ);
    }

    public int getSeed() {
        return this.entityData.get(SEED);
    }

    public float getThickness() {
        return this.entityData.get(THICKNESS);
    }

    public int getLifetimeTicks() {
        return Math.max(1, this.entityData.get(LIFETIME_TICKS));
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
        if (tag.contains("EndDx")) {
            this.entityData.set(END_DX, tag.getFloat("EndDx"));
        }
        if (tag.contains("EndDy")) {
            this.entityData.set(END_DY, tag.getFloat("EndDy"));
        }
        if (tag.contains("EndDz")) {
            this.entityData.set(END_DZ, tag.getFloat("EndDz"));
        }
        if (tag.contains("Seed")) {
            this.entityData.set(SEED, tag.getInt("Seed"));
        }
        if (tag.contains("Thickness")) {
            this.entityData.set(THICKNESS, tag.getFloat("Thickness"));
        }
        if (tag.contains("LifetimeTicks")) {
            this.entityData.set(LIFETIME_TICKS, Math.max(1, tag.getInt("LifetimeTicks")));
        }
        if (tag.contains("AgeTicks")) {
            this.tickCount = Math.max(0, tag.getInt("AgeTicks"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("EndDx", this.getEndDx());
        tag.putFloat("EndDy", this.getEndDy());
        tag.putFloat("EndDz", this.getEndDz());
        tag.putInt("Seed", this.getSeed());
        tag.putFloat("Thickness", this.getThickness());
        tag.putInt("LifetimeTicks", this.getLifetimeTicks());
        tag.putInt("AgeTicks", this.tickCount);
    }
}
