package dev.pixelgame.dangersense.client;

import dev.pixelgame.dangersense.client.config.DangerSenseConfig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.Predicate;

public enum DangerType {
	POWDER_SNOW("powder_snow", c -> c.powderSnow, (c, v) -> c.powderSnow = v),
	TRAPPED_CHEST("trapped_chest", c -> c.trappedChest, (c, v) -> c.trappedChest = v),
	TRIPWIRE("tripwire", c -> c.tripwire, (c, v) -> c.tripwire = v),
	SUSPICIOUS("suspicious", c -> c.suspicious, (c, v) -> c.suspicious = v),
	TNT("tnt", c -> c.tnt, (c, v) -> c.tnt = v),
	MAGMA("magma", c -> c.magma, (c, v) -> c.magma = v),
	SCULK_SHRIEKER("sculk_shrieker", c -> c.sculkShrieker, (c, v) -> c.sculkShrieker = v);

	private final String id;
	private final Predicate<DangerSenseConfig> getter;
	private final BiConsumer<DangerSenseConfig, Boolean> setter;

	DangerType(String id, Predicate<DangerSenseConfig> getter, BiConsumer<DangerSenseConfig, Boolean> setter) {
		this.id = id;
		this.getter = getter;
		this.setter = setter;
	}

	public String translationKey() {
		return "dangersense.type." + id;
	}

	public boolean isEnabled(DangerSenseConfig config) {
		return getter.test(config);
	}

	public void setEnabled(DangerSenseConfig config, boolean value) {
		setter.accept(config, value);
	}

	@Nullable
	public static DangerType classify(BlockState state) {
		Block block = state.getBlock();

		if (block == Blocks.POWDER_SNOW) {
			return POWDER_SNOW;
		} else if (block == Blocks.TRAPPED_CHEST) {
			return TRAPPED_CHEST;
		} else if (block == Blocks.TRIPWIRE) {
			return TRIPWIRE;
		} else if (block == Blocks.SUSPICIOUS_SAND || block == Blocks.SUSPICIOUS_GRAVEL) {
			return SUSPICIOUS;
		} else if (block == Blocks.TNT) {
			return TNT;
		} else if (block == Blocks.MAGMA_BLOCK) {
			return MAGMA;
		} else if (block == Blocks.SCULK_SHRIEKER) {
			return SCULK_SHRIEKER;
		}

		return null;
	}
}
