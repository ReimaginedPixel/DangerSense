package dev.pixelgame.dangersense.client;

import dev.pixelgame.dangersense.client.config.DangerSenseConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Periodically scans the blocks around the player for dangers. Runs on the
 * client tick thread; the result list is swapped out atomically for the renderer.
 */
public final class DangerScanner {
	private static final int SCAN_INTERVAL_TICKS = 10;
	private static final int MAX_RESULTS = 4096;
	private static final AABB FULL_CUBE = new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0);
	private static final double TOUCH_EPSILON = 1.0e-4;

	/** One highlighted block; {@code box} is the block's outline bounds in local 0..1 space. */
	public record Entry(BlockPos pos, DangerType type, int faceMask, AABB box) {
	}

	private record Scanned(DangerType type, AABB box) {
	}

	private static volatile List<Entry> entries = List.of();
	private static int tickCounter;

	private DangerScanner() {
	}

	public static List<Entry> entries() {
		return entries;
	}

	public static void tick(Minecraft client) {
		DangerSenseConfig config = DangerSenseConfig.get();

		if (!config.enabled || client.level == null || client.player == null) {
			if (!entries.isEmpty()) {
				entries = List.of();
			}

			tickCounter = 0;
			return;
		}

		if (++tickCounter < SCAN_INTERVAL_TICKS) {
			return;
		}

		tickCounter = 0;
		entries = scan(client.level, client.player.blockPosition(), config);
	}

	private static List<Entry> scan(ClientLevel level, BlockPos center, DangerSenseConfig config) {
		int radius = config.scanRadius;
		Map<BlockPos, Scanned> found = new HashMap<>();

		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

		// One hollow cube after the other, from the player outward: with more than
		// MAX_RESULTS dangers around, the closest ones have to get the highlight.
		outward:
		for (int shell = 0; shell <= radius; shell++) {
			for (int x = -shell; x <= shell; x++) {
				for (int y = -shell; y <= shell; y++) {
					boolean side = Math.abs(x) == shell || Math.abs(y) == shell;

					for (int z = -shell; z <= shell; z += side ? 1 : 2 * shell) {
						BlockState state = level.getBlockState(pos.setWithOffset(center, x, y, z));

						if (state.isAir()) {
							continue;
						}

						DangerType type = DangerType.classify(state);

						if (type != null && type.isEnabled(config)) {
							BlockPos immutable = pos.immutable();
							VoxelShape shape = state.getShape(level, immutable);
							found.put(immutable, new Scanned(type, shape.isEmpty() ? FULL_CUBE : shape.bounds()));

							if (found.size() >= MAX_RESULTS) {
								break outward;
							}
						}
					}
				}
			}
		}

		if (found.isEmpty()) {
			return List.of();
		}

		// Faces shared between two touching danger blocks of the same type are
		// skipped so e.g. a powder snow field merges into one outlined blob.
		List<Entry> result = new ArrayList<>(found.size());

		for (Map.Entry<BlockPos, Scanned> entry : found.entrySet()) {
			Scanned scanned = entry.getValue();
			int mask = 0;

			for (Direction direction : Direction.values()) {
				Scanned neighbor = found.get(entry.getKey().relative(direction));
				boolean merged = neighbor != null
						&& neighbor.type == scanned.type
						&& touchesBoundary(scanned.box, direction)
						&& touchesBoundary(neighbor.box, direction.getOpposite());

				if (!merged) {
					mask |= 1 << direction.ordinal();
				}
			}

			if (mask != 0) {
				result.add(new Entry(entry.getKey(), scanned.type, mask, scanned.box));
			}
		}

		return result;
	}

	private static boolean touchesBoundary(AABB box, Direction direction) {
		return switch (direction) {
			case DOWN -> box.minY <= TOUCH_EPSILON;
			case UP -> box.maxY >= 1.0 - TOUCH_EPSILON;
			case NORTH -> box.minZ <= TOUCH_EPSILON;
			case SOUTH -> box.maxZ >= 1.0 - TOUCH_EPSILON;
			case WEST -> box.minX <= TOUCH_EPSILON;
			case EAST -> box.maxX >= 1.0 - TOUCH_EPSILON;
		};
	}
}
