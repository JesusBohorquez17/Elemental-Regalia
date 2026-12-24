package com.elementalregalia.client.state;

/**
 * Duck interface mixed into {@code HumanoidRenderState} to carry Wind Ronin
 * render-time flags extracted during {@code extractRenderState}.
 */
public interface WindRoninRenderStateAccess {
    boolean elementalRegalia$hasWindRoninState();

    boolean elementalRegalia$shouldHideKatanaHiltInSaya();

    void elementalRegalia$setHideKatanaHiltInSaya(boolean hide);
}
