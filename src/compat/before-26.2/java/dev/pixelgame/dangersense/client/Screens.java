package dev.pixelgame.dangersense.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Up to 26.1 the game itself keeps the current screen. */
public final class Screens {
	private Screens() {
	}

	public static void open(Minecraft client, Screen screen) {
		client.setScreen(screen);
	}
}
