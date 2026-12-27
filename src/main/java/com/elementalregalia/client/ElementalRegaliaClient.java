package com.elementalregalia.client;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.client.hud.RoninHudOverlay;
import com.elementalregalia.client.renderer.ChainLightningArcRenderer;
import com.elementalregalia.client.renderer.CycloneVortexRenderer;
import com.elementalregalia.client.renderer.EmberArrowRenderer;
import com.elementalregalia.client.renderer.EmberRangerArmorRenderer;
import com.elementalregalia.client.renderer.EmberRecurveBowRenderer;
import com.elementalregalia.client.renderer.EmberVfxWorldRenderer;
import com.elementalregalia.client.renderer.StormJarlArmorRenderer;
import com.elementalregalia.client.renderer.ThunderCleaveArcRenderer;
import com.elementalregalia.client.renderer.ThunderShockwaveRenderer;
import com.elementalregalia.client.renderer.ThunderfangAxeRenderer;
import com.elementalregalia.client.renderer.TyphoonWhisperRenderer;
import com.elementalregalia.client.renderer.WindRoninArmorRenderer;
import com.elementalregalia.client.renderer.WindSlashArcRenderer;
import com.elementalregalia.client.state.EmberBowRenderContext;
import com.elementalregalia.registry.GeoRenderBridge;
import com.elementalregalia.registry.ModEntities;
import com.elementalregalia.set.ember.EmberRangerArmorItem;
import com.elementalregalia.set.ember.EmberRecurveBowItem;
import com.elementalregalia.set.storm.StormJarlArmorItem;
import com.elementalregalia.set.storm.ThunderfangAxeItem;
import com.elementalregalia.set.wind.TyphoonWhisperItem;
import com.elementalregalia.set.wind.WindRoninArmorItem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public class ElementalRegaliaClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        GeoRenderBridge.register(TyphoonWhisperItem.class, consumer -> consumer.accept(new GeoRenderProvider() {
            private TyphoonWhisperRenderer renderer;

            @Override
            public GeoItemRenderer<?> getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new TyphoonWhisperRenderer();
                }
                return this.renderer;
            }
        }));

        GeoRenderBridge.register(ThunderfangAxeItem.class, consumer -> consumer.accept(new GeoRenderProvider() {
            private ThunderfangAxeRenderer renderer;

            @Override
            public GeoItemRenderer<?> getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new ThunderfangAxeRenderer();
                }
                return this.renderer;
            }
        }));

        GeoRenderBridge.register(EmberRecurveBowItem.class, consumer -> consumer.accept(new GeoRenderProvider() {
            private EmberRecurveBowRenderer renderer;

            @Override
            public GeoItemRenderer<?> getGeoItemRenderer() {
                if (this.renderer == null) {
                    this.renderer = new EmberRecurveBowRenderer();
                }
                return this.renderer;
            }
        }));

        GeoRenderBridge.register(WindRoninArmorItem.class, consumer -> consumer.accept(new GeoRenderProvider() {
            private WindRoninArmorRenderer renderer;

            @Override
            public <E extends LivingEntity, S extends HumanoidRenderState> HumanoidModel<?> getGeoArmorRenderer(
                    E livingEntity,
                    ItemStack itemStack,
                    EquipmentSlot equipmentSlot,
                    EquipmentClientInfo.LayerType layerType,
                    HumanoidModel<S> original
            ) {
                if (this.renderer == null) {
                    this.renderer = new WindRoninArmorRenderer();
                }
                return this.renderer;
            }
        }));

        GeoRenderBridge.register(StormJarlArmorItem.class, consumer -> consumer.accept(new GeoRenderProvider() {
            private StormJarlArmorRenderer renderer;

            @Override
            public <E extends LivingEntity, S extends HumanoidRenderState> HumanoidModel<?> getGeoArmorRenderer(
                    E livingEntity,
                    ItemStack itemStack,
                    EquipmentSlot equipmentSlot,
                    EquipmentClientInfo.LayerType layerType,
                    HumanoidModel<S> original
            ) {
                if (this.renderer == null) {
                    this.renderer = new StormJarlArmorRenderer();
                }
                return this.renderer;
            }
        }));

        GeoRenderBridge.register(EmberRangerArmorItem.class, consumer -> consumer.accept(new GeoRenderProvider() {
            private EmberRangerArmorRenderer renderer;

            @Override
            public <E extends LivingEntity, S extends HumanoidRenderState> HumanoidModel<?> getGeoArmorRenderer(
                    E livingEntity,
                    ItemStack itemStack,
                    EquipmentSlot equipmentSlot,
                    EquipmentClientInfo.LayerType layerType,
                    HumanoidModel<S> original
            ) {
                if (this.renderer == null) {
                    this.renderer = new EmberRangerArmorRenderer();
                }
                return this.renderer;
            }
        }));

        EntityRendererRegistry.register(ModEntities.WIND_SLASH_ARC, WindSlashArcRenderer::new);
        EntityRendererRegistry.register(ModEntities.CYCLONE_VORTEX, CycloneVortexRenderer::new);
        EntityRendererRegistry.register(ModEntities.THUNDER_CLEAVE_ARC, ThunderCleaveArcRenderer::new);
        EntityRendererRegistry.register(ModEntities.CHAIN_LIGHTNING_ARC, ChainLightningArcRenderer::new);
        EntityRendererRegistry.register(ModEntities.THUNDER_SHOCKWAVE, ThunderShockwaveRenderer::new);
        EntityRendererRegistry.register(ModEntities.EMBER_ARROW, EmberArrowRenderer::new);

        WindRoninClientHandler.init();
        EmberRangerClientHandler.init();
        EmberVfxWorldRenderer.init();
        RoninHudOverlay.init();
        WindRoninClientParticles.init();

        EmberRecurveBowItem.setDrawStatePredicate(perspective -> {
            if (perspective == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                    || perspective == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
                return EmberRangerClientHandler.isLocallyCharging();
            }
            if (perspective == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                    || perspective == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
                return EmberBowRenderContext.isDrawingBow();
            }
            return false;
        });
        EmberRecurveBowItem.setClientEvadeCallback(EmberRangerClientHandler::onLocalEvadeActivated);

        ElementalRegalia.LOGGER.info("Initialized Elemental Regalia client renderers, HUD, particles, and combat handlers.");
    }
}
