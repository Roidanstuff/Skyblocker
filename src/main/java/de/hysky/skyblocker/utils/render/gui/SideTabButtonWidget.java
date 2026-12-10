package de.hysky.skyblocker.utils.render.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public class SideTabButtonWidget extends ImageButton {
	/// The recipe book's side tab sprites (26.4 removed `RecipeBookTabButton`, which used to hold them).
	public static final WidgetSprites TAB_SPRITES = new WidgetSprites(Identifier.withDefaultNamespace("recipe_book/tab"), Identifier.withDefaultNamespace("recipe_book/tab_selected"));

	protected ItemStack icon;
	protected boolean selected = false;

	public void setIcon(ItemStack icon) {
		this.icon = icon.copy();
	}

	public SideTabButtonWidget(int x, int y, boolean toggled, WidgetSprites sprites, ItemStack icon) {
		super(x, y, 35, 27, sprites, _ -> {});
		this.icon = icon.copy();
	}

	public SideTabButtonWidget(int x, int y, boolean toggled, ItemStack icon) {
		this(x, y, toggled, TAB_SPRITES, icon);
	}

	@Override
	public void extractContents(GuiGraphicsExtractor graphics) {
		Identifier identifier = sprites.get(true, this.selected);
		int x = getX();
		if (this.selected) x -= 2;
		graphics.blitSprite(GuiPipeline.TEXTURED, identifier, x, this.getY(), this.width, this.height);
		graphics.item(icon, x + 9, getY() + 5);
	}

	@Override
	public void onClick(MouseButtonEvent click, boolean doubled) {
		super.onClick(click, doubled);
		if (!this.selected) this.selected = true;
	}

	public void select() {
		this.selected = true;
	}

	public void unselect() {
		this.selected = false;
	}
}
