package com.elementalregalia.registry;

import com.elementalregalia.ElementalRegalia;
import com.elementalregalia.core.combat.CombatStyleHandler;
import com.elementalregalia.core.combat.SpawnWindSlashVfxPayload;
import com.elementalregalia.set.ember.EmberRangerMechanics;
import com.elementalregalia.set.ember.EmberRangerPlayerData;
import com.elementalregalia.set.ember.SpawnEmberVfxPayload;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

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

    /**
     * C2S payload requesting a "Ráfaga de Caza" quick shot step on the server.
     */
    public record EmberQuickShotPayload() implements CustomPacketPayload {
        public static final EmberQuickShotPayload INSTANCE = new EmberQuickShotPayload();

        public static final CustomPacketPayload.Type<EmberQuickShotPayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("ember_quick_shot"));

        public static final StreamCodec<RegistryFriendlyByteBuf, EmberQuickShotPayload> STREAM_CODEC =
                StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * C2S payload firing the charged "Flechas de Rastreo Térmico" volley upon releasing full charge (>= 30 ticks).
     */
    public record EmberThermalShotPayload() implements CustomPacketPayload {
        public static final EmberThermalShotPayload INSTANCE = new EmberThermalShotPayload();

        public static final CustomPacketPayload.Type<EmberThermalShotPayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("ember_thermal_shot"));

        public static final StreamCodec<RegistryFriendlyByteBuf, EmberThermalShotPayload> STREAM_CODEC =
                StreamCodec.unit(INSTANCE);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * C2S payload notifying the server when the player enters or exits Left-Click thermal charging
     * so Instinto de Brasa movement speed and synced charge ticks stay authoritative.
     */
    public record EmberChargeStatePayload(boolean charging) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<EmberChargeStatePayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("ember_charge_state"));

        public static final StreamCodec<RegistryFriendlyByteBuf, EmberChargeStatePayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.BOOL, EmberChargeStatePayload::charging,
                        EmberChargeStatePayload::new
                );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * S2C payload synchronizing Ember Ranger shot combo index (0..4), ignited tips ticks (0..120),
     * thermal charge ticks (0..30), Prey Mark cooldown, shot animation events, and evade leap ticks.
     */
    public record SyncEmberStatePayload(
            int entityId,
            int shotComboIndex,
            int ignitedTipsTicks,
            int thermalChargeTicks,
            int abilityCooldownTicks,
            int abilityCooldownMaxTicks,
            int shotEventSeq,
            int lastShotKind,
            int evadeLeapTicks
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SyncEmberStatePayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("sync_ember_state"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncEmberStatePayload> STREAM_CODEC =
                StreamCodec.of(SyncEmberStatePayload::encode, SyncEmberStatePayload::decode);

        private static void encode(RegistryFriendlyByteBuf buf, SyncEmberStatePayload payload) {
            buf.writeVarInt(payload.entityId);
            buf.writeVarInt(payload.shotComboIndex);
            buf.writeVarInt(payload.ignitedTipsTicks);
            buf.writeVarInt(payload.thermalChargeTicks);
            buf.writeVarInt(payload.abilityCooldownTicks);
            buf.writeVarInt(payload.abilityCooldownMaxTicks);
            buf.writeVarInt(payload.shotEventSeq);
            buf.writeVarInt(payload.lastShotKind);
            buf.writeVarInt(payload.evadeLeapTicks);
        }

        private static SyncEmberStatePayload decode(RegistryFriendlyByteBuf buf) {
            return new SyncEmberStatePayload(
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            );
        }

        public static SyncEmberStatePayload fromData(ServerPlayer player, EmberRangerPlayerData data) {
            return new SyncEmberStatePayload(
                    player.getId(),
                    data.getShotComboIndex(),
                    data.getIgnitedTipsTicks(),
                    data.getThermalChargeTicks(),
                    data.getAbilityCooldownTicks(),
                    data.getAbilityCooldownMaxTicks(),
                    data.getShotEventSeq(),
                    data.getLastShotKind(),
                    data.getEvadeLeapTicks()
            );
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * S2C payload syncing {@link ModEffects#PREY_MARK} status on any living entity to tracking clients
     * so the 3D emissive runic sigil renders reliably on mobs as well as players.
     */
    public record SyncPreyMarkPayload(
            int entityId,
            int durationTicks
    ) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<SyncPreyMarkPayload> TYPE =
                new CustomPacketPayload.Type<>(ElementalRegalia.id("sync_prey_mark"));

        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPreyMarkPayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT, SyncPreyMarkPayload::entityId,
                        ByteBufCodecs.VAR_INT, SyncPreyMarkPayload::durationTicks,
                        SyncPreyMarkPayload::new
                );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void registerPayloads() {
        PayloadTypeRegistry.playS2C().register(SyncCombatStatePayload.TYPE, SyncCombatStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncStormStatePayload.TYPE, SyncStormStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncEmberStatePayload.TYPE, SyncEmberStatePayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SyncPreyMarkPayload.TYPE, SyncPreyMarkPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SpawnWindSlashVfxPayload.TYPE, SpawnWindSlashVfxPayload.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(SpawnEmberVfxPayload.TYPE, SpawnEmberVfxPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(AirJumpPayload.TYPE, AirJumpPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(CombatSwingPayload.TYPE, CombatSwingPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(EmberQuickShotPayload.TYPE, EmberQuickShotPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(EmberThermalShotPayload.TYPE, EmberThermalShotPayload.STREAM_CODEC);
        PayloadTypeRegistry.playC2S().register(EmberChargeStatePayload.TYPE, EmberChargeStatePayload.STREAM_CODEC);
        ElementalRegalia.LOGGER.debug("Registered Elemental Regalia network payloads.");
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(AirJumpPayload.TYPE, (payload, context) ->
                context.server().execute(() -> WindRoninMechanics.handleAirJumpRequest(context.player()))
        );

        ServerPlayNetworking.registerGlobalReceiver(CombatSwingPayload.TYPE, (payload, context) ->
                context.server().execute(() -> CombatStyleHandler.executeStyleAttack(context.player(), null))
        );

        ServerPlayNetworking.registerGlobalReceiver(EmberQuickShotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> EmberRangerMechanics.handleQuickShot(context.player()))
        );

        ServerPlayNetworking.registerGlobalReceiver(EmberThermalShotPayload.TYPE, (payload, context) ->
                context.server().execute(() -> EmberRangerMechanics.handleThermalShot(context.player()))
        );

        ServerPlayNetworking.registerGlobalReceiver(EmberChargeStatePayload.TYPE, (payload, context) ->
                context.server().execute(() -> EmberRangerMechanics.handleChargeState(context.player(), payload.charging()))
        );

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            syncCombatState(handler.player);
            syncStormState(handler.player);
            syncEmberState(handler.player);
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            syncCombatState(newPlayer);
            syncStormState(newPlayer);
            syncEmberState(newPlayer);
        });

        EntityTrackingEvents.START_TRACKING.register((trackedEntity, watcher) -> {
            if (watcher.connection == null) {
                return;
            }
            if (trackedEntity instanceof ServerPlayer trackedPlayer) {
                RoninPlayerData data = ModAttachments.getRoninData(trackedPlayer);
                ServerPlayNetworking.send(watcher, SyncCombatStatePayload.fromData(trackedPlayer, data));
                StormJarlPlayerData stormData = ModAttachments.getStormData(trackedPlayer);
                ServerPlayNetworking.send(watcher, SyncStormStatePayload.fromData(trackedPlayer, stormData));
                EmberRangerPlayerData emberData = ModAttachments.getEmberData(trackedPlayer);
                ServerPlayNetworking.send(watcher, SyncEmberStatePayload.fromData(trackedPlayer, emberData));
            }
            if (trackedEntity instanceof LivingEntity living) {
                MobEffectInstance preyMark = living.getEffect(ModEffects.PREY_MARK);
                if (preyMark != null && preyMark.getDuration() > 0) {
                    ServerPlayNetworking.send(watcher, new SyncPreyMarkPayload(living.getId(), preyMark.getDuration()));
                }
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

    public static void syncEmberState(ServerPlayer player) {
        if (player == null || player.connection == null) {
            return;
        }
        EmberRangerPlayerData data = ModAttachments.getEmberData(player);
        SyncEmberStatePayload payload = SyncEmberStatePayload.fromData(player, data);
        ServerPlayNetworking.send(player, payload);
        for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
            if (watcher != player && watcher.connection != null) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }

    public static void syncPreyMark(LivingEntity target, int durationTicks) {
        if (target == null || target.level().isClientSide()) {
            return;
        }
        SyncPreyMarkPayload payload = new SyncPreyMarkPayload(target.getId(), Math.max(0, durationTicks));
        if (target instanceof ServerPlayer self && self.connection != null) {
            ServerPlayNetworking.send(self, payload);
        }
        for (ServerPlayer watcher : PlayerLookup.tracking(target)) {
            if (watcher != target && watcher.connection != null) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }

    public static void broadcastEmberVfx(ServerLevel level, SpawnEmberVfxPayload payload) {
        if (level == null || payload == null) {
            return;
        }
        Vec3 origin = new Vec3(payload.x(), payload.y(), payload.z());
        for (ServerPlayer watcher : PlayerLookup.around(level, origin, 64.0)) {
            if (watcher.connection != null) {
                ServerPlayNetworking.send(watcher, payload);
            }
        }
    }
}
