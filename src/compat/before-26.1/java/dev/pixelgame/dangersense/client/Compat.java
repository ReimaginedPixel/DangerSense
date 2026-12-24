package dev.pixelgame.dangersense.client;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;

/** What Minecraft 1.21.11 does differently from 26.1 and later, see the same class in since-26.1. */
final class Compat {
	static final int FULL_BRIGHT = LightTexture.FULL_BRIGHT;

	private Compat() {
	}

	static KeyMapping registerKey(KeyMapping key) {
		return KeyBindingHelper.registerKeyBinding(key);
	}

	/** Shows a short message above the hotbar. */
	static void showMessage(LocalPlayer player, Component message) {
		player.displayClientMessage(message, true);
	}

	/** Calls {@link DangerRenderer} every frame, drawing before water and other translucent blocks. */
	static void registerRenderer() {
		WorldRenderEvents.END_EXTRACTION.register(context -> DangerRenderer.extract(context.world(), context.frustum()));
		WorldRenderEvents.BEFORE_TRANSLUCENT.register(context -> {
			if (DangerRenderer.hasEntries()) {
				DangerRenderer.draw(context.matrices().last(),
						context.consumers().getBuffer(RenderTypes.entityTranslucentEmissive(DangerRenderer.FORCEFIELD_TEXTURE, false)),
						context.worldState().cameraRenderState.pos);
			}
		});
	}
}
