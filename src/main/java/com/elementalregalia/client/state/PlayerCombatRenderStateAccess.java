package com.elementalregalia.client.state;

/**
 * Duck interface mixed into {@code PlayerRenderState} to carry extracted Iaijutsu combat posture,
 * sheathing state, and procedural combo swing progress strictly following Minecraft 1.21.4's
 * {@code EntityRenderState} pipeline.
 */
public interface PlayerCombatRenderStateAccess {
    boolean er_isHoldingKatana();

    void er_setHoldingKatana(boolean holdingKatana);

    boolean er_isHoldingGreataxe();

    void er_setHoldingGreataxe(boolean holdingGreataxe);

    boolean er_isSheathed();

    void er_setSheathed(boolean sheathed);

    int er_getSheathingTicks();

    void er_setSheathingTicks(int sheathingTicks);

    int er_getComboIndex();

    void er_setComboIndex(int comboIndex);

    int er_getAttackStep();

    void er_setAttackStep(int attackStep);

    float er_getAttackProgress();

    void er_setAttackProgress(float attackProgress);

    boolean er_isBattoSwing();

    void er_setBattoSwing(boolean battoSwing);

    boolean er_isHoldingEmberBow();

    void er_setHoldingEmberBow(boolean holdingEmberBow);

    float er_getBowChargeProgress();

    void er_setBowChargeProgress(float chargeProgress);

    float er_getBowRecoilProgress();

    void er_setBowRecoilProgress(float recoilProgress);

    int er_getBowShotKind();

    void er_setBowShotKind(int shotKind);

    float er_getBowEvadeProgress();

    void er_setBowEvadeProgress(float evadeProgress);
}
