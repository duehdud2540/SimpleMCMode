package com.example.conveniencemod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

final class FeedingTroughBlockEntity extends BaseContainerBlockEntity {
    static final int STACK_LIMIT = 64;
    private static final TagKey<Item> FEED = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(ConvenienceMod.MODID, "trough_food"));
    private NonNullList<ItemStack> items = NonNullList.withSize(HopperMenu.CONTAINER_SIZE, ItemStack.EMPTY);

    FeedingTroughBlockEntity(BlockPos pos, BlockState state) {
        super(ConvenienceMod.TROUGH_ENTITY.get(), pos, state);
    }

    static boolean isFeed(ItemStack stack) {
        return !stack.isEmpty() && stack.is(FEED);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return isFeed(stack);
    }

    @Override
    public int getContainerSize() {
        return items.size();
    }

    @Override
    public int getMaxStackSize() {
        return STACK_LIMIT;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new FeedingTroughMenu(id, inventory, this);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items);
    }

    @Override
    public void clearContent() {
        super.clearContent();
        setChanged();
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (!(level instanceof ServerLevel server) || isRemoved() || server.getBlockEntity(worldPosition) != this) {
            return;
        }

        // Show the first item immediately, then raise the surface for each full stack.
        double stacks = 0;
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                stacks += (double) stack.getCount() / getMaxStackSize(stack);
            }
        }
        int fill = stacks == 0 ? 0 : 1 + (int) Math.min(getContainerSize(), stacks);
        BlockState state = getBlockState();
        if (state.getValue(FeedingTroughBlock.FILL) != fill) {
            server.setBlock(worldPosition, state.setValue(FeedingTroughBlock.FILL, fill), Block.UPDATE_CLIENTS);
        }
    }

    static void tick(Level level, BlockPos pos, BlockState state, FeedingTroughBlockEntity trough) {
        if ((level.getGameTime() + pos.hashCode()) % 20 != 0 || trough.isEmpty()) {
            return;
        }
        ServerLevel server = (ServerLevel) level;
        AABB area = new AABB(pos).inflate(4, 1, 4);
        for (Animal animal : server.getEntitiesOfClass(Animal.class, area,
                candidate -> candidate.isAlive() && area.contains(candidate.position()))) {
            trough.feed(server, animal);
            if (trough.isEmpty()) {
                break;
            }
        }
    }

    private void feed(ServerLevel server, Animal animal) {
        if (!TroughFeeding.canEat(animal)) {
            return;
        }
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack food = items.get(slot);
            if (isFeed(food) && animal.isFood(food) && TroughFeeding.tryFeed(server, animal, food)) {
                ItemStack consumed = removeItem(slot, 1);
                if (consumed.getItem() instanceof MobBucketItem) {
                    Block.popResource(server, worldPosition.above(), new ItemStack(Items.WATER_BUCKET));
                } else if (consumed.is(Items.RABBIT_STEW)) {
                    Block.popResource(server, worldPosition.above(), new ItemStack(Items.BOWL));
                }
                return;
            }
        }
    }
}
