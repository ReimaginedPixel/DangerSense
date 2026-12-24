package dev.pixelgame.dangersense.clienttest;

import com.mojang.blaze3d.platform.InputConstants;
import com.terraformersmc.modmenu.ModMenu;
import dev.pixelgame.dangersense.client.DangerScanner;
import dev.pixelgame.dangersense.client.DangerType;
import dev.pixelgame.dangersense.client.config.DangerSenseConfig;
import dev.pixelgame.dangersense.client.gui.DangerSenseConfigScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

/**
 * Plays the mod in a real game: ./gradlew testInGame -Pmcver=26.3
 * Builds one of every danger, checks what the scanner finds and compares screenshots with the overlay on and off.
 * The screenshots are in build/version/clienttest/screenshots, look at them too.
 */
public class OverlayTest implements FabricClientGameTest {
	/** Longer than the scan interval of 10 ticks and the message above the hotbar. */
	private static final int SETTLE_TICKS = 80;

	private static final Map<BlockPos, DangerType> DANGERS = Map.ofEntries(
			Map.entry(new BlockPos(6, -60, 6), DangerType.POWDER_SNOW),
			Map.entry(new BlockPos(5, -60, 6), DangerType.POWDER_SNOW),
			Map.entry(new BlockPos(3, -60, 6), DangerType.TRAPPED_CHEST),
			Map.entry(new BlockPos(1, -60, 5), DangerType.TRIPWIRE),
			Map.entry(new BlockPos(0, -60, 5), DangerType.TRIPWIRE),
			Map.entry(new BlockPos(-1, -60, 5), DangerType.TRIPWIRE),
			Map.entry(new BlockPos(-3, -60, 6), DangerType.SUSPICIOUS),
			Map.entry(new BlockPos(-4, -60, 6), DangerType.SUSPICIOUS),
			Map.entry(new BlockPos(-6, -60, 6), DangerType.TNT),
			Map.entry(new BlockPos(-8, -60, 6), DangerType.SCULK_SHRIEKER),
			// Inside a glass tank full of water.
			Map.entry(new BlockPos(0, -59, 9), DangerType.TNT));
	private static final BlockPos MAGMA = new BlockPos(-6, -60, 4);

