package dev.bloodmagic.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-authoritative combat feedback sent to the attacking player's camera. */
public record CombatImpactPayload(float intensity, int durationTicks, boolean executionZoom)
        implements CustomPayload {
    public static final Id<CombatImpactPayload> ID =
            new Id<>(Identifier.of("bloodmagic", "combat_impact"));
    public static final PacketCodec<RegistryByteBuf, CombatImpactPayload> CODEC = PacketCodec.tuple(
            PacketCodecs.FLOAT, CombatImpactPayload::intensity,
            PacketCodecs.VAR_INT, CombatImpactPayload::durationTicks,
            PacketCodecs.BOOL, CombatImpactPayload::executionZoom,
            CombatImpactPayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
