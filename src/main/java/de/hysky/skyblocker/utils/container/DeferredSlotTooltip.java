package de.hysky.skyblocker.utils.container;

import org.jspecify.annotations.Nullable;

/// Holds a slot tooltip to draw at the end of a container screen's frame.
///
/// Since 26.4 slot tooltips are produced while each slot widget is drawn. Previews that draw directly (such as the
/// backpack and compactor previews) would then be covered by the slots drawn after them, so the slot widget hook only
/// records what to show here and the container screen draws it once everything else is done.
public final class DeferredSlotTooltip {
	private static @Nullable Runnable pending;

	private DeferredSlotTooltip() {}

	public static void set(Runnable tooltip) {
		pending = tooltip;
	}

	public static void clear() {
		pending = null;
	}

	/// Draws the recorded tooltip, if any, and forgets it.
	public static void flush() {
		Runnable tooltip = pending;
		pending = null;
		if (tooltip != null) tooltip.run();
	}
}
