package com.elementalregalia.set.wind;

/**
 * Per-player runtime combat and Wind Ronin set state stored via Fabric's Attachment API.
 * Intentionally transient (not persisted across deaths) and synced selectively to the client.
 */
public final class RoninPlayerData {
    public static final int MAX_GUST_CHARGES = 5;
    public static final int MAX_COMBO_INDEX = 3;

    // Core combat fields (Hito 3A + fields prepared for Hito 3B)
    private int gustCharges;
    private long lastCombatTick;
    private int comboIndex;
    private long lastAttackTick;
    private boolean isSheathed;
    private int sheathingTicks;
    private int dashTicksRemaining;
    private int invulnerableTicks;

    // Server-side transient tracking fields
    private long lastDecayTick;
    private float pendingAttackStrength = -1.0f;
    private long pendingAttackTick = -1L;
    private long pendingAerialHitTick = -1L;
    private boolean hadFullSetLastTick;
    private boolean holdingKatanaLastTick;
    private long lastKatanaActionTick;
    private int lastAttackSpeedChargeApplied = -1;

    public int getGustCharges() {
        return gustCharges;
    }

    public void setGustCharges(int gustCharges) {
        this.gustCharges = Math.max(0, Math.min(MAX_GUST_CHARGES, gustCharges));
    }

    public boolean addGustCharges(int amount, long currentTick, int decayDelayTicks, int decayIntervalTicks) {
        int previous = this.gustCharges;
        setGustCharges(this.gustCharges + amount);
        this.lastCombatTick = currentTick;
        this.lastDecayTick = currentTick + Math.max(0, decayDelayTicks - decayIntervalTicks);
        return this.gustCharges != previous;
    }

    public int consumeAllGustCharges() {
        int consumed = this.gustCharges;
        this.gustCharges = 0;
        return consumed;
    }

    public long getLastCombatTick() {
        return lastCombatTick;
    }

    public void setLastCombatTick(long lastCombatTick) {
        this.lastCombatTick = lastCombatTick;
    }

    public int getComboIndex() {
        return comboIndex;
    }

    public void setComboIndex(int comboIndex) {
        this.comboIndex = Math.max(0, Math.min(MAX_COMBO_INDEX, comboIndex));
    }

    public long getLastAttackTick() {
        return lastAttackTick;
    }

    public void setLastAttackTick(long lastAttackTick) {
        this.lastAttackTick = lastAttackTick;
    }

    public boolean isSheathed() {
        return isSheathed;
    }

    public void setSheathed(boolean sheathed) {
        this.isSheathed = sheathed;
    }

    public int getSheathingTicks() {
        return sheathingTicks;
    }

    public void setSheathingTicks(int sheathingTicks) {
        this.sheathingTicks = Math.max(0, sheathingTicks);
    }

    public int getDashTicksRemaining() {
        return dashTicksRemaining;
    }

    public void setDashTicksRemaining(int dashTicksRemaining) {
        this.dashTicksRemaining = Math.max(0, dashTicksRemaining);
    }

    public int getInvulnerableTicks() {
        return invulnerableTicks;
    }

    public void setInvulnerableTicks(int invulnerableTicks) {
        this.invulnerableTicks = Math.max(0, invulnerableTicks);
    }

    public void decrementInvulnerableTicks() {
        if (this.invulnerableTicks > 0) {
            this.invulnerableTicks--;
        }
    }

    public long getLastDecayTick() {
        return lastDecayTick;
    }

    public void setLastDecayTick(long lastDecayTick) {
        this.lastDecayTick = lastDecayTick;
    }

    public void recordPendingAttackStrength(float strength, long currentTick) {
        this.pendingAttackStrength = strength;
        this.pendingAttackTick = currentTick;
    }

    public float consumePendingAttackStrength(long currentTick) {
        if (this.pendingAttackTick >= 0L && currentTick - this.pendingAttackTick <= 2L) {
            float value = this.pendingAttackStrength;
            this.pendingAttackStrength = -1.0f;
            this.pendingAttackTick = -1L;
            return value;
        }
        this.pendingAttackStrength = -1.0f;
        this.pendingAttackTick = -1L;
        return -1.0f;
    }

    public void markPendingAerialHit(long currentTick) {
        this.pendingAerialHitTick = currentTick;
    }

    public boolean consumePendingAerialHit(long currentTick) {
        boolean matched = this.pendingAerialHitTick >= 0L && currentTick - this.pendingAerialHitTick <= 2L;
        this.pendingAerialHitTick = -1L;
        return matched;
    }

    public boolean hadFullSetLastTick() {
        return hadFullSetLastTick;
    }

    public void setHadFullSetLastTick(boolean hadFullSetLastTick) {
        this.hadFullSetLastTick = hadFullSetLastTick;
    }

    public boolean wasHoldingKatanaLastTick() {
        return holdingKatanaLastTick;
    }

    public void setHoldingKatanaLastTick(boolean holdingKatanaLastTick) {
        this.holdingKatanaLastTick = holdingKatanaLastTick;
    }

    public long getLastKatanaActionTick() {
        return lastKatanaActionTick;
    }

    public void setLastKatanaActionTick(long lastKatanaActionTick) {
        this.lastKatanaActionTick = lastKatanaActionTick;
    }

    public int getLastAttackSpeedChargeApplied() {
        return lastAttackSpeedChargeApplied;
    }

    public void setLastAttackSpeedChargeApplied(int lastAttackSpeedChargeApplied) {
        this.lastAttackSpeedChargeApplied = lastAttackSpeedChargeApplied;
    }

    public void applySyncedState(
            int gustCharges,
            int comboIndex,
            boolean isSheathed,
            int sheathingTicks,
            int dashTicksRemaining
    ) {
        setGustCharges(gustCharges);
        setComboIndex(comboIndex);
        this.isSheathed = isSheathed;
        setSheathingTicks(sheathingTicks);
        setDashTicksRemaining(dashTicksRemaining);
    }
}
