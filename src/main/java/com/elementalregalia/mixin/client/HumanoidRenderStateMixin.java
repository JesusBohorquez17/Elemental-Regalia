package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.WindRoninRenderStateAccess;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(HumanoidRenderState.class)
public class HumanoidRenderStateMixin implements WindRoninRenderStateAccess {
    @Unique
    private boolean elementalRegalia$hasWindRoninState;

    @Unique
    private boolean elementalRegalia$hideKatanaHiltInSaya;

    @Override
    public boolean elementalRegalia$hasWindRoninState() {
        return this.elementalRegalia$hasWindRoninState;
    }

    @Override
    public boolean elementalRegalia$shouldHideKatanaHiltInSaya() {
        return this.elementalRegalia$hideKatanaHiltInSaya;
    }

    @Override
    public void elementalRegalia$setHideKatanaHiltInSaya(boolean hide) {
        this.elementalRegalia$hasWindRoninState = true;
        this.elementalRegalia$hideKatanaHiltInSaya = hide;
    }
}
