package com.elementalregalia.set.thunder;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.core.combat.AttackStep;
import com.elementalregalia.core.combat.CombatStyle;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Viking two-handed greataxe combat style ("Berserker del Norte") for {@code thunderfang_axe}:
 * - 30-tick (1.5s) combo window, no sheathing cycle, heavy two-handed guard.
 * - 3-step chain: Barrido del Fiordo -> Gancho de Colmillo -> Hachazo del Jarl.
 * - Signature mechanic: Contraataque Trueno (+25% damage & extra knockback after taking melee damage).
 */
public final class BerserkerCombatStyle implements CombatStyle {
    public static final ResourceLocation ID = ElementalRegalia.id("berserker");
    public static final BerserkerCombatStyle INSTANCE = new BerserkerCombatStyle();

    public static final int COMBO_RESET_TICKS = 30;
    public static final int COUNTER_WINDOW_TICKS = 40;
    public static final float COUNTER_DAMAGE_MULTIPLIER = 1.25f;
    public static final float COUNTER_EXTRA_KNOCKBACK = 0.55f;
    public static final float STEP0_LATERAL_PUSH = 0.42f;
    public static final double FINISHER_IMPACT_FORWARD_OFFSET = 2.0;
    public static final double FINISHER_IMPACT_RADIUS = 1.6;
    public static final float ELECTRIFIED_LIFESTEAL_HEAL = 2.0f;
    public static final int FINISHER_SLOWNESS_TICKS = 12;
    public static final int FINISHER_SLOWNESS_AMPLIFIER = 1; // Slowness II

    private static final List<AttackStep> STEPS = List.of(
            new AttackStep(
                    "barrido_del_fiordo",
                    AttackStep.HitShape.HORIZONTAL_SWEEP,
                    100.0f,
                    3.4f,
                    1.0f,
                    1.20f,
                    0.0f,
                    0.0f
            ),
            new AttackStep(
                    "gancho_de_colmillo",
                    AttackStep.HitShape.DIAGONAL_SLASH,
                    90.0f,
                    3.3f,
                    1.12f,
                    1.05f,
                    0.0f,
                    38.0f
            ),
            new AttackStep(
                    "hachazo_del_jarl",
                    AttackStep.HitShape.OVERHEAD_CLEAVE,
                    55.0f,
                    3.2f,
                    1.40f,
                    1.15f,
                    0.0f,
                    90.0f
            )
    );

    private BerserkerCombatStyle() {
    }

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public List<AttackStep> steps() {
        return STEPS;
    }

    @Override
    public int comboResetTicks() {
        return COMBO_RESET_TICKS;
    }

    @Override
    public boolean supportsSheathing() {
        return false;
    }

    @Override
    public boolean twoHandedGuard() {
        return true;
    }
}
