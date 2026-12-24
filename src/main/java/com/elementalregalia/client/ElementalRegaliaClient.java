package com.elementalregalia.client;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.client.hud.RoninHudOverlay;
import com.elementalregalia.client.renderer.CycloneVortexRenderer;
import com.elementalregalia.client.renderer.TyphoonWhisperRenderer;
import com.elementalregalia.client.renderer.WindRoninArmorRenderer;
import com.elementalregalia.client.renderer.WindSlashArcRenderer;
import com.elementalregalia.registry.GeoRenderBridge;
import com.elementalregalia.registry.ModEntities;
import com.elementalregalia.set.wind.TyphoonWhisperItem;
import com.elementalregalia.set.wind.WindRoninArmorItem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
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

        EntityRendererRegistry.register(ModEntities.WIND_SLASH_ARC, WindSlashArcRenderer::new);
        EntityRendererRegistry.register(ModEntities.CYCLONE_VORTEX, CycloneVortexRenderer::new);

        WindRoninClientHandler.init();
        RoninHudOverlay.init();
        WindRoninClientParticles.init();

        ElementalRegalia.LOGGER.info("Initialized Elemental Regalia client renderers, HUD, particles, and combat handlers.");
    }
}
