package com.elementalregalia.core.combat;

/**
 * Immutable definition of a single strike inside a {@link CombatStyle} combo chain.
 */
public record AttackStep(
        String name,
        HitShape hitShape,
        float sweepAngleDegrees,
        float bonusReach,
        float damageMultiplier,
        float knockbackMultiplier,
        float verticalLaunch,
        float vfxRollDegrees
) {
    public enum HitShape {
        HORIZONTAL_SWEEP,
        DIAGONAL_SLASH,
        DIAGONAL_SLASH_DOWN,
        DIAGONAL_SLASH_UP,
        OVERHEAD_CLEAVE,
        THRUST
    }
}
