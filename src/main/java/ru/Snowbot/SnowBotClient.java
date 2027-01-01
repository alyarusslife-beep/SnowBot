package ru.snowbot;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public final class SnowBotClient implements ClientModInitializer {
    public static final String MOD_ID = "snowbot";

    private static KeyMapping menuKey;
    private static KeyMapping workKey;

    @Override
    public void onInitializeClient() {
        SnowBotConfig.load();

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.snowbot.menu",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F,
                KeyMapping.Category.MISC
        ));

        workKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.snowbot.toggle",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                KeyMapping.Category.MISC
        ));

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> SalaryTracker.accept(message.getString()));
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) -> SalaryTracker.accept(message.getString()));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.screen instanceof SnowBotScreen) {
                    client.setScreen(null);
                } else if (client.screen == null) {
                    client.setScreen(new SnowBotScreen());
                }
            }

            while (workKey.consumeClick()) {
                BotController.toggle();
                if (!BotController.isEnabled()) {
                    MiningController.reset(client);
                    DeliveryController.reset(client);
                }
            }

            if (BotController.isEnabled() && client.screen == null) {
                SalaryTracker.pollScoreboard(client);
                if (DeliveryController.isDelivering() || SalaryTracker.isOverLimit()) {
                    DeliveryController.tick(client);
                } else {
                    DeliveryController.tick(client);
                    if (!DeliveryController.isDelivering()) MiningController.tick(client);
                }
            } else if (!BotController.isEnabled()) {
                MiningController.reset(client);
                DeliveryController.reset(client);
            } else {
                // Opening a menu pauses movement/mining without discarding the
                // delivery state; closing it resumes the same state machine.
                MiningController.reset(client);
                PathNavigator.stop(client);
            }
        });
    }

    public static KeyMapping getMenuKey() {
        return menuKey;
    }

    public static void applyMenuKey(int keyCode) {
        if (menuKey == null) return;
        menuKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(keyCode));
        Minecraft.getInstance().options.save();
    }

    public static KeyMapping getWorkKey() {
        return workKey;
    }

    public static void applyWorkKey(int keyCode) {
        if (workKey == null) return;
        workKey.setKey(InputConstants.Type.KEYSYM.getOrCreate(keyCode));
        Minecraft.getInstance().options.save();
    }
}
