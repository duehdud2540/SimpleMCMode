package com.example.conveniencemod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = ConvenienceMod.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = ConvenienceMod.MODID, value = Dist.CLIENT)
public class ConvenienceModClient {
    public ConvenienceModClient(ModContainer container, IEventBus modEventBus) {
        var screens = DependentDeferredRegister.createMenuScreens(ConvenienceMod.MODID);
        screens.registerScreen(ConvenienceMod.TROUGH_MENU, HopperScreen::new);
        screens.register(modEventBus);
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        ConvenienceMod.LOGGER.info("HELLO FROM CLIENT SETUP");
        ConvenienceMod.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }
}
