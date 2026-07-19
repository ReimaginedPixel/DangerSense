package dev.pixelgame.dangersense.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pixelgame.dangersense.DangerSense;
import dev.pixelgame.dangersense.client.config.DangerSenseConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class DangerSenseClient implements ClientModInitializer {
	private static KeyMapping toggleKey;

	@Override
	public void onInitializeClient() {
		DangerSenseConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(DangerSense.MOD_ID, "main"));
		toggleKey = KeyBindingHelper.registerKeyBinding(
				new KeyMapping("key.dangersense.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (toggleKey.consumeClick()) {
				DangerSenseConfig config = DangerSenseConfig.get();
				config.enabled = !config.enabled;
				DangerSenseConfig.save();

				if (client.player != null) {
					client.player.displayClientMessage(
							Component.translatable(config.enabled ? "dangersense.toggle.on" : "dangersense.toggle.off"), true);
				}
			}

			DangerScanner.tick(client);
		});

		DangerRenderer.register();
	}
}
