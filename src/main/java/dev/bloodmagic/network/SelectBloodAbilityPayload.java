package dev.bloodmagic.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record SelectBloodAbilityPayload(int mode) implements CustomPayload {
    public static final Id<SelectBloodAbilityPayload> ID =
            new Id<>(Identifier.of("bloodmagic", "select_blood_ability"));
    public static final PacketCodec<PacketByteBuf, SelectBloodAbilityPayload> CODEC =
            PacketCodec.tuple(PacketCodec.INTEGER, SelectBloodAbilityPayload::mode, SelectBloodAbilityPayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}