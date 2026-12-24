package com.example.conveniencemod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = ConvenienceMod.MODID)
public final class ToolActions {
    private record PendingMine(BreakBlockEvent event, ServerLevel level, ItemStack tool,
                               Direction.Axis axis, float progress) {}

    private static final Map<ServerPlayer, List<PendingMine>> PENDING = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_FARM_TICK = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> LAST_HINT_TICK = new WeakHashMap<>();
    private static boolean expanding;

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(FarmActionPayload.TYPE, FarmActionPayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) farm(player, payload);
                });
        event.registrar("1").playToServer(MiningModePayload.TYPE, MiningModePayload.CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) MiningMode.toggle(player, payload);
                });
    }

    @SubscribeEvent
    public static void beforeBreak(BreakBlockEvent event) {
        if (expanding || event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player)
                || player.isShiftKeyDown() || player.isSpectator()) return;
        ItemStack tool = player.getMainHandItem();
        BlockPos pos = event.getPos();
        BlockState state = event.getState();
        if (!MiningMode.isMultiple(player, tool) || !eligible(player, pos, state)) return;
        HitResult target = player.pick(player.blockInteractionRange(), 1.0F, false);
        if (!(target instanceof BlockHitResult hit) || target.getType() != HitResult.Type.BLOCK
                || !hit.getBlockPos().equals(pos)) return;
        float progress = state.getDestroyProgress(player, player.level(), pos);
        if (!(progress > 0)) return;
        PENDING.computeIfAbsent(player, ignored -> new ArrayList<>()).add(
                new PendingMine(event, player.level(), tool, hit.getDirection().getAxis(), progress));
    }

    @SubscribeEvent
    public static void afterPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        List<PendingMine> pending = PENDING.remove(player);
        if (pending == null || !player.isAlive()) return;
        expanding = true;
        try {
            for (PendingMine mine : pending) {
                BlockPos center = mine.event().getPos();
                // Wait for the original break to finish, including later protection listeners.
                if (mine.event().isCanceled() || mine.level() != player.level()
                        || !MiningMode.isMultiple(player, mine.tool())
                        || player.level().getBlockState(center).is(mine.event().getState().getBlock())) continue;
                for (BlockPos pos : square(center, mine.axis(), 1)) {
                    if (player.getMainHandItem() != mine.tool() || mine.tool().isEmpty()) break;
                    if (pos.equals(center) || !player.level().hasChunkAt(pos)) continue;
                    BlockState state = player.level().getBlockState(pos);
                    if (!eligible(player, pos, state)) continue;
                    // Larger progress means less time to break, including tool and player effects.
                    if (!atLeastAsFast(mine.progress(), state.getDestroyProgress(player, player.level(), pos))) continue;
                    player.gameMode.destroyBlock(pos);
                }
            }
        } finally {
            expanding = false;
        }
    }

    private static boolean eligible(ServerPlayer player, BlockPos pos, BlockState state) {
        return !state.isAir() && !state.hasBlockEntity()
                && state.getDestroySpeed(player.level(), pos) >= 0
                && state.canHarvestBlock(player.level(), pos, player)
                && player.level().mayInteract(player, pos)
                && player.level().getWorldBorder().isWithinBounds(pos);
    }

    static boolean atLeastAsFast(float targetProgress, float candidateProgress) {
        return targetProgress > 0 && candidateProgress >= targetProgress;
    }

    static List<BlockPos> square(BlockPos center, Direction.Axis axis, int radius) {
        if (radius < 0 || radius > 3) throw new IllegalArgumentException("Radius must be 0..3");
        List<BlockPos> positions = new ArrayList<>();
        for (int a = -radius; a <= radius; a++) {
            for (int b = -radius; b <= radius; b++) {
                positions.add(switch (axis) {
                    case X -> center.offset(0, a, b);
                    case Y -> center.offset(a, 0, b);
                    case Z -> center.offset(a, b, 0);
                });
            }
        }
        positions.sort(Comparator.comparingDouble(center::distSqr));
        return positions;
    }

    static void farm(ServerPlayer player, FarmActionPayload action) {
        if (action.radius() < 0 || action.radius() > 3 || !player.isAlive() || player.isSpectator()
                || !player.mayBuild() || !player.getMainHandItem().is(ItemTags.HOES)) return;
        Integer last = LAST_FARM_TICK.get(player);
        if (last != null && player.tickCount - last < 4) return;
        LAST_FARM_TICK.put(player, player.tickCount);
        HitResult target = player.pick(player.blockInteractionRange(), 1.0F, false);
        if (!(target instanceof BlockHitResult hit) || target.getType() != HitResult.Type.BLOCK) {
            if (action.plant()) hint(player, "aim_soil");
            return;
        }
        BlockPos center = hit.getBlockPos();
        ServerLevel level = player.level();
        BlockState state = level.getBlockState(center);
        if (action.plant()) {
            if (isPlant(state)) center = center.below();
            plant(player, center);
        } else {
            if (state.is(Blocks.FARMLAND) || state.is(Blocks.SOUL_SAND)) center = center.above();
            harvest(player, center, action.radius());
        }
    }

    private static boolean isPlant(BlockState state) {
        return state.getBlock() instanceof CropBlock || state.getBlock() instanceof StemBlock
                || state.getBlock() instanceof NetherWartBlock;
    }

    private static boolean accessible(ServerPlayer player, BlockPos pos) {
        return player.level().hasChunkAt(pos) && player.level().getWorldBorder().isWithinBounds(pos)
                && player.level().mayInteract(player, pos);
    }

    private static void plant(ServerPlayer player, BlockPos center) {
        ItemStack seeds = player.getOffhandItem();
        if (seeds.isEmpty() || !(seeds.getItem() instanceof BlockItem item) || !isPlant(item.getBlock().defaultBlockState())) {
            hint(player, "offhand_seeds");
            return;
        }
        BlockState targetSoil = player.level().getBlockState(center);
        if (!targetSoil.is(Blocks.FARMLAND) && !targetSoil.is(Blocks.SOUL_SAND)) {
            hint(player, "prepare_soil");
            return;
        }
        Direction forward = player.getDirection();
        for (BlockPos soil = center; accessible(player, soil) && accessible(player, soil.above()); soil = soil.relative(forward)) {
            if (!player.level().getBlockState(soil).is(targetSoil.getBlock())) break;
            BlockState above = player.level().getBlockState(soil.above());
            if (isPlant(above)) continue;
            if (!above.isAir()) break;
            // Check before useOn: edible planting items must not start being eaten
            // as a fallback when the soil/light does not permit placement.
            if (!item.getBlock().defaultBlockState().canSurvive(player.level(), soil.above())) break;

            BlockHitResult placement = new BlockHitResult(Vec3.atBottomCenterOf(soil.above()), Direction.UP, soil, false);
            player.gameMode.useItemOn(player, player.level(), seeds, InteractionHand.OFF_HAND, placement);
            if (player.level().getBlockState(soil.above()).is(item.getBlock())) {
                player.swing(InteractionHand.OFF_HAND, SwingAnimation.DEFAULT, true);
                return;
            }
            hint(player, "plant_blocked");
            return;
        }
        hint(player, "no_plant_space");
    }

    private static void hint(ServerPlayer player, String key) {
        Integer last = LAST_HINT_TICK.get(player);
        if (last != null && player.tickCount - last < 20) return;
        LAST_HINT_TICK.put(player, player.tickCount);
        player.sendOverlayMessage(Component.translatable("message.conveniencemod." + key));
    }

    private static void harvest(ServerPlayer player, BlockPos center, int radius) {
        ItemStack hoe = player.getMainHandItem();
        for (BlockPos pos : square(center, Direction.Axis.Y, radius)) {
            if (hoe.isEmpty() || player.getMainHandItem() != hoe) break;
            if (!accessible(player, pos)) continue;
            BlockState state = player.level().getBlockState(pos);
            boolean mature = state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)
                    || state.getBlock() instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) == 3;
            if (!mature || state.hasBlockEntity()) continue;
            ItemStack harvestTool = hoe.copy();
            if (player.gameMode.destroyBlock(pos) && !player.level().getBlockState(pos).equals(state)) {
                // Ctrl-harvest is a harvesting action even in creative. The normal
                // destroyBlock path deliberately omits drops in that mode.
                if (player.preventsBlockDrops()) {
                    Block.dropResources(state, player.level(), pos, null, player, harvestTool);
                }
                // Vanilla crops have zero hardness and normally do not wear tools.
                if (state.getDestroySpeed(player.level(), pos) == 0) {
                    hoe.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
                }
            }
        }
        player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
    }
}
