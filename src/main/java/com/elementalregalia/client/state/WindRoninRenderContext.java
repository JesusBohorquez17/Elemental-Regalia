package com.elementalregalia.client.state;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Holds a stack of active {@link HumanoidRenderState} instances during {@code HumanoidArmorLayer#render}
 * so {@code WindRoninArmorRenderer} reads strictly from extracted 1.21.4 render state.
 */
public final class WindRoninRenderContext {
    private static final ThreadLocal<Deque<HumanoidRenderState>> STATE_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);

    private WindRoninRenderContext() {
    }

    public static void push(HumanoidRenderState state) {
        STATE_STACK.get().push(state);
    }

    public static void pop() {
        Deque<HumanoidRenderState> stack = STATE_STACK.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
        if (stack.isEmpty()) {
            STATE_STACK.remove();
        }
    }

    /**
     * Returns {@code true} ONLY when the entity is actively holding {@code typhoon_whisper}
     * in its drawn (unsheathed) state. Returns {@code false} when not holding the katana
     * OR when {@code isSheathed == true}, meaning {@code katana_hilt_in_saya} should be shown.
     */
    @Nullable
    public static Boolean getHideKatanaHiltInSaya() {
        Deque<HumanoidRenderState> stack = STATE_STACK.get();
        HumanoidRenderState state = stack.peek();
        if (state instanceof PlayerCombatRenderStateAccess combatState) {
            boolean showHiltInSaya = !combatState.er_isHoldingKatana() || combatState.er_isSheathed();
            return !showHiltInSaya;
        }
        if (state instanceof WindRoninRenderStateAccess access && access.elementalRegalia$hasWindRoninState()) {
            return access.elementalRegalia$shouldHideKatanaHiltInSaya();
        }
        return null;
    }

    public static boolean shouldHideKatanaHiltInSaya() {
        return Boolean.TRUE.equals(getHideKatanaHiltInSaya());
    }
}
