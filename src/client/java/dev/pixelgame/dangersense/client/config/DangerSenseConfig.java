package dev.pixelgame.dangersense.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.pixelgame.dangersense.DangerSense;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Mth;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class DangerSenseConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("dangersense.json");
	private static DangerSenseConfig instance;

	public boolean enabled = true;
	public int scanRadius = 16;
	public float opacity = 0.75f;
	public float animationSpeed = 1.0f;

	public boolean powderSnow = true;
	public boolean trappedChest = true;
	public boolean tripwire = true;
	public boolean suspicious = true;
	public boolean tnt = true;
	public boolean magma = false;
	public boolean sculkShrieker = true;

	public static DangerSenseConfig get() {
		if (instance == null) {
			load();
		}

		return instance;
	}

	public static void load() {
		if (Files.exists(FILE)) {
			try {
				instance = GSON.fromJson(Files.readString(FILE), DangerSenseConfig.class);
			} catch (Exception e) {
				DangerSense.LOGGER.warn("Could not read {}, using defaults", FILE, e);
			}
		}

		if (instance == null) {
			instance = new DangerSenseConfig();
			save();
		}

		instance.clamp();
	}

	public static void save() {
		if (instance == null) {
			return;
		}

		instance.clamp();

		try {
			Files.writeString(FILE, GSON.toJson(instance));
		} catch (IOException e) {
			DangerSense.LOGGER.warn("Could not save {}", FILE, e);
		}
	}

	private void clamp() {
		scanRadius = Mth.clamp(scanRadius, 4, 32);
		opacity = Mth.clamp(opacity, 0.1f, 1.0f);
		animationSpeed = Mth.clamp(animationSpeed, 0.0f, 3.0f);
	}
}
