package com.elementalregalia.registry;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.core.combat.CombatStyleHandler;
import com.elementalregalia.core.combat.SpawnWindSlashVfxPayload;
import com.elementalregalia.set.thunder.StormJarlPlayerData;
import com.elementalregalia.set.wind.RoninPlayerData;
import com.elementalregalia.set.wind.WindRoninMechanics;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Fabric 1.21.4 CustomPacketPayload definitions and server-side networking registration.
 */
public final class ModNetworking {
    private ModNetworking() {
    }

    /**
     * S2C payload synchronizing Wind Ronin & Iaijutsu combat state to the owning client and tracking players.
     */
    public record SyncCombatStatePayload(
            int entityId,
            int gustCharges,
            int comboIndex,
            boolean isSheathed,
            int sheathingTicks,
            int dashTicksRemaining
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SyncCombatStatePayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("sync_combat_state"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncCombatStatePayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, SyncCombatStatePayload::entityId,
                        ByteBufCodecs.VAR_INT, SyncCombatStatePayload::gustCharges,
                        ByteBufCodecs.VAR_INT, SyncCombatStatePayload::comboIndex,
                        ByteBufCodecs.BOOL, SyncCombatStatePayload::isSheathed,
                        ByteBufCodecs.VAR_INT, SyncCombatStatePayload::sheathingTicks,
                        ByteBufCodecs.VAR_INT, SyncCombatStatePayload::dashTicksRemaining,
                        SyncCombatStatePayload::new
                );

        public static SyncCombatStatePayload fromData(ServerPlayer player, RoninPlayerData data) {
            return new SyncCombatStatePayload(
                    player.getId(),
                    data.getGustCharges(),
                    data.getComboIndex(),
                    data.isSheathed(),
                    data.getSheathingTicks(),
                    data.getDashTicksRemaining()
            );
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * C2S payload requesting a server-validated Wind Ronin mid-air double jump.
     */
    public record AirJumpPayload() implements CustomPacketPayload {
        public static final AirJumpPayload INSTANCE = new AirJumpPayload();

        public static final CustomPacketPayload.Type<AirJumpPayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("air_jump"));

        public static final StreamCodec<RegistryFriendlyByteBuf, AirJumpPayload> STREAM_CODEC =
                StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * C2S payload sent when a player swings a {@code CombatStyleProvider} weapon into open air (MISS),
     * allowing wide-arc sweeps and Batto / Kirioroshi bonus-reach strikes to connect server-side.
     */
    public record CombatSwingPayload() implements CustomPacketPayload {
        public static final CombatSwingPayload INSTANCE = new CombatSwingPayload();

        public static final CustomPacketPayload.Type<CombatSwingPayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("combat_swing"));

        public static final StreamCodec<RegistryFriendlyByteBuf, CombatSwingPayload> STREAM_CODEC =
                StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * S2C payload synchronizing Storm Jarl overload charges, Berserker combo step,
     * Contraataque Trueno window, slam state, and Lightning Judgement cooldown.
     */
    public record SyncStormStatePayload(
            int entityId,
            int overloadCharges,
            int comboIndex,
            int counterWindowTicks,
            int slamPendingTicks,
            int judgementCooldownTicks,
            int judgementCooldownMaxTicks
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SyncStormStatePayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("sync_storm_state"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncStormStatePayload> STREAM_CODEC =
                StreamCodec.of(SyncStormStatePayload::encode, SyncStormStatePayload::decode);

        private static void encode(RegistryFriendlyByteBuf buf, SyncStormStatePayload payload) {
            buf.writeVarInt(payload.entityId);
            buf.writeVarInt(payload.overloadCharges);
            buf.writeVarInt(payload.comboIndex);
            buf.writeVarInt(payload.counterWindowTicks);
            buf.writeVarInt(payload.slamPendingTicks);
            buf.writeVarInt(payload.judgementCooldownTicks);
            buf.writeVarInt(payload.judgementCooldownMaxTicks);
        }

        private static SyncStormStatePayload decode(RegistryFriendlyByteBuf buf) {
            return new SyncStormStatePayload(
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            );
        }

        public static SyncStormStatePayload fromData(ServerPlayer player, StormJarlPlayerData data) {
            return new SyncStormStatePayload(
                    player.getId(),
                    data.getOverloadCharges(),
                    data.getComboIndex(),
                    data.getCounterWindowTicks(),
                    data.getSlamPendingTicks(),
                    data.getJudgementCooldownTicks(),
                    data.getJudgementCooldownMaxTicks()
            );
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void registerPayloads() {
        PayloadTypeRegistry.playS2C().register(SyncCombatStatePayload.TYPE, SyncCombatStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncStormStatePayload.TYPE, SyncStormStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SpawnWindSlashVfxPayload.TYPE, SpawnWindSlashVfxPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(AirJumpPayload.TYPE, AirJumpPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(CombatSwingPayload.TYPE, CombatSwingPayload.STREAM_CODEC);
        ElementalRegalia.LOGGER.debug("Registered Elemental Regalia network payloads.");
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(AirJumpPayload.TYPE, (payload, context) ->
                context.server().execute(() -> WindRoninMechanics.handleAirJumpRequest(context.player()))
        );

        ServerPlayNetworking.registerGlobalReceiver(CombatSwingPayload.TYPE, (payload, context) ->
                context.server().execute(() -> CombatStyleHandler.executeStyleAttack(context.player(), null))
        );

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            syncCombatState(handler.player);
            syncStormState(handler.player);
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            syncCombatState(newPlayer);
            syncStormState(newPlayer);
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, watcher) -> {
            if (trackedEntity instanceof ServerPlayer trackedPlayer && watcher.connection != null) {
                RoninPlayerData data = ModAttachments.getRoninData(trackedPlayer);
                ServerPlayNetworking.send(watcher, SyncCombatStatePayload.fromData(trackedPlayer, data));
                StormJarlPlayerData stormData = ModAttachments.getStormData(trackedPlayer);
                ServerPlayNetworking.send(watcher, SyncStormStatePayload.fromData(trackedPlayer, stormData));
            }
        });
    }

    public static void syncCombatState(ServerPlayer player) {
        if (player == null || player.connection == null) {
            return;
        }
        RoninPlayerData data = ModAttachments.getRoninData(player);
        SyncCombatStatePayload payload = SyncCombatStatePayload.fromData(player, data);
        ServerPlayNetworking.send(player, payload);
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            if (watcher != player && watcher.connection != null) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }

    public static void syncStormState(ServerPlayer player) {
        if (player == null || player.connection == null) {
            return;
        }
        StormJarlPlayerData data = ModAttachments.getStormData(player);
        SyncStormStatePayload payload = SyncStormStatePayload.fromData(player, data);
        ServerPlayNetworking.send(player, payload);
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            if (watcher != player && watcher.connection != null) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }
}
