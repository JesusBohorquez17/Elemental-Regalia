package com.elementalregalia.set.ember;

import net.minecraft.util.Mth;

/**
 * Transient per-player runtime state for the Ember Ranger (Montaraz de la Brasa) set.
 */
public final class EmberRangerPlayerData {
    public static final int MAX_SHOT_COMBO_INDEX = 4;
    public static final int MAX_IGNITED_TIPS_TICKS = 120;
    public static final int MAX_THERMAL_CHARGE_TICKS = 30;
    public static final int DEFAULT_ABILITY_COOLDOWN_TICKS = 200;
    public static final int EVADE_LEAP_ANIM_TICKS = 11;

    public static final int SHOT_KIND_QUICK = 0;
    public static final int SHOT_KIND_FINISHER = 1;
    public static final int SHOT_KIND_THERMAL = 2;

    private int shotComboIndex = 0;
    private long lastShotTick = -1000L;
    private int ignitedTipsTicks = 0;
    private int thermalChargeTicks = 0;
    private long lastQuickShotTick = -1000L;
    private int trackedTargetId = -1;
    private int abilityCooldownTicks = 0;
    private int abilityCooldownMaxTicks = DEFAULT_ABILITY_COOLDOWN_TICKS;
    private int shotEventSeq = 0;
    private int lastShotKind = SHOT_KIND_QUICK;
    private int evadeLeapTicks = 0;

    // Server-side transient helpers
    private long lastThermalShotTick = -1000L;
    private int mobilityBoostTicks = 0;
    private boolean chargingThermal = false;

    public int getShotComboIndex() {
        return shotComboIndex;
    }

    public void setShotComboIndex(int shotComboIndex) {
        this.shotComboIndex = Mth.clamp(shotComboIndex, 0, MAX_SHOT_COMBO_INDEX);
    }

    public long getLastShotTick() {
        return lastShotTick;
    }

    public void setLastShotTick(long lastShotTick) {
        this.lastShotTick = lastShotTick;
    }

    public int getIgnitedTipsTicks() {
        return ignitedTipsTicks;
    }

    public void setIgnitedTipsTicks(int ignitedTipsTicks) {
        this.ignitedTipsTicks = Mth.clamp(ignitedTipsTicks, 0, MAX_IGNITED_TIPS_TICKS);
    }

    public boolean isIgnitedTipsActive() {
        return ignitedTipsTicks > 0;
    }

    public boolean decrementIgnitedTips() {
        if (ignitedTipsTicks > 0) {
            ignitedTipsTicks--;
            return true;
        }
        return false;
    }

    public int getThermalChargeTicks() {
        return thermalChargeTicks;
    }

    public void setThermalChargeTicks(int thermalChargeTicks) {
        this.thermalChargeTicks = Mth.clamp(thermalChargeTicks, 0, MAX_THERMAL_CHARGE_TICKS);
    }

    public long getLastQuickShotTick() {
        return lastQuickShotTick;
    }

    public void setLastQuickShotTick(long lastQuickShotTick) {
        this.lastQuickShotTick = lastQuickShotTick;
    }

    public int getTrackedTargetId() {
        return trackedTargetId;
    }

    public void setTrackedTargetId(int trackedTargetId) {
        this.trackedTargetId = trackedTargetId;
    }

    public long getLastThermalShotTick() {
        return lastThermalShotTick;
    }

    public void setLastThermalShotTick(long lastThermalShotTick) {
        this.lastThermalShotTick = lastThermalShotTick;
    }

    public int getMobilityBoostTicks() {
        return mobilityBoostTicks;
    }

    public void setMobilityBoostTicks(int mobilityBoostTicks) {
        this.mobilityBoostTicks = Math.max(0, mobilityBoostTicks);
    }

    public void decrementMobilityBoost() {
        if (mobilityBoostTicks > 0) {
            mobilityBoostTicks--;
        }
    }

    public boolean isChargingThermal() {
        return chargingThermal;
    }

    public void setChargingThermal(boolean chargingThermal) {
        this.chargingThermal = chargingThermal;
    }

    public int getAbilityCooldownTicks() {
        return abilityCooldownTicks;
    }

    public int getAbilityCooldownMaxTicks() {
        return abilityCooldownMaxTicks;
    }

    public void startAbilityCooldown(int cooldownTicks) {
        int clamped = Math.max(1, cooldownTicks);
        this.abilityCooldownMaxTicks = clamped;
        this.abilityCooldownTicks = clamped;
    }

    public boolean decrementAbilityCooldown() {
        if (this.abilityCooldownTicks > 0) {
            this.abilityCooldownTicks--;
            return true;
        }
        return false;
    }

    public int getShotEventSeq() {
        return shotEventSeq;
    }

    public int getLastShotKind() {
        return lastShotKind;
    }

    public void recordShotEvent(int shotKind) {
        this.shotEventSeq++;
        this.lastShotKind = Mth.clamp(shotKind, SHOT_KIND_QUICK, SHOT_KIND_THERMAL);
    }

    public int getEvadeLeapTicks() {
        return evadeLeapTicks;
    }

    public void setEvadeLeapTicks(int evadeLeapTicks) {
        this.evadeLeapTicks = Mth.clamp(evadeLeapTicks, 0, EVADE_LEAP_ANIM_TICKS);
    }

    public boolean decrementEvadeLeap() {
        if (this.evadeLeapTicks > 0) {
            this.evadeLeapTicks--;
            return true;
        }
        return false;
    }

    public void applyClientSync(
            int shotComboIndex,
            int ignitedTipsTicks,
            int thermalChargeTicks,
            int abilityCooldownTicks,
            int abilityCooldownMaxTicks,
            int shotEventSeq,
            int lastShotKind,
            int evadeLeapTicks
    ) {
        setShotComboIndex(shotComboIndex);
        setIgnitedTipsTicks(ignitedTipsTicks);
        setThermalChargeTicks(thermalChargeTicks);
        this.abilityCooldownTicks = Math.max(0, abilityCooldownTicks);
        this.abilityCooldownMaxTicks = Math.max(1, abilityCooldownMaxTicks);
        this.shotEventSeq = Math.max(0, shotEventSeq);
        this.lastShotKind = Mth.clamp(lastShotKind, SHOT_KIND_QUICK, SHOT_KIND_THERMAL);
        this.evadeLeapTicks = Mth.clamp(evadeLeapTicks, 0, EVADE_LEAP_ANIM_TICKS);
    }

    public void reset() {
        this.shotComboIndex = 0;
        this.lastShotTick = -1000L;
        this.ignitedTipsTicks = 0;
        this.thermalChargeTicks = 0;
        this.lastQuickShotTick = -1000L;
        this.trackedTargetId = -1;
        this.abilityCooldownTicks = 0;
        this.abilityCooldownMaxTicks = DEFAULT_ABILITY_COOLDOWN_TICKS;
        this.shotEventSeq = 0;
        this.lastShotKind = SHOT_KIND_QUICK;
        this.evadeLeapTicks = 0;
        this.lastThermalShotTick = -1000L;
        this.mobilityBoostTicks = 0;
        this.chargingThermal = false;
    }
}
