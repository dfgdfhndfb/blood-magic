package dev.bloodmagic.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-authoritative visual state for the player's transformed arms. */
public record BloodTentacleStatePayload(boolean active) implements CustomPayload {
    public static final Id<BloodTentacleStatePayload> ID =
            new Id<>(Identifier.of("bloodmagic", "blood_tentacle_state"));
    public static final PacketCodec<RegistryByteBuf, BloodTentacleStatePayload> CODEC =
            PacketCodec.tuple(PacketCodecs.BOOL, BloodTentacleStatePayload::active, BloodTentacleStatePayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
