package dev.bloodmagic.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Server-authoritative grapple target and tendon load for the owning player's visuals. */
public record BloodGrappleVisualPayload(int targetEntityId, float tension) implements CustomPayload {
    public static final Id<BloodGrappleVisualPayload> ID =
            new Id<>(Identifier.of("bloodmagic", "blood_grapple_visual"));
    public static final PacketCodec<RegistryByteBuf, BloodGrappleVisualPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, BloodGrappleVisualPayload::targetEntityId,
                    PacketCodecs.FLOAT, BloodGrappleVisualPayload::tension,
                    BloodGrappleVisualPayload::new);

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
