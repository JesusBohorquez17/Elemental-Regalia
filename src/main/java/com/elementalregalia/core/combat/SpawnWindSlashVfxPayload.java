package com.elementalregalia.core.combat;

import com.elementalregalia.ElementalRegalia;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.UUID;

/**
 * Lightweight S2C payload broadcasting a directional weapon slash VFX arc and combo step metadata.
 * In Milestone 3B renders oriented directional arc particles (SWEEP_ATTACK + cyan wind dust)
 * and drives client procedural slash animations; in Milestone 4 also drives {@code wind_slash_arc}.
 */
public record SpawnWindSlashVfxPayload(
        UUID attackerId,
        int stepIndex,
        double x,
        double y,
        double z,
        float yaw,
        float pitch,
        int hitShapeOrdinal,
        float sweepAngleDegrees,
        float vfxRollDegrees,
        boolean batto
) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SpawnWindSlashVfxPayload> TYPE =
            new CustomPacketPayload.Type<>(ElementalRegalia.id("spawn_wind_slash_vfx"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SpawnWindSlashVfxPayload> STREAM_CODEC =
            StreamCodec.of(SpawnWindSlashVfxPayload::encode, SpawnWindSlashVfxPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buf, SpawnWindSlashVfxPayload payload) {
        buf.writeUUID(payload.attackerId);
        buf.writeVarInt(payload.stepIndex);
        buf.writeDouble(payload.x);
        buf.writeDouble(payload.y);
        buf.writeDouble(payload.z);
        buf.writeFloat(payload.yaw);
        buf.writeFloat(payload.pitch);
        buf.writeVarInt(payload.hitShapeOrdinal);
        buf.writeFloat(payload.sweepAngleDegrees);
        buf.writeFloat(payload.vfxRollDegrees);
        buf.writeBoolean(payload.batto);
    }

    private static SpawnWindSlashVfxPayload decode(RegistryFriendlyByteBuf buf) {
        return new SpawnWindSlashVfxPayload(
                buf.readUUID(),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readVarInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readBoolean()
        );
    }

    public AttackStep.HitShape hitShape() {
        AttackStep.HitShape[] values = AttackStep.HitShape.values();
        int idx = Math.max(0, Math.min(values.length - 1, hitShapeOrdinal));
        return values[idx];
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
