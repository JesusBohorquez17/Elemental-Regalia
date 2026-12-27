package com.elementalregalia.config;

import com.elementalregalia.ElementalRegalia;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.FloatSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import dev.isxander.yacl3.config.v2.api.ConfigClassHandler;
import dev.isxander.yacl3.config.v2.api.SerialEntry;
import dev.isxander.yacl3.config.v2.api.serializer.GsonConfigSerializerBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * YetAnotherConfigLib (YACL) backed configuration for Elemental Regalia.
 */
public class ModConfig {
    public static final ConfigClassHandler<ModConfig> HANDLER = ConfigClassHandler.createBuilder(ModConfig.class)
            .id(ElementalRegalia.id("config"))
            .serializer(config -> GsonConfigSerializerBuilder.create(config)
                    .setPath(FabricLoader.getInstance().getConfigDir().resolve("elemental_regalia.json"))
                    .setJson5(false)
                    .build())
            .build();

    // --- Iaijutsu / Combat Style ---
    @SerialEntry
    public int comboWindowTicks = 24;

    @SerialEntry
    public int autoSheathDelayTicks = 60;

    @SerialEntry
    public float battoDamageBonus = 0.20f;

    @SerialEntry
    public float battoBonusReach = 0.50f;

    // --- Wind Ronin Set & Typhoon Whisper ---
    @SerialEntry
    public int cycloneSlashCooldownTicks = 120;

    @SerialEntry
    public float cycloneDashDistance = 7.0f;

    @SerialEntry
    public float cycloneDashDamage = 4.0f;

    @SerialEntry
    public float cycloneBurstDamagePerCharge = 2.5f;

    @SerialEntry
    public float aerialExecutionBonus = 0.35f;

    @SerialEntry
    public float ukenagashiChancePerCharge = 0.05f;

    // --- Storm Jarl Set & Thunderfang Greataxe ---
    @SerialEntry
    public int lightningJudgementCooldownTicks = 160;

    @SerialEntry
    public float lightningJudgementBaseDamage = 4.0f;

    @SerialEntry
    public float lightningJudgementBoltDamage = 6.0f;

    @SerialEntry
    public float electrifiedExecuteBonus = 0.30f;

    // --- Ember Ranger Set & Emberfang Recurve Bow ---
    @SerialEntry
    public int preyMarkCooldownTicks = 200;

    @SerialEntry
    public int preyMarkDurationTicks = 160;

    @SerialEntry
    public float preyMarkDetonationDamage = 4.5f;

    // --- Visuals / VFX ---
    @SerialEntry
    public boolean showRoninHud = true;

    @SerialEntry
    public float particleDensity = 1.0f;

    public static void load() {
        HANDLER.load();
    }

    public static ModConfig get() {
        return HANDLER.instance();
    }

