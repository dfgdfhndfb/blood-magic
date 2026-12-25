package dev.bloodmagic.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** One short, authoritative lash from the active pair of blood tentacles. */
public record BloodTentacleLashPayload(int chargeTicks) implements CustomPayload {
    public static final Id<BloodTentacleLashPayload> ID =
            new Id<>(Identifier.of("bloodmagic", "blood_tentacle_lash"));
    public static final PacketCodec<RegistryByteBuf, BloodTentacleLashPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, BloodTentacleLashPayload::chargeTicks, BloodTentacleLashPayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
