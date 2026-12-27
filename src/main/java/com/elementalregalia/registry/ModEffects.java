package com.elementalregalia.registry;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import com.elementalregalia.set.ember.PreyMarkHandler;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Custom status effects for Elemental Regalia.
 */
public final class ModEffects {
    public static final Holder<MobEffect> ELECTRIFIED = Registry.registerForHolder(
            BuiltInRegistries.MOB_EFFECT,
            ElementalRegalia.id("electrified"),
            new ElectrifiedMobEffect()
    );

    public static final Holder<MobEffect> PREY_MARK = Registry.registerForHolder(
            BuiltInRegistries.MOB_EFFECT,
            ElementalRegalia.id("prey_mark"),
            new PreyMarkMobEffect()
    );

    private ModEffects() {
    }

    public static void init() {
        ElementalRegalia.LOGGER.debug("Registered Elemental Regalia status effects.");
    }

    private static final class ElectrifiedMobEffect extends MobEffect {
        private static final DustParticleOptions GOLD_SPARK_DUST = new DustParticleOptions(0xFFD166, 0.85F);
        private static final DustParticleOptions BLUE_SPARK_DUST = new DustParticleOptions(0x6CE5FF, 0.72F);

        private ElectrifiedMobEffect() {
            super(MobEffectCategory.HARMFUL, 0xFFD166);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 4 == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            PreyMarkHandler.ensureMarkSynced(level, entity);
            float density = Math.max(0.0F, ModConfig.get().particleDensity);
            if (density <= 0.0F) {
                return true;
            }
            double cx = entity.getX();
            double cy = entity.getY() + entity.getBbHeight() * 0.55;
            double cz = entity.getZ();
            double spreadX = Math.max(0.25, entity.getBbWidth() * 0.45);
            double spreadY = Math.max(0.25, entity.getBbHeight() * 0.35);

            int sparkCount = Math.max(1, Math.round(2 * density));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, cy, cz, sparkCount, spreadX, spreadY, spreadX, 0.04);
            level.sendParticles(GOLD_SPARK_DUST, cx, cy, cz, 1, spreadX, spreadY, spreadX, 0.02);
            if ((entity.tickCount & 4) == 0) {
                level.sendParticles(BLUE_SPARK_DUST, cx, cy, cz, 1, spreadX, spreadY, spreadX, 0.02);
            }
            return true;
        }
    }

    private static final class PreyMarkMobEffect extends MobEffect {
        private static final DustParticleOptions EMBER_DUST = new DustParticleOptions(0xFF6B1A, 0.85F);

        private PreyMarkMobEffect() {
            super(MobEffectCategory.HARMFUL, 0xFF6B1A);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 5 == 0;
        }

        @Override
        public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
            PreyMarkHandler.ensureMarkSynced(level, entity);
            float density = Math.max(0.0F, ModConfig.get().particleDensity);
            if (density <= 0.0F) {
                return true;
            }
            double cx = entity.getX();
            double cy = entity.getY() + entity.getBbHeight() * 0.65;
            double cz = entity.getZ();
            double spreadX = Math.max(0.25, entity.getBbWidth() * 0.40);
            double spreadY = Math.max(0.20, entity.getBbHeight() * 0.30);

            int emberCount = Math.max(1, Math.round(2 * density));
            level.sendParticles(EMBER_DUST, cx, cy, cz, emberCount, spreadX, spreadY, spreadX, 0.02);
            level.sendParticles(ParticleTypes.FLAME, cx, cy, cz, 1, spreadX, spreadY, spreadX, 0.01);
            return true;
        }
    }
}
