package de.hysky.skyblocker.mixins;

import java.util.List;
import java.util.regex.Matcher;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import de.hysky.skyblocker.config.SkyblockerConfigManager;
import de.hysky.skyblocker.skyblock.InventorySearch;
import de.hysky.skyblocker.skyblock.item.ItemProtection;
import de.hysky.skyblocker.skyblock.item.background.ItemBackgroundManager;
import de.hysky.skyblocker.skyblock.item.slottext.SlotTextManager;
import de.hysky.skyblocker.skyblock.item.tooltip.BackpackPreview;
import de.hysky.skyblocker.skyblock.item.tooltip.CompactorDeletorPreview;
import de.hysky.skyblocker.utils.Utils;
import de.hysky.skyblocker.utils.container.ContainerSolver;
import de.hysky.skyblocker.utils.container.ContainerSolverManager;
import de.hysky.skyblocker.utils.container.DeferredSlotTooltip;
import de.hysky.skyblocker.utils.container.StackDisplayModifier;
import de.hysky.skyblocker.utils.render.GuiHelper;

/// Slot drawing and tooltip hooks. Before 26.4 these lived in [AbstractContainerScreenMixin] on
/// `AbstractContainerScreen#extractSlot` and `#extractTooltip`; 26.4 moved slot drawing and tooltips into [SlotWidget].
@Mixin(SlotWidget.class)
public abstract class SlotWidgetMixin extends AbstractWidget {
	@Shadow
	@Final
	protected Minecraft minecraft;

	@Shadow
	public abstract Slot slot();

	private SlotWidgetMixin() {
		super(0, 0, 0, 0, Component.empty());
	}

	@Unique
	private static @Nullable AbstractContainerScreen<?> skyblocker$getContainerScreen() {
		return Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen ? screen : null;
	}

	@Unique
	private ItemStack skyblocker$modifyDisplayStack(ItemStack stack) {
		ContainerSolver solver = ContainerSolverManager.getCurrentSolver();
		AbstractContainerScreen<?> screen = skyblocker$getContainerScreen();
		Slot slot = slot();
		if (screen != null && solver instanceof StackDisplayModifier modifier && solver.isSolverSlot(slot, screen)) {
			return modifier.modifyDisplayStack(slot.getContainerSlot(), stack);
		}
		return stack;
	}

	@ModifyArg(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fakeItem(Lnet/minecraft/world/item/ItemStack;III)V"))
	private ItemStack skyblocker$modifyDisplayStackFake(ItemStack stack) {
		return skyblocker$modifyDisplayStack(stack);
	}

	@ModifyArg(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/item/ItemStack;III)V"))
	private ItemStack skyblocker$modifyDisplayStackReal(ItemStack stack) {
		return skyblocker$modifyDisplayStack(stack);
	}

	@ModifyArg(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
	private ItemStack skyblocker$modifyDisplayStackDecorations(ItemStack stack) {
		return skyblocker$modifyDisplayStack(stack);
	}

	/// Draws under the item: rarity backgrounds, the item protection icon and the search dimming.
	/// The item is drawn one pixel inside the widget, which is where `slot.x`/`slot.y` used to point.
	@Inject(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/item/ItemStack;III)V"))
	private void skyblocker$drawOnItem(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		Slot slot = slot();
		int x = getX() + 1;
		int y = getY() + 1;
		if (Utils.isOnSkyblock()) {
			ItemBackgroundManager.drawBackgrounds(slot.getItem(), graphics, x, y);
		}

		// Item Protection
		if (ItemProtection.isItemProtected(slot.getItem())) {
			ItemProtection.drawSlotIcon(graphics, x, y);
		}

		// Search - darken non-matching slots
		if (InventorySearch.isSearching() && !InventorySearch.slotMatches(slot)) {
			graphics.fill(x, y, x + 16, y + 16, 0xB0_000000);
		}
	}

	@Inject(method = "extractWidgetRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;itemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V"))
	private void skyblocker$drawSlotText(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (Utils.isOnSkyblock()) {
			Slot slot = slot();
			SlotTextManager.extractSlotText(graphics, minecraft.font, slot, slot.getItem(), slot.index, getX() + 1, getY() + 1);
		}
	}

	/// Replaces the slot tooltip where Skyblocker changes it. Anything not handled here keeps the vanilla tooltip.
	@Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
	private void skyblocker$extractSlotTooltip(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		Slot slot = slot();
		AbstractContainerScreen<?> screen = skyblocker$getContainerScreen();
		// Only when vanilla would show an item tooltip for the hovered slot
		if (screen == null || !slot.isActive() || !isHovered() || !slot.hasItem() || minecraft.player == null || !minecraft.player.containerMenu.getCarried().isEmpty()) return;

		ItemStack stack = skyblocker$modifyDisplayStack(slot.getItem());

		// Hide tooltips from items that have been visually replaced by a container solver with air (since Slot#hasItem still passes)
		if (ContainerSolverManager.getCurrentSolver() instanceof StackDisplayModifier && stack.isEmpty()) {
			ci.cancel();
			return;
		}
		if (!Utils.isOnSkyblock()) return;

		List<Component> lines = Screen.getTooltipFromItem(minecraft, stack);
		if (lines.isEmpty()) return;

		// Hide Empty Tooltips
		if (SkyblockerConfigManager.get().uiAndVisuals.hideEmptyTooltips && lines.getFirst().getString().isBlank()) {
			ci.cancel();
			return;
		}

		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();

		// Backpack Preview
		boolean shiftDown = SkyblockerConfigManager.get().uiAndVisuals.backpackPreviewWithoutShift ^ GuiHelper.hasShiftDown();
		boolean backpackPreview = shiftDown && screen.getTitle().getString().equals("Storage") && slot.container != minecraft.player.getInventory();
		// Compactor Preview
		Matcher compactor = SkyblockerConfigManager.get().uiAndVisuals.compactorDeletorPreview ? CompactorDeletorPreview.NAME.matcher(stack.getSkyblockId()) : null;
		boolean compactorPreview = compactor != null && compactor.matches();
		boolean stackModified = stack != slot.getItem();

		if (!backpackPreview && !compactorPreview && !stackModified) return;

		ci.cancel();
		DeferredSlotTooltip.set(() -> {
			if (backpackPreview && BackpackPreview.extractPreview(graphics, screen, slot.getContainerSlot(), mouseX, mouseY)) return;
			if (compactorPreview && CompactorDeletorPreview.extractPreview(graphics, stack, lines, compactor.group("type"), compactor.group("size"), mouseX, mouseY)) return;
			graphics.setTooltipForNextFrame(minecraft.font, stack, mouseX, mouseY);
		});
	}
}
