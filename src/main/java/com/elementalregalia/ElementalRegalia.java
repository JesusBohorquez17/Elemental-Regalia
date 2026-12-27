package com.elementalregalia;

import com.elementalregalia.config.ModConfig;
import com.elementalregalia.core.combat.CombatStyleHandler;
import com.elementalregalia.core.combat.CombatStyleRegistry;
import com.elementalregalia.core.combat.IaijutsuCombatStyle;
import com.elementalregalia.core.set.SetTracker;
import com.elementalregalia.registry.ModArmorMaterials;
import com.elementalregalia.registry.ModAttachments;
import com.elementalregalia.registry.ModCreativeTabs;
import com.elementalregalia.registry.ModEffects;
import com.elementalregalia.registry.ModEntities;
import com.elementalregalia.registry.ModItems;
import com.elementalregalia.registry.ModNetworking;
import com.elementalregalia.registry.RoninSheatheStateBridge;
import com.elementalregalia.set.ember.EmberRangerMechanics;
import com.elementalregalia.set.ember.EmberRangerSet;
import com.elementalregalia.set.ember.PreyMarkHandler;
import com.elementalregalia.set.thunder.BerserkerCombatStyle;
import com.elementalregalia.set.thunder.LightningJudgementHandler;
import com.elementalregalia.set.thunder.StormJarlMechanics;
import com.elementalregalia.set.thunder.StormJarlSet;
import com.elementalregalia.set.wind.CycloneSlashHandler;
import com.elementalregalia.set.wind.WindRoninMechanics;
import com.elementalregalia.set.wind.WindRoninSet;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ElementalRegalia implements ModInitializer {
    public static final String MOD_ID = "elemental_regalia";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModConfig.load();
        ModArmorMaterials.init();
        ModEffects.init();
        ModItems.init();
        ModEntities.init();
        ModCreativeTabs.init();
        ModAttachments.init();
        ModNetworking.registerPayloads();
        ModNetworking.registerServerReceivers();

        CombatStyleRegistry.register(IaijutsuCombatStyle.INSTANCE);
        CombatStyleRegistry.register(BerserkerCombatStyle.INSTANCE);
        SetTracker.register(WindRoninSet.INSTANCE);
        SetTracker.register(StormJarlSet.INSTANCE);
        SetTracker.register(EmberRangerSet.INSTANCE);

        CombatStyleHandler.init();
        WindRoninMechanics.init();
        StormJarlMechanics.init();
        EmberRangerMechanics.init();
        PreyMarkHandler.init();
        CycloneSlashHandler.init();
        LightningJudgementHandler.init();
        RoninSheatheStateBridge.setSheathedPredicate(
                entity -> entity instanceof Player player && ModAttachments.getRoninData(player).isSheathed()
        );

        LOGGER.info("Initialized Elemental Regalia ({} sets, {} combat styles).",
                SetTracker.all().size(), CombatStyleRegistry.all().size());
    }
}
