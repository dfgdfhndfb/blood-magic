package dev.bloodmagic.network;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Client reports the charge duration; the server performs the actual cast. */
public record CastBloodAbilityPayload(int chargeTicks) implements CustomPayload {
    public static final Id<CastBloodAbilityPayload> ID =
            new Id<>(Identifier.of("bloodmagic", "cast_blood_ability"));
    public static final PacketCodec<RegistryByteBuf, CastBloodAbilityPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, CastBloodAbilityPayload::chargeTicks, CastBloodAbilityPayload::new);
    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
