package com.example.conveniencemod;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Mule;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.nautilus.ZombieNautilus;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

final class TroughFeeding {
    static boolean canEat(Animal animal) {
        if (animal.isBaby() || animal.getAge() != 0 || !animal.canFallInLove()) {
            return false;
        }
        if (animal instanceof Mule || animal instanceof SkeletonHorse || animal instanceof ZombieNautilus) {
            return false;
        }
        if (animal instanceof TamableAnimal pet && (!pet.isTame() || pet.isOrderedToSit())) {
            return false;
        }
        return !(animal instanceof AbstractHorse horse) || horse.isTamed();
    }

    static boolean tryFeed(ServerLevel level, Animal animal, ItemStack food) {
        if (animal instanceof AbstractHorse horse) {
            return horse.fedFood(FakePlayerFactory.getMinecraft(level), food.copyWithCount(1)).consumesAction();
        }
        animal.setInLove(null);
        animal.gameEvent(GameEvent.EAT);
        return true;
    }
}
