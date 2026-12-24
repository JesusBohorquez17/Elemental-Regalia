package com.elementalregalia.core.combat;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.config.ModConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Samurai Iaijutsu / Battojutsu single-katana combat style:
 * - Two-handed middle guard (Chudan-no-kamae) while drawn.
 * - Automatic sheathing (Noto) after 60 ticks (3.0s) out of combat or when switching to the katana.
 * - Lightning Draw (Batto) bonus on the first strike from sheathed state:
 *   +20% damage (1.2x on Nukitsuke), +0.5 extra reach, and +1 extra Gust Charge on hit (total +2).
 * - 4-step combo chain (24-tick window):
 *   0: Nukitsuke      (Horizontal, 135 deg, 1.00x / 1.20x Batto)
 *   1: Kesagiri       (Diagonal Downward, 120 deg, 1.05x)
 *   2: Gyaku-Kesagiri (Diagonal Upward, 120 deg, 1.10x)
 *   3: Kirioroshi     (Vertical Overhead Cleave, +0.5 reach, 1.35x, vy = 0.35 launch for Aerial Execution)
 */
public final class IaijutsuCombatStyle implements CombatStyle {
    public static final ResourceLocation ID = ElementalRegalia.id("iaijutsu");
    public static final IaijutsuCombatStyle INSTANCE = new IaijutsuCombatStyle();

    private static final List<AttackStep> STEPS = List.of(
            // Step 0 — Nukitsuke (Horizontal opening / Batto draw)
            new AttackStep(
                    "nukitsuke",
                    AttackStep.HitShape.HORIZONTAL_SWEEP,
                    135.0f,
                    0.0f,
                    1.00f,
                    1.00f,
                    0.0f,
                    0.0f
            ),
            // Step 1 — Kesagiri (Downward diagonal cut from right shoulder to left hip)
            new AttackStep(
                    "kesagiri",
                    AttackStep.HitShape.DIAGONAL_SLASH_DOWN,
                    120.0f,
                    0.0f,
                    1.05f,
                    1.00f,
                    0.0f,
                    -45.0f
            ),
            // Step 2 — Gyaku-Kesagiri (Upward rising diagonal cut)
            new AttackStep(
                    "gyaku_kesagiri",
                    AttackStep.HitShape.DIAGONAL_SLASH_UP,
                    120.0f,
                    0.0f,
                    1.10f,
                    1.05f,
                    0.0f,
                    45.0f
            ),
            // Step 3 — Kirioroshi (Overhead vertical wind finisher launching targets to vy = 0.35)
            new AttackStep(
                    "kirioroshi",
                    AttackStep.HitShape.OVERHEAD_CLEAVE,
                    60.0f,
                    0.5f,
                    1.35f,
                    1.15f,
                    0.35f,
                    90.0f
            )
    );

    private IaijutsuCombatStyle() {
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
        return Math.max(4, ModConfig.get().comboWindowTicks);
    }

    @Override
    public boolean supportsSheathing() {
        return true;
    }

    @Override
    public int autoSheathDelayTicks() {
        return Math.max(10, ModConfig.get().autoSheathDelayTicks);
    }

    @Override
    public boolean twoHandedGuard() {
        return true;
    }

    @Override
    public float sheathedDrawDamageMultiplier() {
        return 1.0f + Math.max(0.0f, ModConfig.get().battoDamageBonus);
    }

    @Override
    public float sheathedDrawBonusReach() {
        return Math.max(0.0f, ModConfig.get().battoBonusReach);
    }

    public boolean shouldAutoSheath(long ticksSinceLastAction, boolean alreadySheathed) {
        return !alreadySheathed && ticksSinceLastAction >= autoSheathDelayTicks();
    }

    public float computeStepDamageMultiplier(int stepIndex, boolean fromSheathedDraw) {
        AttackStep step = getStep(stepIndex);
        if (fromSheathedDraw) {
            return step.damageMultiplier() * sheathedDrawDamageMultiplier();
        }
        return step.damageMultiplier();
    }

    public float computeStepBonusReach(int stepIndex, boolean fromSheathedDraw) {
        AttackStep step = getStep(stepIndex);
        return step.bonusReach() + (fromSheathedDraw ? sheathedDrawBonusReach() : 0.0f);
    }
}
