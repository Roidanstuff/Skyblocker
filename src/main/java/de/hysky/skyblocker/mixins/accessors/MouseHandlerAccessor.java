package de.hysky.skyblocker.mixins.accessors;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import net.minecraft.client.MouseHandler;

/// Raw (unscaled, window-pixel) cursor position. 26.4 only exposes the GUI-scaled position publicly.
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {
	@Accessor("xpos")
	double getRawX();

	@Accessor("ypos")
	double getRawY();
}