	@Override
	public void runTest(ClientGameTestContext context) {
		// A pattern that stands still makes screenshots comparable.
		context.runOnClient(client -> DangerSenseConfig.get().animationSpeed = 0);

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runCommand("gamemode creative @a");
			server.runCommand("setblock 0 -58 0 minecraft:stone");
			server.runCommand("tp @a 0.5 -57 0.5 0 22");
			buildDangers(server);
			settle(context);

			check(scan(context).equals(new TreeMap<>(DANGERS)), "found " + scan(context) + " instead of " + new TreeMap<>(DANGERS));
			BufferedImage on = screenshot(context, "overlay-on");

			context.getInput().pressKey(InputConstants.KEY_V);
			context.waitTicks(5);
			screenshot(context, "message-off");
			settle(context);
			check(!DangerSenseConfig.get().enabled && scan(context).isEmpty(), "V did not turn the overlay off");
			BufferedImage off = screenshot(context, "overlay-off");
			checkRed(on, true, "the overlay", off);

			context.getInput().pressKey(InputConstants.KEY_V);
			settle(context);
			setImprovedTransparency(context, true);
			checkRed(screenshot(context, "improved-transparency"), true, "the overlay with improved transparency", off);
			setImprovedTransparency(context, false);

			settingsScreen(context);
			settle(context);
			check(scan(context).get(MAGMA) == DangerType.MAGMA, "magma was turned on in the settings but is not found");
			screenshot(context, "magma-on");

			// The overlay has to go with the blocks, not with the next scan.
			server.runCommand("fill -9 -60 3 9 -55 11 minecraft:air");
			context.waitFor(client -> client.level.getBlockState(MAGMA).isAir() && client.levelRenderer.hasRenderedAllSections());
			BufferedImage broken = screenshot(context, "just-broken");
			System.out.println("[clienttest] right after breaking the last scan still has " + scan(context).size() + " dangers");
			settle(context);
			// Some versions still draw the blocks themselves for a moment, others the bare ground already.
			checkRed(broken, false, "the overlay of blocks that are gone", off, screenshot(context, "all-gone"));

			outOfRange(context, server);
			hugeField(context, server);
		}
	}

	private static void buildDangers(TestServerContext server) {
		// Next to each danger the harmless block it can be mistaken for.
		server.runCommand("setblock 7 -60 6 minecraft:snow_block");
		server.runCommand("fill 5 -60 6 6 -60 6 minecraft:powder_snow");
		server.runCommand("setblock 3 -60 6 minecraft:trapped_chest[facing=north]");
		server.runCommand("setblock 2 -60 7 minecraft:chest[facing=north]");
		server.runCommand("fill -1 -60 5 1 -60 5 minecraft:tripwire");
		server.runCommand("setblock -2 -60 6 minecraft:sand");
		server.runCommand("setblock -3 -60 6 minecraft:suspicious_sand");
		server.runCommand("setblock -4 -60 6 minecraft:suspicious_gravel");
		server.runCommand("setblock -6 -60 6 minecraft:tnt");
		server.runCommand("setblock -8 -60 6 minecraft:sculk_shrieker");
		server.runCommand("setblock -6 -60 4 minecraft:magma_block");
		server.runCommand("fill -2 -60 8 2 -57 10 minecraft:glass");
		server.runCommand("fill -1 -59 9 1 -58 9 minecraft:water");
		server.runCommand("setblock 0 -59 9 minecraft:tnt");
	}

	/** Opens the settings the way a player does, through Mod Menu, and turns magma on. */
	private static void settingsScreen(ClientGameTestContext context) {
		context.setScreen(() -> ModMenu.getConfigScreen("dangersense", null));
		context.waitForScreen(DangerSenseConfigScreen.class);
		screenshot(context, "settings");
		context.clickScreenButton(DangerType.MAGMA.translationKey());
		context.clickScreenButton("gui.done");
		context.waitForScreen(null);

		try {
			String saved = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("dangersense.json"));
			check(saved.contains("\"magma\": true"), "the settings were not saved: " + saved);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Dangers in the corners of the scanned cube are too far away to be drawn, so a frame has nothing to draw. */
	private static void outOfRange(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> DangerSenseConfig.get().scanRadius = 4);
		server.runCommand("setblock 4 -60 4 minecraft:tnt");
		server.runCommand("tp @a 0.5 -57 0.5 -45 30");
		settle(context);
		check(scan(context).size() == 1, "expected the TNT in the corner, found " + scan(context));
		screenshot(context, "out-of-range");
		server.runCommand("setblock 4 -60 4 minecraft:air");
	}

	/** More dangers than the scanner keeps: the ones around the player have to win. */
	private static void hugeField(ClientGameTestContext context, TestServerContext server) {
		context.runOnClient(client -> DangerSenseConfig.get().scanRadius = 32);
		scanTime(context, "without dangers");
		server.runCommand("fill -32 -60 -32 32 -59 32 minecraft:powder_snow");
		settle(context);
		screenshot(context, "huge-field");
		scanTime(context, "in the powder snow");
		Map<BlockPos, DangerType> found = scan(context);

		for (int z = -20; z <= 20; z++) {
			check(found.containsKey(new BlockPos(0, -59, z)), "powder snow at z " + z + " is not marked, " + found.size() + " others are");
		}
	}

	private static void scanTime(ClientGameTestContext context, String where) {
		int scans = 50;
		long nanos = context.computeOnClient(client -> {
			long start = System.nanoTime();

			// The scanner works in every tenth tick.
			for (int tick = 0; tick < scans * 10; tick++) {
				DangerScanner.tick(client);
			}

			return System.nanoTime() - start;
		});
		System.out.printf("[clienttest] one scan of 32 blocks around %s takes %.1f ms%n", where, nanos / 1.0e6 / scans);
	}

	private static void settle(ClientGameTestContext context) {
		context.waitTicks(SETTLE_TICKS);
		context.waitFor(client -> client.levelRenderer.hasRenderedAllSections());
	}

	private static void setImprovedTransparency(ClientGameTestContext context, boolean value) {
		context.runOnClient(client -> client.options.improvedTransparency().set(value));
		settle(context);
	}

	private static Map<BlockPos, DangerType> scan(ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			Map<BlockPos, DangerType> found = new TreeMap<>();
			DangerScanner.entries().forEach(entry -> found.put(entry.pos(), entry.type()));
			return found;
		});
	}

	private static BufferedImage screenshot(ClientGameTestContext context, String name) {
		Path file = context.takeScreenshot(name);

		try {
			return ImageIO.read(file.toFile());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Checks whether a screenshot shows the overlay, by looking for pixels redder than in all the ones without it. */
	private static void checkRed(BufferedImage image, boolean expected, String what, BufferedImage... without) {
		int redder = 0;

		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int normal = -255;

				for (BufferedImage other : without) {
					normal = Math.max(normal, redness(other.getRGB(x, y)));
				}

				if (redness(image.getRGB(x, y)) - normal > 40) {
					redder++;
				}
			}
		}

		double percent = 100.0 * redder / (image.getWidth() * image.getHeight());
		System.out.printf("[clienttest] %s: %.2f%% of the picture is redder%n", what, percent);
		check(expected == percent > 0.5, what + ": " + percent + "% of the picture is redder");
	}

	private static int redness(int rgb) {
		return (rgb >> 16 & 0xFF) - ((rgb >> 8 & 0xFF) + (rgb & 0xFF)) / 2;
	}

	private static void check(boolean ok, String message) {
		if (!ok) {
			throw new AssertionError(message);
		}
	}
}
