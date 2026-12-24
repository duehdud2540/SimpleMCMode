package com.example.conveniencemod;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ConvenienceMod.MODID)
public final class ToolGameTests {
    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.<Consumer<GameTestHelper>>register(Registries.TEST_FUNCTION, helper -> {
            helper.register(id("offhand_plant"), ToolGameTests::offhandPlant);
            helper.register(id("survival_harvest"), h -> harvest(h, GameType.SURVIVAL));
            helper.register(id("creative_harvest"), h -> harvest(h, GameType.CREATIVE));
            helper.register(id("pickaxe_dirt"), h -> mineDirt(h, Items.DIAMOND_PICKAXE, false));
            helper.register(id("shovel_dirt"), h -> mineDirt(h, Items.DIAMOND_SHOVEL, false));
            helper.register(id("broken_tool_stops"), h -> mineDirt(h, Items.DIAMOND_SHOVEL, true));
            helper.register(id("slower_blocks_remain"), ToolGameTests::slowerBlocksRemain);
            helper.register(id("protected_harvest"), ToolGameTests::protectedHarvest);
            helper.register(id("young_crop_remains"), ToolGameTests::youngCropRemains);
            helper.register(id("offhand_plant_creative"), h -> plant(h, GameType.CREATIVE));
            helper.register(id("pickaxe_mode_toggle"), h -> miningModeToggle(h, Items.DIAMOND_PICKAXE));
            helper.register(id("shovel_mode_toggle"), h -> miningModeToggle(h, Items.DIAMOND_SHOVEL));
            helper.register(id("mode_preferences"), ToolGameTests::modePreferences);
            helper.register(id("unsupported_mode_toggle"), ToolGameTests::unsupportedModeToggle);
        });
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ConvenienceMod.MODID, path);
    }

    private static FakePlayer farmer(GameTestHelper helper, GameType mode) {
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "ToolTest"));
        player.gameMode.changeGameModeForPlayer(mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_HOE));
        BlockPos soil = helper.absolutePos(new BlockPos(3, 1, 3));
        player.setPos(soil.getX() + 0.5, soil.getY() + 1, soil.getZ() + 0.5);
        player.setXRot(90);
        player.setYRot(0);
        return player;
    }

    private static void offhandPlant(GameTestHelper helper) {
        plant(helper, GameType.SURVIVAL);
    }

    private static void plant(GameTestHelper helper, GameType mode) {
        BlockPos soil = new BlockPos(3, 1, 3);
        helper.setBlock(soil, Blocks.FARMLAND);
        helper.setBlock(soil.above(3), Blocks.GLOWSTONE);
        BlockPos next = mode == GameType.SURVIVAL ? soil.south() : soil.west();
        BlockPos end = mode == GameType.SURVIVAL ? soil.south(2) : soil.west(2);
        BlockPos side = mode == GameType.SURVIVAL ? soil.west() : soil.south();
        helper.setBlock(next, Blocks.FARMLAND);
        helper.setBlock(end, Blocks.FARMLAND);
        helper.setBlock(side, Blocks.FARMLAND);
        FakePlayer player = farmer(helper, mode);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.WHEAT_SEEDS, 5));
        helper.runAfterDelay(2, () -> {
            player.setYRot(mode == GameType.SURVIVAL ? 0 : 90);
            FarmActionPayload plant = new FarmActionPayload(mode == GameType.SURVIVAL ? 0 : 3, true);
            ToolActions.farm(player, plant);
            helper.assertBlockPresent(Blocks.WHEAT, soil.above());
            helper.assertTrue(player.getOffhandItem().getCount() == (mode == GameType.SURVIVAL ? 4 : 5), "Seed consumption must match game mode");
            helper.assertTrue(player.getMainHandItem().is(Items.DIAMOND_HOE), "Main-hand hoe must stay equipped");
            player.tickCount += 4;
            ToolActions.farm(player, plant);
            helper.assertBlockPresent(Blocks.WHEAT, next.above());
            player.tickCount += 4;
            ToolActions.farm(player, plant);
            helper.assertBlockPresent(Blocks.WHEAT, end.above());
            player.tickCount += 4;
            ToolActions.farm(player, plant);
            helper.assertBlockPresent(Blocks.AIR, side.above());
            helper.assertTrue(player.getOffhandItem().getCount() == (mode == GameType.SURVIVAL ? 2 : 5), "Only three seeds may be planted");
            helper.succeed();
        });
    }

    private static void harvest(GameTestHelper helper, GameType mode) {
        BlockPos soil = new BlockPos(3, 1, 3);
        helper.setBlock(soil, Blocks.FARMLAND);
        helper.setBlock(soil.above(3), Blocks.GLOWSTONE);
        helper.setBlock(soil.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        FakePlayer player = farmer(helper, mode);
        ToolActions.farm(player, new FarmActionPayload(0, false));
        helper.assertBlockPresent(Blocks.AIR, soil.above());
        helper.assertBlockPresent(Blocks.FARMLAND, soil);
        helper.assertItemEntityPresent(Items.WHEAT, soil.above(), 2);
        helper.succeed();
    }

    private static void mineDirt(GameTestHelper helper, Item toolItem, boolean nearlyBroken) {
        BlockPos center = new BlockPos(3, 1, 3);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) helper.setBlock(center.offset(x, 0, z), Blocks.DIRT);
        FakePlayer player = farmer(helper, GameType.SURVIVAL);
        ItemStack tool = new ItemStack(toolItem);
        if (nearlyBroken) tool.setDamageValue(tool.getMaxDamage() - 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        MiningMode.toggle(player, new MiningModePayload(toolItem == Items.DIAMOND_SHOVEL));
        player.gameMode.destroyBlock(helper.absolutePos(center));
        ToolActions.afterPlayerTick(new PlayerTickEvent.Post(player));
        helper.assertBlockPresent(Blocks.AIR, center);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x != 0 || z != 0) helper.assertBlockPresent(nearlyBroken ? Blocks.DIRT : Blocks.AIR, center.offset(x, 0, z));
        }
        helper.assertItemEntityCountIs(Items.DIRT, center, 3, nearlyBroken ? 1 : 9);
        helper.succeed();
    }

    private static void slowerBlocksRemain(GameTestHelper helper) {
        BlockPos center = new BlockPos(3, 1, 3);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) helper.setBlock(center.offset(x, 0, z), Blocks.STONE);
        helper.setBlock(center.east(), Blocks.IRON_ORE);
        helper.setBlock(center.west(), Blocks.DIRT); // Even low-hardness dirt is slower with this pickaxe.
        FakePlayer player = farmer(helper, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        MiningMode.toggle(player, new MiningModePayload(false));
        player.gameMode.destroyBlock(helper.absolutePos(center));
        ToolActions.afterPlayerTick(new PlayerTickEvent.Post(player));
        helper.assertBlockPresent(Blocks.AIR, center.north());
        helper.assertBlockPresent(Blocks.IRON_ORE, center.east());
        helper.assertBlockPresent(Blocks.DIRT, center.west());
        helper.succeed();
    }

    private static void protectedHarvest(GameTestHelper helper) {
        BlockPos soil = new BlockPos(3, 1, 3);
        helper.setBlock(soil, Blocks.FARMLAND);
        helper.setBlock(soil.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        FakePlayer player = farmer(helper, GameType.CREATIVE);
        Consumer<BreakBlockEvent> protection = event -> {
            if (event.getPlayer() == player) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(protection);
        try {
            ToolActions.farm(player, new FarmActionPayload(0, false));
            helper.assertBlockPresent(Blocks.WHEAT, soil.above());
            helper.assertItemEntityNotPresent(Items.WHEAT);
            helper.succeed();
        } finally {
            NeoForge.EVENT_BUS.unregister(protection);
        }
    }

    private static void youngCropRemains(GameTestHelper helper) {
        BlockPos soil = new BlockPos(3, 1, 3);
        helper.setBlock(soil, Blocks.FARMLAND);
        helper.setBlock(soil.above(), Blocks.WHEAT);
        ToolActions.farm(farmer(helper, GameType.SURVIVAL), new FarmActionPayload(0, false));
        helper.assertBlockPresent(Blocks.WHEAT, soil.above());
        helper.assertItemEntityNotPresent(Items.WHEAT);
        helper.succeed();
    }

    private static void miningModeToggle(GameTestHelper helper, Item toolItem) {
        FakePlayer player = farmer(helper, GameType.SURVIVAL);
        ItemStack tool = new ItemStack(toolItem);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        MiningModePayload request = new MiningModePayload(toolItem == Items.DIAMOND_SHOVEL);
        helper.assertFalse(MiningMode.isMultiple(player, tool), "Initial mode must be 1x1");
        BlockPos center = new BlockPos(3, 1, 3);
        for (int pass = 0; pass < 3; pass++) {
            if (pass > 0) MiningMode.toggle(player, request);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) helper.setBlock(center.offset(x, 0, z), Blocks.DIRT);
            player.gameMode.destroyBlock(helper.absolutePos(center));
            ToolActions.afterPlayerTick(new PlayerTickEvent.Post(player));
            helper.assertBlockPresent(Blocks.AIR, center);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) helper.assertBlockPresent(pass == 1 ? Blocks.AIR : Blocks.DIRT, center.offset(x, 0, z));
            }
        }
        helper.succeed();
    }

    private static void modePreferences(GameTestHelper helper) {
        FakePlayer player = farmer(helper, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        MiningMode.toggle(player, new MiningModePayload(false));
        helper.assertTrue(MiningMode.isMultiple(player, new ItemStack(Items.IRON_PICKAXE)), "Pickaxe material changes must keep the preference");
        helper.assertFalse(MiningMode.isMultiple(player, new ItemStack(Items.DIAMOND_SHOVEL)), "Shovel preference must be independent");
        FakePlayer other = farmer(helper, GameType.SURVIVAL);
        helper.assertFalse(MiningMode.isMultiple(other, new ItemStack(Items.DIAMOND_PICKAXE)), "Preferences must be per player");
        // NeoForge saves persistent data and copies PlayerPersisted across respawns.
        other.getPersistentData().merge(player.getPersistentData().copy());
        helper.assertTrue(MiningMode.isMultiple(other, new ItemStack(Items.DIAMOND_PICKAXE)), "Restored data must retain the pickaxe mode");
        helper.assertFalse(MiningMode.isMultiple(other, new ItemStack(Items.DIAMOND_SHOVEL)), "Restored data must retain independent defaults");
        helper.succeed();
    }

    private static void unsupportedModeToggle(GameTestHelper helper) {
        FakePlayer player = farmer(helper, GameType.SURVIVAL);
        MiningMode.toggle(player, new MiningModePayload(false)); // A hoe must not change either preference.
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        helper.assertFalse(MiningMode.isMultiple(player, pickaxe), "Hoe action must not toggle pickaxes");
        player.setItemInHand(InteractionHand.MAIN_HAND, pickaxe);
        MiningMode.toggle(player, new MiningModePayload(true)); // Stale packet after a hotbar switch.
        helper.assertFalse(MiningMode.isMultiple(player, pickaxe), "A mismatched held tool must reject the request");
        helper.succeed();
    }
}
