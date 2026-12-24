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
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Short-lived, non-collidable 3D GeckoLib crescent wind-blade VFX entity
 * oriented to each Iaijutsu combo strike (Nukitsuke, Kesagiri, Gyaku-Kesagiri, Kirioroshi).
 */
public class WindSlashArcEntity extends Entity implements GeoEntity {
    public static final int SLASH_HORIZONTAL = 0;
    public static final int SLASH_DIAGONAL_DOWN = 1;
    public static final int SLASH_DIAGONAL_UP = 2;
    public static final int SLASH_VERTICAL = 3;

    public static final int DEFAULT_LIFETIME_TICKS = 8;
    public static final int FINISHER_LIFETIME_TICKS = 10;

    private static final RawAnimation SLASH_ANIM = RawAnimation.begin().thenPlayAndHold("slash");

    private static final EntityDataAccessor<Integer> SLASH_TYPE =
            SynchedEntityData.defineId(WindSlashArcEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SLASH_YAW =
            SynchedEntityData.defineId(WindSlashArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> SLASH_PITCH =
            SynchedEntityData.defineId(WindSlashArcEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> IS_BATTO =
            SynchedEntityData.defineId(WindSlashArcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LIFETIME_TICKS =
            SynchedEntityData.defineId(WindSlashArcEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public WindSlashArcEntity(EntityType<? extends WindSlashArcEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void configure(int slashType, float yaw, float pitch, boolean isBatto, int lifetimeTicks) {
        this.setSlashType(slashType);
        this.setSlashYaw(yaw);
        this.setSlashPitch(pitch);
        this.setBatto(isBatto);
        this.setLifetimeTicks(lifetimeTicks);
        this.setYRot(yaw);
        this.setXRot(pitch);
        this.yRotO = yaw;
        this.xRotO = pitch;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SLASH_TYPE, SLASH_HORIZONTAL);
        builder.define(SLASH_YAW, 0.0F);
        builder.define(SLASH_PITCH, 0.0F);
        builder.define(IS_BATTO, false);
        builder.define(LIFETIME_TICKS, DEFAULT_LIFETIME_TICKS);
    }

    public int getSlashType() {
        return Mth.clamp(this.entityData.get(SLASH_TYPE), SLASH_HORIZONTAL, SLASH_VERTICAL);
    }

    public void setSlashType(int slashType) {
        this.entityData.set(SLASH_TYPE, Mth.clamp(slashType, SLASH_HORIZONTAL, SLASH_VERTICAL));
    }

    public float getSlashYaw() {
        return this.entityData.get(SLASH_YAW);
    }

    public void setSlashYaw(float yaw) {
        this.entityData.set(SLASH_YAW, yaw);
    }

    public float getSlashPitch() {
        return this.entityData.get(SLASH_PITCH);
    }

    public void setSlashPitch(float pitch) {
        this.entityData.set(SLASH_PITCH, pitch);
    }

    public boolean isBatto() {
        return this.entityData.get(IS_BATTO);
    }

    public void setBatto(boolean batto) {
        this.entityData.set(IS_BATTO, batto);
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
        if (tag.contains("SlashType")) {
            this.setSlashType(tag.getInt("SlashType"));
        }
        if (tag.contains("SlashYaw")) {
            this.setSlashYaw(tag.getFloat("SlashYaw"));
        }
        if (tag.contains("SlashPitch")) {
            this.setSlashPitch(tag.getFloat("SlashPitch"));
        }
        if (tag.contains("IsBatto")) {
            this.setBatto(tag.getBoolean("IsBatto"));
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
        tag.putInt("SlashType", this.getSlashType());
        tag.putFloat("SlashYaw", this.getSlashYaw());
        tag.putFloat("SlashPitch", this.getSlashPitch());
        tag.putBoolean("IsBatto", this.isBatto());
        tag.putInt("LifetimeTicks", this.getLifetimeTicks());
        tag.putInt("AgeTicks", this.tickCount);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "slash_controller", 0, state -> {
            state.setControllerSpeed((float) DEFAULT_LIFETIME_TICKS / this.getLifetimeTicks());
            return state.setAndContinue(SLASH_ANIM);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
