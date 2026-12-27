package com.elementalregalia.registry;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.set.ember.EmberRangerPlayerData;
import com.elementalregalia.set.thunder.StormJarlPlayerData;
import com.elementalregalia.set.wind.RoninPlayerData;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

/**
 * Registers Fabric Data Attachments for per-player combat state.
 */
public final class ModAttachments {
    /**
     * Transient per-player Wind Ronin & Iaijutsu state (resets cleanly on respawn).
     */
    public static final AttachmentType<RoninPlayerData> RONIN_PLAYER_DATA = AttachmentRegistry.create(
            ElementalRegalia.id("ronin_player_data"),
            builder -> builder.initializer(RoninPlayerData::new)
    );

    /**
     * Transient per-player Storm Jarl & Berserker del Norte state (resets cleanly on respawn).
     */
    public static final AttachmentType<StormJarlPlayerData> STORM_JARL_PLAYER_DATA = AttachmentRegistry.create(
            ElementalRegalia.id("storm_jarl_player_data"),
            builder -> builder.initializer(StormJarlPlayerData::new)
    );

    /**
     * Transient per-player Ember Ranger bow combo, ignited tips, thermal charge, and tracking state.
     */
    public static final AttachmentType<EmberRangerPlayerData> EMBER_RANGER_PLAYER_DATA = AttachmentRegistry.create(
            ElementalRegalia.id("ember_ranger_player_data"),
            builder -> builder.initializer(EmberRangerPlayerData::new)
    );

    private ModAttachments() {
    }

    public static RoninPlayerData getRoninData(Player player) {
        return player.getAttachedOrCreate(RONIN_PLAYER_DATA);
    }

    public static StormJarlPlayerData getStormData(Player player) {
        return player.getAttachedOrCreate(STORM_JARL_PLAYER_DATA);
    }

    public static EmberRangerPlayerData getEmberData(Player player) {
        return player.getAttachedOrCreate(EMBER_RANGER_PLAYER_DATA);
    }

    public static void init() {
        ElementalRegalia.LOGGER.debug("Registered Elemental Regalia player attachments.");
    }
}
