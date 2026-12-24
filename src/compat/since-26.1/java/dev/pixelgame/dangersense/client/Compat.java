package dev.pixelgame.dangersense.client;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/** What Minecraft 26.1 and later do differently from 1.21.11, see the same class in before-26.1. */
final class Compat {
	static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;

	private Compat() {
	}

	static KeyMapping registerKey(KeyMapping key) {
		return KeyMappingHelper.registerKeyMapping(key);
	}

	/** Shows a short message above the hotbar. */
	static void showMessage(LocalPlayer player, Component message) {
		player.sendOverlayMessage(message);
	}

	/** Calls {@link DangerRenderer} every frame, drawing before water and other translucent blocks. */
	// Since 26.2 END_EXTRACTION belongs to LevelExtractionEvents and is only an alias here, 26.1 has it only here.
	@SuppressWarnings("deprecation")
	static void registerRenderer() {
		LevelRenderEvents.END_EXTRACTION.register(context ->
				DangerRenderer.extract(context.level(), context.levelState().cameraRenderState.cullFrustum));
		// Handing the quads to the game instead of drawing them works on both backends and with improved transparency.
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
			if (DangerRenderer.hasEntries()) {
				Vec3 camera = context.levelState().cameraRenderState.pos;
				context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
						RenderTypes.entityTranslucentEmissive(DangerRenderer.FORCEFIELD_TEXTURE),
						(pose, buffer) -> DangerRenderer.draw(pose, buffer, camera));
			}
		});
	}
}
