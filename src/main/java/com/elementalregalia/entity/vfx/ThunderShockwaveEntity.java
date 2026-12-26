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

/**
 * Short-lived, non-collidable 3D emissive electric pillar + expanding ground shockwave ring entity.
 * Used in full mode for Lightning Judgement impact and in mini mode for Berserker Step 3 (Hachazo del Jarl).
 */
public class ThunderShockwaveEntity extends Entity {
    public static final int DEFAULT_LIFETIME_TICKS = 16;
    public static final int MINI_LIFETIME_TICKS = 10;

    private static final DustParticleOptions GOLD_SHOCK_DUST = new DustParticleOptions(0xFFD166, 1.05F);

    private static final EntityDataAccessor<Float> MAX_RADIUS =
            SynchedEntityData.defineId(ThunderShockwaveEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> CHARGES =
            SynchedEntityData.defineId(ThunderShockwaveEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> IS_MINI =
            SynchedEntityData.defineId(ThunderShockwaveEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LIFETIME_TICKS =
            SynchedEntityData.defineId(ThunderShockwaveEntity.class, EntityDataSerializers.INT);

    public ThunderShockwaveEntity(EntityType<? extends ThunderShockwaveEntity> entityType, Level level) {
        super(entityType, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public void configure(float maxRadius, int charges, boolean isMini, int lifetimeTicks) {
        this.entityData.set(MAX_RADIUS, Mth.clamp(maxRadius, 0.8F, 10.0F));
        this.entityData.set(CHARGES, Mth.clamp(charges, 0, 5));
        this.entityData.set(IS_MINI, isMini);
        this.entityData.set(LIFETIME_TICKS, Math.max(1, lifetimeTicks));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(MAX_RADIUS, 4.0F);
        builder.define(CHARGES, 0);
        builder.define(IS_MINI, false);
        builder.define(LIFETIME_TICKS, DEFAULT_LIFETIME_TICKS);
    }

    public float getMaxRadius() {
        return this.entityData.get(MAX_RADIUS);
    }

    public int getCharges() {
        return this.entityData.get(CHARGES);
    }

    public boolean isMini() {
        return this.entityData.get(IS_MINI);
    }

    public int getLifetimeTicks() {
        return Math.max(1, this.entityData.get(LIFETIME_TICKS));
    }

    @Override
    public void tick() {
        this.noPhysics = true;
        super.tick();

        if (this.level().isClientSide()) {
            this.spawnShockwaveSparks();
        } else if (this.tickCount >= this.getLifetimeTicks()) {
            this.discard();
        }
    }

    private void spawnShockwaveSparks() {
        float density = Math.max(0.0F, ModConfig.get().particleDensity);
        if (density <= 0.0F || this.tickCount > this.getLifetimeTicks() - 3) {
            return;
        }
        if (density < 1.0F && this.random.nextFloat() > density) {
            return;
        }

        float progress = Mth.clamp((float) this.tickCount / this.getLifetimeTicks(), 0.0F, 1.0F);
        float inv = 1.0F - progress;
        float ease = 1.0F - inv * inv * inv;
        double currentRadius = Mth.lerp(ease, 0.45F, this.getMaxRadius());
        int count = this.isMini() ? 2 : (3 + this.getCharges());
        count = Math.max(1, Math.min(8, Math.round(count * Math.min(density, 1.5F))));

        for (int i = 0; i < count; i++) {
            double angle = this.random.nextDouble() * (Math.PI * 2.0);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double px = this.getX() + cos * currentRadius;
            double pz = this.getZ() + sin * currentRadius;
            double py = this.getY() + 0.08 + this.random.nextDouble() * (this.isMini() ? 0.25 : 0.45);

            // Expanding perimeter sparks rising gently off the ground ring
            this.level().addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    px, py, pz,
                    cos * 0.10, 0.14 + this.random.nextDouble() * 0.12, sin * 0.10
            );
            if (i == 0) {
                this.level().addParticle(GOLD_SHOCK_DUST, px, py, pz, cos * 0.05, 0.07, sin * 0.05);
            }
        }

        // Ascending electric sparks swirling upward around the impact epicenter
        int risingCount = this.isMini() ? 2 : (3 + Math.min(3, this.getCharges()));
        risingCount = Math.max(1, Math.min(6, Math.round(risingCount * Math.min(density, 1.5F))));
        for (int i = 0; i < risingCount; i++) {
            double angle = this.random.nextDouble() * (Math.PI * 2.0);
            double r = 0.25 + this.random.nextDouble() * (this.isMini() ? 0.9 : 1.6);
            double sx = this.getX() + Math.cos(angle) * r;
            double sz = this.getZ() + Math.sin(angle) * r;
            double sy = this.getY() + 0.10 + this.random.nextDouble() * 0.35;
            this.level().addParticle(
                    ParticleTypes.ELECTRIC_SPARK,
                    sx, sy, sz,
                    Math.cos(angle) * 0.03,
                    0.20 + this.random.nextDouble() * 0.16,
                    Math.sin(angle) * 0.03
            );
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
        return distance < (80.0 * 80.0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("MaxRadius")) {
            this.entityData.set(MAX_RADIUS, tag.getFloat("MaxRadius"));
        }
        if (tag.contains("Charges")) {
            this.entityData.set(CHARGES, tag.getInt("Charges"));
        }
        if (tag.contains("IsMini")) {
            this.entityData.set(IS_MINI, tag.getBoolean("IsMini"));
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
        tag.putFloat("MaxRadius", this.getMaxRadius());
        tag.putInt("Charges", this.getCharges());
        tag.putBoolean("IsMini", this.isMini());
        tag.putInt("LifetimeTicks", this.getLifetimeTicks());
        tag.putInt("AgeTicks", this.tickCount);
    }
}
