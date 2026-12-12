package dev.lodestar.client.gui;

import dev.lodestar.LodestarConfig;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LayoutSettings;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Options > Lodestar: every feature switch, grouped like the README, with its description as a tooltip.
 * Mixins are applied at startup, so changes are stored at once and take effect on the next launch.
 */
public final class LodestarScreen extends OptionsSubScreen {
	private final Map<String, Boolean> loaded = LodestarConfig.features();
	private StringWidget status;

	public LodestarScreen(Screen lastScreen) {
		super(lastScreen, Minecraft.getInstance().options, Component.translatable("lodestar.options.title"));
	}

	/** Feature keys per group, in display order (written by tools/genlang.py). */
	static List<List<String>> groups() {
		List<List<String>> groups = new ArrayList<>();
		try (InputStream in = LodestarScreen.class.getResourceAsStream("/assets/lodestar/features.txt")) {
			if (in != null) {
				BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
				for (String line; (line = r.readLine()) != null; ) {
					if (!line.isBlank()) groups.add(List.of(line.trim().split(" ")));
				}
			}
		} catch (Exception e) {
			System.err.println("[Lodestar] could not read the feature list: " + e);
		}
		return groups;
	}

	private boolean loadedValue(String key) {
		return this.loaded.getOrDefault(key, LodestarConfig.defaultOf(key));
	}

	@Override
	protected void addOptions() {
		List<List<String>> groups = groups();
		for (int g = 0; g < groups.size(); g++) {
			this.list.addHeader(Component.translatable("lodestar.group." + g));
			List<AbstractWidget> row = new ArrayList<>(2);
			for (String key : groups.get(g)) {
				row.add(this.toggle(key));
				if (row.size() == 2) {
					this.list.addSmall(row);
					row = new ArrayList<>(2);
				}
			}
			if (!row.isEmpty()) this.list.addSmall(row);
		}
	}

	private CycleButton<Boolean> toggle(String key) {
		net.minecraft.network.chat.MutableComponent tooltip = Component.translatable("lodestar.feature." + key + ".desc")
			.append(CommonComponents.NEW_LINE)
			.append(Component.translatable(LodestarConfig.defaultOf(key) ? "lodestar.options.default_on" : "lodestar.options.default_off").withStyle(ChatFormatting.GRAY))
			.append(CommonComponents.NEW_LINE)
			.append(Component.translatable("lodestar.options.key", key).withStyle(ChatFormatting.DARK_GRAY));
		String other = LodestarConfig.yieldedTo(key);
		if (other != null) {
			tooltip = Component.translatable("lodestar.options.yielded", other).withStyle(ChatFormatting.GOLD)
				.append(CommonComponents.NEW_LINE).append(tooltip);
		}
		Component finalTooltip = tooltip;
		CycleButton<Boolean> button = CycleButton.onOffBuilder(other == null && LodestarConfig.stored(key))
			.withTooltip(value -> Tooltip.create(finalTooltip))
			.create(Component.translatable("lodestar.feature." + key), (b, value) -> {
				LodestarConfig.set(key, value);
				this.updateStatus();
			});
		if (other != null) button.active = false;
		return button;
	}

	private int pendingChanges() {
		int n = 0;
		for (List<String> group : groups()) {
			for (String key : group) {
				if (LodestarConfig.stored(key) != this.loadedValue(key)) n++;
			}
		}
		return n;
	}

	private void updateStatus() {
		if (this.status == null) return;
		int n = this.pendingChanges();
		this.status.setMessage(n == 0
			? Component.translatable("lodestar.options.restart").withStyle(ChatFormatting.GRAY)
			: Component.translatable("lodestar.options.restart_pending", n).withStyle(ChatFormatting.YELLOW));
	}

	@Override
	protected void addFooter() {
		this.layout.setFooterHeight(53);
		LinearLayout footer = this.layout.addToFooter(LinearLayout.vertical().spacing(6));
		this.status = footer.addChild(new StringWidget(310, 9, Component.empty(), this.font), LayoutSettings::alignHorizontallyCenter);
		this.updateStatus();
		LinearLayout buttons = footer.addChild(LinearLayout.horizontal().spacing(8), LayoutSettings::alignHorizontallyCenter);
		buttons.addChild(Button.builder(Component.translatable("lodestar.options.defaults"), b -> {
			for (List<String> group : groups()) {
				for (String key : group) LodestarConfig.set(key, LodestarConfig.defaultOf(key));
			}
			this.minecraft.gui.setScreen(new LodestarScreen(this.lastScreen));
		}).width(150).build());
		buttons.addChild(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose()).width(150).build());
	}
}
