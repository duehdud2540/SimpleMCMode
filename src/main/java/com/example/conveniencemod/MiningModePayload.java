package com.example.conveniencemod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** The server toggles the held tool category; the client never supplies the mode. */
public record MiningModePayload(boolean shovel) implements CustomPacketPayload {
    public static final Type<MiningModePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ConvenienceMod.MODID, "mining_mode"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MiningModePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, MiningModePayload::shovel, MiningModePayload::new);

    @Override
    public Type<MiningModePayload> type() {
        return TYPE;
    }
}
