package dev.pixelgame.dangersense.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.pixelgame.dangersense.client.config.DangerSenseConfig;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws an animated, world-border style forcefield overlay on danger blocks.
 * Positions are gathered by {@link DangerScanner}; each frame the extraction
 * phase re-validates and frustum-culls them, and the draw phase emits quads
 * shaped like the block's actual outline box, fading with distance.
 */
public final class DangerRenderer {
	private static final Identifier FORCEFIELD_TEXTURE = Identifier.withDefaultNamespace("textures/misc/forcefield.png");

	/** Texture tiles per block, matching the vanilla world border density. */
	private static final float TEX_SCALE = 0.5f;
	/** How far faces float above the block surface, to avoid z-fighting. */
	private static final float INFLATE = 0.01f;
	/** Milliseconds per animation cycle at speed 1.0, same as the world border. */
	private static final double ANIM_PERIOD_MS = 3000.0;
	/** Fraction of the scan radius over which highlights fade out, and its floor in blocks. */
	private static final double FADE_BAND_FRACTION = 0.25;
	private static final double FADE_BAND_MIN = 3.0;

	private static final int RED = 255;
	private static final int GREEN = 45;
	private static final int BLUE = 45;

	private static List<DangerScanner.Entry> frameEntries = List.of();

	private DangerRenderer() {
	}

	public static void register() {
		WorldRenderEvents.END_EXTRACTION.register(DangerRenderer::extract);
		WorldRenderEvents.BEFORE_TRANSLUCENT.register(DangerRenderer::draw);
	}

	private static void extract(WorldExtractionContext context) {
		List<DangerScanner.Entry> all = DangerScanner.entries();

		if (all.isEmpty()) {
			frameEntries = List.of();
			return;
		}

		ClientLevel level = context.world();
		Frustum frustum = context.frustum();
		List<DangerScanner.Entry> visible = new ArrayList<>();

		for (DangerScanner.Entry entry : all) {
			// Re-check the block every frame so a broken or replaced block
			// loses its highlight immediately instead of on the next scan.
			if (DangerType.classify(level.getBlockState(entry.pos())) != entry.type()) {
				continue;
			}

			if (frustum.isVisible(entry.box().move(entry.pos()).inflate(INFLATE))) {
				visible.add(entry);
			}
		}

		frameEntries = visible;
	}

	private static void draw(WorldRenderContext context) {
		List<DangerScanner.Entry> entries = frameEntries;

		if (entries.isEmpty()) {
			return;
		}

		DangerSenseConfig config = DangerSenseConfig.get();
		Vec3 camera = context.worldState().cameraRenderState.pos;
		PoseStack poseStack = context.matrices();
		VertexConsumer buffer = context.consumers().getBuffer(RenderTypes.entityTranslucentEmissive(FORCEFIELD_TEXTURE, false));

		int baseAlpha = (int) (Mth.clamp(config.opacity, 0.1f, 1.0f) * 255.0f);
		double cycles = Util.getMillis() * config.animationSpeed / ANIM_PERIOD_MS;
		float anim = (float) (cycles - Math.floor(cycles));

		double radius = config.scanRadius;
		double fadeBand = Math.max(FADE_BAND_MIN, radius * FADE_BAND_FRACTION);

		for (DangerScanner.Entry entry : entries) {
			BlockPos pos = entry.pos();
			AABB box = entry.box();

			double distance = camera.distanceTo(new Vec3(
					pos.getX() + (box.minX + box.maxX) * 0.5,
					pos.getY() + (box.minY + box.maxY) * 0.5,
					pos.getZ() + (box.minZ + box.maxZ) * 0.5));
			double fade = Mth.clamp((radius - distance) / fadeBand, 0.0, 1.0);
			int alpha = (int) (baseAlpha * fade);

			if (alpha < 4) {
				continue;
			}

			poseStack.pushPose();
			poseStack.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
			PoseStack.Pose pose = poseStack.last();

			for (Direction direction : Direction.values()) {
				if ((entry.faceMask() & 1 << direction.ordinal()) != 0) {
					emitFace(buffer, pose, direction, entry, anim, alpha);
				}
			}

			poseStack.popPose();
		}
	}

