package dev.bloodmagic.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Starts or releases the short-range blood grasp. */
public record BloodGraspPayload(boolean grasp) implements CustomPayload {
    public static final Id<BloodGraspPayload> ID =
            new Id<>(Identifier.of("bloodmagic", "blood_grasp"));
    public static final PacketCodec<RegistryByteBuf, BloodGraspPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.BOOL, BloodGraspPayload::grasp, BloodGraspPayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
