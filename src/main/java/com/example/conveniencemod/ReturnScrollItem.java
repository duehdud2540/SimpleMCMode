package com.example.conveniencemod;

import java.util.Optional;
import java.util.Set;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ReturnScrollItem extends Item {
    public ReturnScrollItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(DataComponents.LODESTONE_TRACKER) || super.isFoil(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!context.getClickedBlockState().is(Blocks.LODESTONE)) {
            return InteractionResult.PASS;
        }

        if (context.getLevel() instanceof ServerLevel level) {
            BlockPos pos = context.getClickedPos();
            GlobalPos target = GlobalPos.of(level.dimension(), pos);
            context.getItemInHand().set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(target), true));
            level.playSound(null, pos, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS);
            if (context.getPlayer() != null) {
                context.getPlayer().sendOverlayMessage(Component.translatable("message.conveniencemod.return_scroll.bound"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }

        LodestoneTracker tracker = player.getItemInHand(hand).get(DataComponents.LODESTONE_TRACKER);
        if (tracker == null || tracker.target().isEmpty()) {
            return warn(player, "unbound");
        }
        GlobalPos target = tracker.target().get();
        if (!target.dimension().equals(server.dimension())) {
            return warn(player, "wrong_dimension");
        }

        BlockPos pos = target.pos();
        if (!server.isInWorldBounds(pos) || !server.getWorldBorder().isWithinBounds(pos)
                || !server.getBlockState(pos).is(Blocks.LODESTONE)) {
            return warn(player, "missing");
        }

        Vec3 destination = Vec3.atBottomCenterOf(pos.above());
        AABB bounds = player.getDimensions(Pose.STANDING).makeBoundingBox(destination);
        if (!server.isInWorldBounds(pos.above(2)) || !server.getWorldBorder().isWithinBounds(bounds)
                || !server.isEmptyBlock(pos.above()) || !server.isEmptyBlock(pos.above(2))
                || !server.noCollision(player, bounds)) {
            return warn(player, "blocked");
        }

        if (!player.teleportTo(server, destination.x, destination.y, destination.z, Set.of(),
                player.getYRot(), player.getXRot(), true)) {
            return InteractionResult.FAIL;
        }
        player.resetFallDistance();
        server.playSound(null, pos, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult warn(Player player, String reason) {
        player.sendOverlayMessage(Component.translatable("message.conveniencemod.return_scroll." + reason)
                .withStyle(ChatFormatting.RED));
        return InteractionResult.FAIL;
    }
}
