package com.elementalregalia.set.thunder;

/**
 * Per-player transient combat and passive state for the Storm Jarl set ("Furia del Valhalla")
 * and Berserker del Norte combat style.
 */
public final class StormJarlPlayerData {
    public static final int MAX_OVERLOAD_CHARGES = 5;
    public static final int COUNTER_WINDOW_DURATION_TICKS = 40;

    private int overloadCharges;
    private long lastOverloadTick;
    private long lastDecayTick;
    private long lastHitChargeTick = -100L;
    private int counterWindowTicks;
    private int comboIndex;
    private long lastAttackTick;
    private int slamPendingTicks;
    private int judgementCooldownTicks;
    private int judgementCooldownMaxTicks = 160;

    // Server-side attribute tracking
    private boolean hadFullSetLastTick;

    public int getOverloadCharges() {
        return overloadCharges;
    }

    public void setOverloadCharges(int overloadCharges) {
        this.overloadCharges = Math.max(0, Math.min(MAX_OVERLOAD_CHARGES, overloadCharges));
    }

    public boolean addOverloadCharges(int amount, long gameTime) {
        int previous = this.overloadCharges;
        setOverloadCharges(this.overloadCharges + amount);
        this.lastOverloadTick = gameTime;
        this.lastDecayTick = gameTime;
        return this.overloadCharges != previous;
    }

    public int consumeAllOverloadCharges() {
        int consumed = this.overloadCharges;
        this.overloadCharges = 0;
        return consumed;
    }

    public long getLastOverloadTick() {
        return lastOverloadTick;
    }

    public void setLastOverloadTick(long lastOverloadTick) {
        this.lastOverloadTick = lastOverloadTick;
    }

    public long getLastDecayTick() {
        return lastDecayTick;
    }

    public void setLastDecayTick(long lastDecayTick) {
        this.lastDecayTick = lastDecayTick;
    }

    public long getLastHitChargeTick() {
        return lastHitChargeTick;
    }

    public void setLastHitChargeTick(long lastHitChargeTick) {
        this.lastHitChargeTick = lastHitChargeTick;
    }

    public int getCounterWindowTicks() {
        return counterWindowTicks;
    }

    public void setCounterWindowTicks(int counterWindowTicks) {
        this.counterWindowTicks = Math.max(0, counterWindowTicks);
    }

    public boolean decrementCounterWindow() {
        if (this.counterWindowTicks > 0) {
            this.counterWindowTicks--;
            return this.counterWindowTicks == 0;
        }
        return false;
    }

    public int getComboIndex() {
        return comboIndex;
    }

    public void setComboIndex(int comboIndex) {
        this.comboIndex = Math.max(0, Math.min(2, comboIndex));
    }

    public long getLastAttackTick() {
        return lastAttackTick;
    }

    public void setLastAttackTick(long lastAttackTick) {
        this.lastAttackTick = lastAttackTick;
    }

    public int getSlamPendingTicks() {
        return slamPendingTicks;
    }

    public void setSlamPendingTicks(int slamPendingTicks) {
        this.slamPendingTicks = Math.max(0, slamPendingTicks);
    }

    public int getJudgementCooldownTicks() {
        return judgementCooldownTicks;
    }

    public void setJudgementCooldownTicks(int judgementCooldownTicks) {
        this.judgementCooldownTicks = Math.max(0, judgementCooldownTicks);
    }

    public int getJudgementCooldownMaxTicks() {
        return Math.max(1, judgementCooldownMaxTicks);
    }

    public void setJudgementCooldownMaxTicks(int judgementCooldownMaxTicks) {
        this.judgementCooldownMaxTicks = Math.max(1, judgementCooldownMaxTicks);
    }

    public void startJudgementCooldown(int durationTicks) {
        int clamped = Math.max(1, durationTicks);
        this.judgementCooldownMaxTicks = clamped;
        this.judgementCooldownTicks = clamped;
    }

    public boolean decrementJudgementCooldown() {
        if (this.judgementCooldownTicks > 0) {
            this.judgementCooldownTicks--;
            return this.judgementCooldownTicks == 0;
        }
        return false;
    }

    public boolean hadFullSetLastTick() {
        return hadFullSetLastTick;
    }

    public void setHadFullSetLastTick(boolean hadFullSetLastTick) {
        this.hadFullSetLastTick = hadFullSetLastTick;
    }

    public void tickClientTimers() {
        if (this.counterWindowTicks > 0) {
            this.counterWindowTicks--;
        }
        if (this.judgementCooldownTicks > 0) {
            this.judgementCooldownTicks--;
        }
        if (this.slamPendingTicks > 0) {
            this.slamPendingTicks--;
        }
    }

    public void applySyncedState(
            int overloadCharges,
            int comboIndex,
            int counterWindowTicks,
            int slamPendingTicks,
            int judgementCooldownTicks,
            int judgementCooldownMaxTicks
    ) {
        setOverloadCharges(overloadCharges);
        setComboIndex(comboIndex);
        setCounterWindowTicks(counterWindowTicks);
        setSlamPendingTicks(slamPendingTicks);
        setJudgementCooldownMaxTicks(judgementCooldownMaxTicks);
        setJudgementCooldownTicks(judgementCooldownTicks);
    }
}
