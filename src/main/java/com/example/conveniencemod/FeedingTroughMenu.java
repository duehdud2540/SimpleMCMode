package com.example.conveniencemod;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

final class FeedingTroughMenu extends HopperMenu {
    FeedingTroughMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(CONTAINER_SIZE));
    }

    FeedingTroughMenu(int id, Inventory inventory, Container trough) {
        super(id, inventory, trough);
    }

    @Override
    public MenuType<?> getType() {
        return ConvenienceMod.TROUGH_MENU.get();
    }

    @Override
    protected Slot addSlot(Slot slot) {
        if (slot.getSection() != Slot.Section.CONTAINER) {
            return super.addSlot(slot);
        }
        return super.addSlot(new Slot(slot.container, slot.getContainerSlot(), slot.x, slot.y, slot.getSection()) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return FeedingTroughBlockEntity.isFeed(stack);
            }

            @Override
            public int getMaxStackSize() {
                return FeedingTroughBlockEntity.STACK_LIMIT;
            }
        });
    }
}
