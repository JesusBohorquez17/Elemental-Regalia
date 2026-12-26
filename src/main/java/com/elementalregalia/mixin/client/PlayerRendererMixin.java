package com.elementalregalia.mixin.client;

import com.elementalregalia.client.state.ClientCombatAnimState;
import com.elementalregalia.client.state.PlayerCombatRenderStateAccess;
import com.elementalregalia.client.state.WindRoninRenderStateAccess;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.set.wind.RoninPlayerData;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;F)V",
            at = @At("TAIL")
    )
    private void elementalRegalia$extractPlayerCombatState(
            AbstractClientPlayer player,
            PlayerRenderState state,
            float partialTick,
            CallbackInfo ci
    ) {
        ItemStack mainHand = player.getMainHandItem();
        boolean holdingKatana = mainHand.is(ModItems.TYPHOON_WHISPER);
        boolean holdingGreataxe = mainHand.is(ModItems.THUNDERFANG_AXE);
        RoninPlayerData data = ModAttachments.getRoninData(player);
        ClientCombatAnimState.Snapshot animSnap = null;
        if (holdingKatana
                && data.getSheathingTicks() <= 0
                && data.getDashTicksRemaining() <= 0) {
            animSnap = ClientCombatAnimState.sample(player.getUUID(), partialTick);
        } else if (holdingGreataxe) {
            animSnap = ClientCombatAnimState.sampleGreataxe(player.getUUID(), partialTick);
        }

        boolean activelySwinging = animSnap != null;
        boolean effectivelySheathed = data.isSheathed() && !activelySwinging;

        if ((holdingKatana && (activelySwinging || !effectivelySheathed))
                || (holdingGreataxe && (activelySwinging || ClientCombatAnimState.shouldSuppressGreataxeVanillaSwing(player.getUUID())))) {
            // Suppress vanilla generic chop so HumanoidModelMixin drives 3rd-person procedural poses cleanly
            state.attackTime = 0.0f;
        }

        if (state instanceof PlayerCombatRenderStateAccess combatState) {
            combatState.er_setHoldingKatana(holdingKatana);
            combatState.er_setHoldingGreataxe(holdingGreataxe);
            combatState.er_setSheathed(effectivelySheathed);
            combatState.er_setSheathingTicks(data.getSheathingTicks());
            combatState.er_setComboIndex(data.getComboIndex());

            if (activelySwinging) {
                combatState.er_setAttackStep(animSnap.activeStep());
                combatState.er_setAttackProgress(animSnap.progress());
                combatState.er_setBattoSwing(animSnap.isBatto());
            } else {
                combatState.er_setAttackStep(0);
                combatState.er_setAttackProgress(-1.0f);
                combatState.er_setBattoSwing(false);
            }
        }

        if (state instanceof WindRoninRenderStateAccess armorAccess) {
            // Hide hilt inside katana_saya immediately when Typhoon Whisper is drawn or actively unsheathing (Batto)
            armorAccess.elementalRegalia$setHideKatanaHiltInSaya(holdingKatana && !effectivelySheathed);
        }
    }
}
