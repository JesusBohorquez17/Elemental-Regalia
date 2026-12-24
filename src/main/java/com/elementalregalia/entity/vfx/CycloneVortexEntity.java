package com.elementalregalia.entity.vfx;

import com.elementalregalia.config.ModConfig;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
 * Short-lived, non-collidable 3D GeckoLib spiraling wind vortex VFX entity
 * spawned on Cyclone Slash delayed detonation, scaling with consumed Gust Charges (1..5).
 */
public class CycloneVortexEntity extends Entity implements GeoEntity {
    public static final int MIN_CHARGES = 1;
    public static final int MAX_CHARGES = 5;
    public static final int DEFAULT_LIFETIME_TICKS = 18;

    private static final RawAnimation VORTEX_ANIM = RawAnimation.begin().thenPlayAndHold("vortex");
    private static final DustParticleOptions VORTEX_CYAN_DUST = new DustParticleOptions(0x5EF2FF, 0.85F);

    private static final EntityDataAccessor<Integer> CHARGES =
            SynchedEntityData.defineId(CycloneVortexEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIFETIME_TICKS =
            SynchedEntityData.defineId(CycloneVortexEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public CycloneVortexEntity(EntityType<? extends CycloneVortexEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void configure(int charges, int lifetimeTicks) {
        this.setCharges(charges);
        this.setLifetimeTicks(lifetimeTicks);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CHARGES, MIN_CHARGES);
        builder.define(LIFETIME_TICKS, DEFAULT_LIFETIME_TICKS);
    }

    public int getCharges() {
        return Mth.clamp(this.entityData.get(CHARGES), MIN_CHARGES, MAX_CHARGES);
    }

    public void setCharges(int charges) {
        this.entityData.set(CHARGES, Mth.clamp(charges, MIN_CHARGES, MAX_CHARGES));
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

        if (this.level().isClientSide()) {
            this.spawnAscendingWindParticles();
        } else if (this.tickCount >= this.getLifetimeTicks()) {
            this.discard();
        }
    }

    private void spawnAscendingWindParticles() {
        float density = Math.max(0.0F, ModConfig.get().particleDensity);
        if (density <= 0.0F) {
            return;
        }
        if (density < 1.0F && this.random.nextFloat() > density) {
            return;
        }

        int charges = this.getCharges();
        float visualScale = 0.85F + (0.15F * charges);
        int count = Math.max(1, Math.min(4, Math.round((1.0F + charges * 0.45F) * Math.min(density, 1.5F))));
        double baseAngle = this.tickCount * 0.68 + (this.getId() * 0.91);

        for (int i = 0; i < count; i++) {
            double hFrac = this.random.nextDouble();
            double radius = (0.42 + hFrac * 0.68) * visualScale;
            double angle = baseAngle + (i * (Math.PI * 2.0) / count) + hFrac * 1.4;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);

            double px = this.getX() + cos * radius;
            double py = this.getY() + (0.12 + hFrac * 1.65) * visualScale;
            double pz = this.getZ() + sin * radius;

            // Tangential spin + gentle upward wind draft
            double vx = -sin * 0.065;
            double vy = 0.075 + 0.015 * charges;
            double vz = cos * 0.065;

            this.level().addParticle(VORTEX_CYAN_DUST, px, py, pz, vx, vy, vz);
            if (i == 0 && (this.tickCount % 2 == 0)) {
                this.level().addParticle(
                        charges >= 3 ? ParticleTypes.SMALL_GUST : ParticleTypes.CLOUD,
                        px, py, pz,
                        vx * 0.5, vy * 0.8, vz * 0.5
                );
            }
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
        if (tag.contains("Charges")) {
            this.setCharges(tag.getInt("Charges"));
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
        tag.putInt("Charges", this.getCharges());
        tag.putInt("LifetimeTicks", this.getLifetimeTicks());
        tag.putInt("AgeTicks", this.tickCount);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "vortex_controller", 0, state -> {
            state.setControllerSpeed((float) DEFAULT_LIFETIME_TICKS / this.getLifetimeTicks());
            return state.setAndContinue(VORTEX_ANIM);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
