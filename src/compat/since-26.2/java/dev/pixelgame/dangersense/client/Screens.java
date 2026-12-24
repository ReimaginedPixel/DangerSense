package dev.pixelgame.dangersense.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Since 26.2 the current screen belongs to the Gui class. */
public final class Screens {
	private Screens() {
	}

	public static void open(Minecraft client, Screen screen) {
		client.gui.setScreen(screen);
	}
}
