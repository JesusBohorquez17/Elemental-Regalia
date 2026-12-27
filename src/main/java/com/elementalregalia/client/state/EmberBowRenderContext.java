package com.elementalregalia.client.state;

import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * ThreadLocal stack of active {@link ArmedEntityRenderState} instances during
 * {@code ItemInHandLayer#renderArmWithItem}, allowing GeckoLib's {@code EmberRecurveBowItem}
 * third-person {@code draw} controller to read strictly from extracted 1.21.4 render state.
 */
public final class EmberBowRenderContext {
    private static final ThreadLocal<Deque<ArmedEntityRenderState>> STATE_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);

    private EmberBowRenderContext() {
    }

    public static void push(ArmedEntityRenderState state) {
        STATE_STACK.get().push(state);
    }

    public static void pop() {
        Deque<ArmedEntityRenderState> stack = STATE_STACK.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
        if (stack.isEmpty()) {
            STATE_STACK.remove();
        }
    }

    public static boolean isDrawingBow() {
        Deque<ArmedEntityRenderState> stack = STATE_STACK.get();
        ArmedEntityRenderState state = stack.peek();
        if (state instanceof PlayerCombatRenderStateAccess combat) {
            return combat.er_isHoldingEmberBow() && combat.er_getBowChargeProgress() > 0.01f;
        }
        return false;
    }
}
