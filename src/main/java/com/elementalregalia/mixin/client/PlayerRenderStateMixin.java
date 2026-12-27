package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.PlayerCombatRenderStateAccess;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PlayerRenderState.class)
public class PlayerRenderStateMixin implements PlayerCombatRenderStateAccess {
    @Unique
    private boolean er_holdingKatana;

    @Unique
    private boolean er_holdingGreataxe;

    @Unique
    private boolean er_isSheathed;

    @Unique
    private int er_sheathingTicks;

    @Unique
    private int er_comboIndex;

    @Unique
    private int er_attackStep;

    @Unique
    private float er_attackProgress = -1.0f;

    @Unique
    private boolean er_isBattoSwing;

    @Unique
    private boolean er_holdingEmberBow;

    @Unique
    private float er_bowChargeProgress;

    @Unique
    private float er_bowRecoilProgress = -1.0f;

    @Unique
    private int er_bowShotKind;

    @Unique
    private float er_bowEvadeProgress = -1.0f;

    @Override
    public boolean er_isHoldingKatana() {
        return this.er_holdingKatana;
    }

    @Override
    public void er_setHoldingKatana(boolean holdingKatana) {
        this.er_holdingKatana = holdingKatana;
    }

    @Override
    public boolean er_isHoldingGreataxe() {
        return this.er_holdingGreataxe;
    }

    @Override
    public void er_setHoldingGreataxe(boolean holdingGreataxe) {
        this.er_holdingGreataxe = holdingGreataxe;
    }

    @Override
    public boolean er_isSheathed() {
        return this.er_isSheathed;
    }

    @Override
    public void er_setSheathed(boolean sheathed) {
        this.er_isSheathed = sheathed;
    }

    @Override
    public int er_getSheathingTicks() {
        return this.er_sheathingTicks;
    }

    @Override
    public void er_setSheathingTicks(int sheathingTicks) {
        this.er_sheathingTicks = sheathingTicks;
    }

    @Override
    public int er_getComboIndex() {
        return this.er_comboIndex;
    }

    @Override
    public void er_setComboIndex(int comboIndex) {
        this.er_comboIndex = comboIndex;
    }

    @Override
    public int er_getAttackStep() {
        return this.er_attackStep;
    }

    @Override
    public void er_setAttackStep(int attackStep) {
        this.er_attackStep = attackStep;
    }

    @Override
    public float er_getAttackProgress() {
        return this.er_attackProgress;
    }

    @Override
    public void er_setAttackProgress(float attackProgress) {
        this.er_attackProgress = attackProgress;
    }

    @Override
    public boolean er_isBattoSwing() {
        return this.er_isBattoSwing;
    }

    @Override
    public void er_setBattoSwing(boolean battoSwing) {
        this.er_isBattoSwing = battoSwing;
    }

    @Override
    public boolean er_isHoldingEmberBow() {
        return this.er_holdingEmberBow;
    }

    @Override
    public void er_setHoldingEmberBow(boolean holdingEmberBow) {
        this.er_holdingEmberBow = holdingEmberBow;
    }

    @Override
    public float er_getBowChargeProgress() {
        return this.er_bowChargeProgress;
    }

    @Override
    public void er_setBowChargeProgress(float chargeProgress) {
        this.er_bowChargeProgress = chargeProgress;
    }

    @Override
    public float er_getBowRecoilProgress() {
        return this.er_bowRecoilProgress;
    }

    @Override
    public void er_setBowRecoilProgress(float recoilProgress) {
        this.er_bowRecoilProgress = recoilProgress;
    }

    @Override
    public int er_getBowShotKind() {
        return this.er_bowShotKind;
    }

    @Override
    public void er_setBowShotKind(int shotKind) {
        this.er_bowShotKind = shotKind;
    }

    @Override
    public float er_getBowEvadeProgress() {
        return this.er_bowEvadeProgress;
    }

    @Override
    public void er_setBowEvadeProgress(float evadeProgress) {
        this.er_bowEvadeProgress = evadeProgress;
    }
}
