package com.elementalregalia.set.ember;

import com.elementalregalia.ElementalRegalia;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * S2C payload dispatching 3D Ember Ranger VFX events:
 * - {@link #TYPE_FLARE_BURST}: Signal Flare smoke & ember ring explosion on impact / airburst.
 * - {@link #TYPE_MARK_DETONATION}: Prey Mark 3.0-block AoE fiery detonation ring & sparks.
 * - {@link #TYPE_MARK_SPREAD}: Arcing ember ribbon trail from a slain marked target to the newly marked prey.
 */
public record SpawnEmberVfxPayload(
        int effectType,
        double x,
        double y,
        double z,
        double targetX,
        double targetY,
        double targetZ,
        float radius
) implements CustomPacketPayload {
    public static final int TYPE_FLARE_BURST = 0;
    public static final int TYPE_MARK_DETONATION = 1;
    public static final int TYPE_MARK_SPREAD = 2;

    public static final CustomPacketPayload.Type<SpawnEmberVfxPayload> TYPE =
            new CustomPacketPayload.Type<>(ElementalRegalia.id("spawn_ember_vfx"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SpawnEmberVfxPayload> STREAM_CODEC =
            StreamCodec.of(SpawnEmberVfxPayload::encode, SpawnEmberVfxPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, SpawnEmberVfxPayload payload) {
        buf.writeVarInt(payload.effectType);
        buf.writeDouble(payload.x);
        buf.writeDouble(payload.y);
        buf.writeDouble(payload.z);
        buf.writeDouble(payload.targetX);
        buf.writeDouble(payload.targetY);
        buf.writeDouble(payload.targetZ);
        buf.writeFloat(payload.radius);
    }

    private static SpawnEmberVfxPayload decode(RegistryFriendlyByteBuf buf) {
        return new SpawnEmberVfxPayload(
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat()
        );
    }

    public static SpawnEmberVfxPayload flareBurst(Vec3 center, float radius) {
        return new SpawnEmberVfxPayload(
                TYPE_FLARE_BURST,
                center.x, center.y, center.z,
                center.x, center.y, center.z,
                radius
        );
    }

    public static SpawnEmberVfxPayload markDetonation(Vec3 center, float radius) {
        return new SpawnEmberVfxPayload(
                TYPE_MARK_DETONATION,
                center.x, center.y, center.z,
                center.x, center.y, center.z,
                radius
        );
    }

    public static SpawnEmberVfxPayload markSpread(Vec3 from, Vec3 to) {
        return new SpawnEmberVfxPayload(
                TYPE_MARK_SPREAD,
                from.x, from.y, from.z,
                to.x, to.y, to.z,
                1.0F
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
