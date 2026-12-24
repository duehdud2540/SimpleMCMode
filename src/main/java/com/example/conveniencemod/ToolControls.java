package com.example.conveniencemod;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = ConvenienceMod.MODID, value = Dist.CLIENT)
public final class ToolControls {
    private static int harvestRadius;
    private static int plantCooldown;
    private static boolean harvestHeld;
    private static boolean rightMouseHeld;
    private static boolean modeToggleHeld;

    private static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return controlActive() && mc.player.getMainHandItem().is(ItemTags.HOES);
    }

    private static boolean controlActive() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.gui.screen() == null && !mc.isPaused() && mc.mouseHandler.isMouseGrabbed()
                && (InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
                || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL));
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent event) {
        if (!active()) return;
        event.setCanceled(true);
        int step = Integer.signum(event.getAccumulatedScrollY());
        if (step == 0) return;
        harvestRadius = Math.clamp(harvestRadius + step, 0, 3);
        int size = harvestRadius * 2 + 1;
        Minecraft.getInstance().player.sendOverlayMessage(Component.translatable("message.conveniencemod.farm_range", size, size));
    }

    @SubscribeEvent
    public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (event.isUseItem() && miningModeActive()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            // The physical right-button event already handles the default binding.
            // A press+release can both arrive before this queued interaction event.
            if (!usesRightMouse()) requestModeToggle();
            return;
        }
        if (!active() || (!event.isAttack() && !event.isUseItem())) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isAttack() && !harvestHeld) {
            harvestHeld = true;
            ClientPacketDistributor.sendToServer(new FarmActionPayload(harvestRadius, false));
        }
        if (event.isUseItem()) requestPlant();
    }

    @SubscribeEvent
    public static void mouseButton(InputEvent.MouseButton.Post event) {
        if (event.getButton() != InputConstants.MOUSE_BUTTON_RIGHT) return;
        rightMouseHeld = event.getAction() == InputConstants.PRESS;
        if (!rightMouseHeld) modeToggleHeld = false;
        if (rightMouseHeld && miningModeActive()) requestModeToggle();
        if (rightMouseHeld && active()) requestPlant();
    }

    private static boolean miningModeActive() {
        return controlActive() && MiningMode.supports(Minecraft.getInstance().player.getMainHandItem());
    }

    private static boolean usesRightMouse() {
        var key = Minecraft.getInstance().options.keyUse.getKey();
        return key.getType() == InputConstants.Type.MOUSE && key.getValue() == InputConstants.MOUSE_BUTTON_RIGHT;
    }

    private static void requestModeToggle() {
        if (modeToggleHeld) return;
        modeToggleHeld = true;
        ClientPacketDistributor.sendToServer(new MiningModePayload(
                Minecraft.getInstance().player.getMainHandItem().is(ItemTags.SHOVELS)));
    }

    private static void requestPlant() {
        if (plantCooldown > 0) return;
        ClientPacketDistributor.sendToServer(new FarmActionPayload(0, true));
        plantCooldown = 4;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() != null || !mc.mouseHandler.isMouseGrabbed()) rightMouseHeld = false;
        if (!active() || !mc.options.keyAttack.isDown()) harvestHeld = false;
        boolean useHeld = usesRightMouse() ? rightMouseHeld : mc.options.keyUse.isDown();
        if (!useHeld) modeToggleHeld = false;
        if (!active() || !useHeld) {
            plantCooldown = 0;
            return;
        }
        if (plantCooldown > 0) {
            plantCooldown--;
        }
        requestPlant();
    }
}