    public static Screen createScreen(Screen parent) {
        ModConfig defaults = HANDLER.defaults();
        ModConfig config = HANDLER.instance();

        return YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("config.elemental_regalia.title"))
                .category(ConfigCategory.createBuilder()
                        .name(Component.translatable("config.elemental_regalia.category.combat"))
                        .group(OptionGroup.createBuilder()
                                .name(Component.translatable("config.elemental_regalia.group.iaijutsu"))
                                .option(Option.<Integer>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.combo_window_ticks"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.combo_window_ticks.desc")))
                                        .binding(defaults.comboWindowTicks, () -> config.comboWindowTicks, v -> config.comboWindowTicks = v)
                                        .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(10, 60).step(2))
                                        .build())
                                .option(Option.<Integer>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.auto_sheath_delay_ticks"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.auto_sheath_delay_ticks.desc")))
                                        .binding(defaults.autoSheathDelayTicks, () -> config.autoSheathDelayTicks, v -> config.autoSheathDelayTicks = v)
                                        .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(20, 200).step(10))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.batto_damage_bonus"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.batto_damage_bonus.desc")))
                                        .binding(defaults.battoDamageBonus, () -> config.battoDamageBonus, v -> config.battoDamageBonus = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(0.0f, 1.0f).step(0.05f))
                                        .build())
                                .build())
                        .group(OptionGroup.createBuilder()
                                .name(Component.translatable("config.elemental_regalia.group.wind_ronin"))
                                .option(Option.<Integer>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.cyclone_cooldown_ticks"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.cyclone_cooldown_ticks.desc")))
                                        .binding(defaults.cycloneSlashCooldownTicks, () -> config.cycloneSlashCooldownTicks, v -> config.cycloneSlashCooldownTicks = v)
                                        .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(40, 400).step(10))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.cyclone_dash_distance"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.cyclone_dash_distance.desc")))
                                        .binding(defaults.cycloneDashDistance, () -> config.cycloneDashDistance, v -> config.cycloneDashDistance = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(3.0f, 14.0f).step(0.5f))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.cyclone_dash_damage"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.cyclone_dash_damage.desc")))
                                        .binding(defaults.cycloneDashDamage, () -> config.cycloneDashDamage, v -> config.cycloneDashDamage = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(1.0f, 15.0f).step(0.5f))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.cyclone_burst_damage"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.cyclone_burst_damage.desc")))
                                        .binding(defaults.cycloneBurstDamagePerCharge, () -> config.cycloneBurstDamagePerCharge, v -> config.cycloneBurstDamagePerCharge = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(0.5f, 10.0f).step(0.5f))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.aerial_execution_bonus"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.aerial_execution_bonus.desc")))
                                        .binding(defaults.aerialExecutionBonus, () -> config.aerialExecutionBonus, v -> config.aerialExecutionBonus = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(0.0f, 1.0f).step(0.05f))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.ukenagashi_chance"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.ukenagashi_chance.desc")))
                                        .binding(defaults.ukenagashiChancePerCharge, () -> config.ukenagashiChancePerCharge, v -> config.ukenagashiChancePerCharge = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(0.0f, 0.15f).step(0.01f))
                                        .build())
                                .build())
                        .group(OptionGroup.createBuilder()
                                .name(Component.translatable("config.elemental_regalia.group.storm_jarl"))
                                .option(Option.<Integer>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.judgement_cooldown_ticks"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.judgement_cooldown_ticks.desc")))
                                        .binding(defaults.lightningJudgementCooldownTicks, () -> config.lightningJudgementCooldownTicks, v -> config.lightningJudgementCooldownTicks = v)
                                        .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(60, 400).step(10))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.judgement_bolt_damage"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.judgement_bolt_damage.desc")))
                                        .binding(defaults.lightningJudgementBoltDamage, () -> config.lightningJudgementBoltDamage, v -> config.lightningJudgementBoltDamage = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(2.0f, 16.0f).step(0.5f))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.electrified_execute_bonus"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.electrified_execute_bonus.desc")))
                                        .binding(defaults.electrifiedExecuteBonus, () -> config.electrifiedExecuteBonus, v -> config.electrifiedExecuteBonus = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(0.0f, 1.0f).step(0.05f))
                                        .build())
                                .build())
                        .group(OptionGroup.createBuilder()
                                .name(Component.translatable("config.elemental_regalia.group.ember_ranger"))
                                .option(Option.<Integer>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.prey_mark_cooldown_ticks"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.prey_mark_cooldown_ticks.desc")))
                                        .binding(defaults.preyMarkCooldownTicks, () -> config.preyMarkCooldownTicks, v -> config.preyMarkCooldownTicks = v)
                                        .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(60, 400).step(10))
                                        .build())
                                .option(Option.<Integer>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.prey_mark_duration_ticks"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.prey_mark_duration_ticks.desc")))
                                        .binding(defaults.preyMarkDurationTicks, () -> config.preyMarkDurationTicks, v -> config.preyMarkDurationTicks = v)
                                        .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(80, 320).step(20))
                                        .build())
                                .option(Option.<Float>createBuilder()
                                        .name(Component.translatable("config.elemental_regalia.prey_mark_detonation_damage"))
                                        .description(OptionDescription.of(Component.translatable("config.elemental_regalia.prey_mark_detonation_damage.desc")))
                                        .binding(defaults.preyMarkDetonationDamage, () -> config.preyMarkDetonationDamage, v -> config.preyMarkDetonationDamage = v)
                                        .controller(opt -> FloatSliderControllerBuilder.create(opt).range(1.5f, 12.0f).step(0.5f))
                                        .build())
                                .build())
                        .build())
                .category(ConfigCategory.createBuilder()
                        .name(Component.translatable("config.elemental_regalia.category.visuals"))
                        .option(Option.<Boolean>createBuilder()
                                .name(Component.translatable("config.elemental_regalia.show_ronin_hud"))
                                .description(OptionDescription.of(Component.translatable("config.elemental_regalia.show_ronin_hud.desc")))
                                .binding(defaults.showRoninHud, () -> config.showRoninHud, v -> config.showRoninHud = v)
                                .controller(TickBoxControllerBuilder::create)
                                .build())
                        .option(Option.<Float>createBuilder()
                                .name(Component.translatable("config.elemental_regalia.particle_density"))
                                .description(OptionDescription.of(Component.translatable("config.elemental_regalia.particle_density.desc")))
                                .binding(defaults.particleDensity, () -> config.particleDensity, v -> config.particleDensity = v)
                                .controller(opt -> FloatSliderControllerBuilder.create(opt).range(0.0f, 2.0f).step(0.1f))
                                .build())
                        .build())
                .save(HANDLER::save)
                .build()
                .generateScreen(parent);
    }
}
