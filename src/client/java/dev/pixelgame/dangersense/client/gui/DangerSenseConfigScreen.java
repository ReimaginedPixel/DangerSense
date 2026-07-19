package dev.pixelgame.dangersense.client.gui;

import dev.pixelgame.dangersense.client.DangerType;
import dev.pixelgame.dangersense.client.config.DangerSenseConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public class DangerSenseConfigScreen extends Screen {
	private static final int WIDGET_WIDTH = 150;
	private static final int WIDGET_HEIGHT = 20;
	private static final int ROW_SPACING = 24;

	private final Screen parent;

	public DangerSenseConfigScreen(Screen parent) {
		super(Component.translatable("dangersense.config.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		DangerSenseConfig config = DangerSenseConfig.get();
		int left = this.width / 2 - 155;
		int right = this.width / 2 + 5;
		int y = 36;

		addRenderableWidget(CycleButton.onOffBuilder(config.enabled)
				.create(left, y, WIDGET_WIDTH, WIDGET_HEIGHT, Component.translatable("dangersense.config.enabled"), (button, value) -> config.enabled = value));

		addRenderableWidget(new IntSlider(right, y, Component.translatable("dangersense.config.scanRadius"), 4, 32, config.scanRadius, value -> config.scanRadius = value));
		y += ROW_SPACING;

		addRenderableWidget(new PercentSlider(left, y, Component.translatable("dangersense.config.opacity"), 0.1f, 1.0f, config.opacity, value -> config.opacity = value));
		addRenderableWidget(new PercentSlider(right, y, Component.translatable("dangersense.config.animationSpeed"), 0.0f, 3.0f, config.animationSpeed, value -> config.animationSpeed = value));
		y += ROW_SPACING + 8;

		boolean leftColumn = true;

		for (DangerType type : DangerType.values()) {
			addRenderableWidget(CycleButton.onOffBuilder(type.isEnabled(config))
					.create(leftColumn ? left : right, y, WIDGET_WIDTH, WIDGET_HEIGHT, Component.translatable(type.translationKey()), (button, value) -> type.setEnabled(config, value)));

			if (!leftColumn) {
				y += ROW_SPACING;
			}

			leftColumn = !leftColumn;
		}

		if (!leftColumn) {
			y += ROW_SPACING;
		}

		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(this.width / 2 - 75, Math.max(y + 8, this.height - 28), WIDGET_WIDTH, WIDGET_HEIGHT)
				.build());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		super.render(graphics, mouseX, mouseY, delta);
		graphics.drawCenteredString(this.font, this.title, this.width / 2, 15, 0xFFFFFFFF);
	}

	@Override
	public void onClose() {
		DangerSenseConfig.save();
		this.minecraft.setScreen(parent);
	}

	private interface IntConsumer {
		void accept(int value);
	}

	private interface FloatConsumer {
		void accept(float value);
	}

	private static class IntSlider extends AbstractSliderButton {
		private final Component label;
		private final int min;
		private final int max;
		private final IntConsumer onChange;

		IntSlider(int x, int y, Component label, int min, int max, int current, IntConsumer onChange) {
			super(x, y, WIDGET_WIDTH, WIDGET_HEIGHT, CommonComponents.EMPTY, (current - min) / (double) (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.onChange = onChange;
			updateMessage();
		}

		private int intValue() {
			return (int) Math.round(Mth.lerp(this.value, this.min, this.max));
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.empty().append(label).append(": " + intValue()));
		}

		@Override
		protected void applyValue() {
			onChange.accept(intValue());
		}
	}

	private static class PercentSlider extends AbstractSliderButton {
		private final Component label;
		private final float min;
		private final float max;
		private final FloatConsumer onChange;

		PercentSlider(int x, int y, Component label, float min, float max, float current, FloatConsumer onChange) {
			super(x, y, WIDGET_WIDTH, WIDGET_HEIGHT, CommonComponents.EMPTY, (current - min) / (double) (max - min));
			this.label = label;
			this.min = min;
			this.max = max;
			this.onChange = onChange;
			updateMessage();
		}

		private float floatValue() {
			return (float) Mth.lerp(this.value, this.min, this.max);
		}

		@Override
		protected void updateMessage() {
			setMessage(Component.empty().append(label).append(String.format(": %d%%", Math.round(floatValue() * 100))));
		}

		@Override
		protected void applyValue() {
			onChange.accept(floatValue());
		}
	}
}
