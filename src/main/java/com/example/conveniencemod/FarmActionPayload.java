package com.example.conveniencemod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Only intent is sent; the server determines the target and validates the tool. */
public record FarmActionPayload(int radius, boolean plant) implements CustomPacketPayload {
    public static final Type<FarmActionPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ConvenienceMod.MODID, "farm_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FarmActionPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, FarmActionPayload::radius,
            ByteBufCodecs.BOOL, FarmActionPayload::plant, FarmActionPayload::new);

    @Override
    public Type<FarmActionPayload> type() {
        return TYPE;
    }
}
