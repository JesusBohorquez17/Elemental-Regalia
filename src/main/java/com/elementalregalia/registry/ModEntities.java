package com.elementalregalia.registry;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.entity.vfx.ChainLightningArcEntity;
import com.elementalregalia.entity.vfx.CycloneVortexEntity;
import com.elementalregalia.entity.vfx.ThunderCleaveArcEntity;
import com.elementalregalia.entity.vfx.ThunderShockwaveEntity;
import com.elementalregalia.entity.vfx.WindSlashArcEntity;
import com.elementalregalia.set.ember.EmberArrowEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Registry for non-collidable, short-lived 3D VFX entities.
 */
public final class ModEntities {
    public static final EntityType<WindSlashArcEntity> WIND_SLASH_ARC = register(
            "wind_slash_arc",
            EntityType.Builder.<WindSlashArcEntity>of(WindSlashArcEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(4)
                    .updateInterval(1)
    );

    public static final EntityType<CycloneVortexEntity> CYCLONE_VORTEX = register(
            "cyclone_vortex",
            EntityType.Builder.<CycloneVortexEntity>of(CycloneVortexEntity::new, MobCategory.MISC)
                    .sized(1.2F, 2.2F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(4)
                    .updateInterval(1)
    );

    public static final EntityType<ThunderCleaveArcEntity> THUNDER_CLEAVE_ARC = register(
            "thunder_cleave_arc",
            EntityType.Builder.<ThunderCleaveArcEntity>of(ThunderCleaveArcEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(5)
                    .updateInterval(1)
    );

    public static final EntityType<ChainLightningArcEntity> CHAIN_LIGHTNING_ARC = register(
            "chain_lightning_arc",
            EntityType.Builder.<ChainLightningArcEntity>of(ChainLightningArcEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(6)
                    .updateInterval(1)
    );

    public static final EntityType<ThunderShockwaveEntity> THUNDER_SHOCKWAVE = register(
            "thunder_shockwave",
            EntityType.Builder.<ThunderShockwaveEntity>of(ThunderShockwaveEntity::new, MobCategory.MISC)
                    .sized(1.5F, 2.5F)
                    .noSummon()
                    .fireImmune()
                    .clientTrackingRange(6)
                    .updateInterval(1)
    );

    public static final EntityType<EmberArrowEntity> EMBER_ARROW = register(
            "ember_arrow",
            EntityType.Builder.<EmberArrowEntity>of(EmberArrowEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F)
                    .clientTrackingRange(6)
                    .updateInterval(1)
    );

    private ModEntities() {
    }

    private static <T extends Entity> EntityType<T> register(String id, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, ElementalRegalia.id(id));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    public static void init() {
        ElementalRegalia.LOGGER.debug("Registered Elemental Regalia 3D VFX entities.");
    }
}
