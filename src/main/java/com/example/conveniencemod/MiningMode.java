package com.example.conveniencemod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Per-player preferences, separately saved for pickaxes and shovels. */
final class MiningMode {
    private static final String SETTINGS = ConvenienceMod.MODID + ":mining_modes";

    static boolean supports(ItemStack tool) {
        return tool.is(ItemTags.PICKAXES) || tool.is(ItemTags.SHOVELS);
    }

    static boolean isMultiple(Player player, ItemStack tool) {
        if (!supports(tool)) return false;
        return player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG)
                .getCompoundOrEmpty(SETTINGS).getBooleanOr(key(tool), false);
    }

    static void toggle(ServerPlayer player, MiningModePayload request) {
        ItemStack tool = player.getMainHandItem();
        if (!player.isAlive() || player.isSpectator() || !supports(tool)
                || request.shovel() != tool.is(ItemTags.SHOVELS)) return;
        boolean multiple = !isMultiple(player, tool);
        CompoundTag persisted = player.getPersistentData().getCompoundOrEmpty(Player.PERSISTED_NBT_TAG);
        CompoundTag settings = persisted.getCompoundOrEmpty(SETTINGS);
        settings.putBoolean(key(tool), multiple);
        persisted.put(SETTINGS, settings);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
        player.sendOverlayMessage(Component.translatable("message.conveniencemod.mining_mode",
                Component.translatable("message.conveniencemod.tool_" + key(tool)),
                Component.translatable("message.conveniencemod.mode_" + (multiple ? "multiple" : "single"))));
    }

    private static String key(ItemStack tool) {
        return tool.is(ItemTags.SHOVELS) ? "shovel" : "pickaxe";
    }
}