	/**
	 * Emits one inflated face of the entry's outline box. UVs are anchored to
	 * world coordinates (modulo the 2-block texture period) so the pattern is
	 * seamless across neighboring blocks and scrolls diagonally like the world
	 * border.
	 */
	private static void emitFace(VertexConsumer buffer, PoseStack.Pose pose, Direction direction, DangerScanner.Entry entry, float anim, int alpha) {
		BlockPos pos = entry.pos();
		AABB box = entry.box();

		float x0 = (float) box.minX - INFLATE;
		float x1 = (float) box.maxX + INFLATE;
		float y0 = (float) box.minY - INFLATE;
		float y1 = (float) box.maxY + INFLATE;
		float z0 = (float) box.minZ - INFLATE;
		float z1 = (float) box.maxZ + INFLATE;

		float ux0 = uv(pos.getX(), x0, anim);
		float ux1 = uv(pos.getX(), x1, anim);
		float uz0 = uv(pos.getZ(), z0, anim);
		float uz1 = uv(pos.getZ(), z1, anim);
		float vy0 = uv(pos.getY(), y0, anim);
		float vy1 = uv(pos.getY(), y1, anim);
		float vz0 = uv(pos.getZ(), z0, anim);
		float vz1 = uv(pos.getZ(), z1, anim);

		switch (direction) {
			case DOWN -> {
				vertex(buffer, pose, x0, y0, z0, ux0, vz0, direction, alpha);
				vertex(buffer, pose, x1, y0, z0, ux1, vz0, direction, alpha);
				vertex(buffer, pose, x1, y0, z1, ux1, vz1, direction, alpha);
				vertex(buffer, pose, x0, y0, z1, ux0, vz1, direction, alpha);
			}
			case UP -> {
				vertex(buffer, pose, x0, y1, z0, ux0, vz0, direction, alpha);
				vertex(buffer, pose, x0, y1, z1, ux0, vz1, direction, alpha);
				vertex(buffer, pose, x1, y1, z1, ux1, vz1, direction, alpha);
				vertex(buffer, pose, x1, y1, z0, ux1, vz0, direction, alpha);
			}
			case NORTH -> {
				vertex(buffer, pose, x0, y0, z0, ux0, vy0, direction, alpha);
				vertex(buffer, pose, x1, y0, z0, ux1, vy0, direction, alpha);
				vertex(buffer, pose, x1, y1, z0, ux1, vy1, direction, alpha);
				vertex(buffer, pose, x0, y1, z0, ux0, vy1, direction, alpha);
			}
			case SOUTH -> {
				vertex(buffer, pose, x0, y0, z1, ux0, vy0, direction, alpha);
				vertex(buffer, pose, x0, y1, z1, ux0, vy1, direction, alpha);
				vertex(buffer, pose, x1, y1, z1, ux1, vy1, direction, alpha);
				vertex(buffer, pose, x1, y0, z1, ux1, vy0, direction, alpha);
			}
			case WEST -> {
				vertex(buffer, pose, x0, y0, z0, uz0, vy0, direction, alpha);
				vertex(buffer, pose, x0, y1, z0, uz0, vy1, direction, alpha);
				vertex(buffer, pose, x0, y1, z1, uz1, vy1, direction, alpha);
				vertex(buffer, pose, x0, y0, z1, uz1, vy0, direction, alpha);
			}
			case EAST -> {
				vertex(buffer, pose, x1, y0, z0, uz0, vy0, direction, alpha);
				vertex(buffer, pose, x1, y0, z1, uz1, vy0, direction, alpha);
				vertex(buffer, pose, x1, y1, z1, uz1, vy1, direction, alpha);
				vertex(buffer, pose, x1, y1, z0, uz0, vy1, direction, alpha);
			}
		}
	}

	private static float uv(int blockCoord, float local, float anim) {
		return (Math.floorMod(blockCoord, 2) + local) * TEX_SCALE + anim;
	}

	private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, Direction normal, int alpha) {
		buffer.addVertex(pose, x, y, z)
				.setColor(RED, GREEN, BLUE, alpha)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(LightTexture.FULL_BRIGHT)
				.setNormal(normal.getStepX(), normal.getStepY(), normal.getStepZ());
	}
}
