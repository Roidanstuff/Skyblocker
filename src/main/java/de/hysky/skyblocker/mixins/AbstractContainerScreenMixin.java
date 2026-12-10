package de.hysky.skyblocker.mixins;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.datafixers.util.Either;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import de.hysky.skyblocker.config.SkyblockerConfig;
import de.hysky.skyblocker.config.SkyblockerConfigManager;
import de.hysky.skyblocker.skyblock.ChestValue;
import de.hysky.skyblocker.skyblock.InventorySearch;
import de.hysky.skyblocker.skyblock.PetCache;
import de.hysky.skyblocker.skyblock.bazaar.BazaarMax;
import de.hysky.skyblocker.skyblock.experiment.UltrasequencerSolver;
import de.hysky.skyblocker.skyblock.garden.visitor.VisitorHelper;
import de.hysky.skyblocker.skyblock.item.ItemPrice;
import de.hysky.skyblocker.skyblock.item.ItemProtection;
import de.hysky.skyblocker.skyblock.item.wikilookup.WikiLookupManager;
import de.hysky.skyblocker.skyblock.museum.MuseumItemCache;
import de.hysky.skyblocker.utils.ContainerUtils;
import de.hysky.skyblocker.utils.Utils;
import de.hysky.skyblocker.utils.container.ContainerSolver;
import de.hysky.skyblocker.utils.container.ContainerSolverManager;
import de.hysky.skyblocker.utils.container.DeferredSlotTooltip;
import de.hysky.skyblocker.utils.container.StackDisplayModifier;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin<T extends AbstractContainerMenu> extends Screen {
	@Unique
	private static final Identifier GENERIC_CONTAINER_TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");

	/**
	 * This is the slot id returned for when a click is outside the screen's bounds
	 */
	@Unique
	private static final int OUT_OF_BOUNDS_SLOT = -999;

	@Unique
	private static final Set<String> FILLER_ITEMS = Set.of(
			"", // Empty menu item
			"Locked Page",
			"Quick Crafting Slot",
			"Locked Backpack Slot 2", //Regular expressions won't be utilized here since the search by contains is based on plain text rather than regex syntax
			"Locked Backpack Slot 3",
			"Locked Backpack Slot 4",
			"Locked Backpack Slot 5",
			"Locked Backpack Slot 6",
			"Locked Backpack Slot 7",
			"Locked Backpack Slot 8",
			"Locked Backpack Slot 9",
			"Locked Backpack Slot 10",
			"Locked Backpack Slot 11",
			"Locked Backpack Slot 12",
			"Locked Backpack Slot 13",
			"Locked Backpack Slot 14",
			"Locked Backpack Slot 15",
			"Locked Backpack Slot 16",
			"Locked Backpack Slot 17",
			"Locked Backpack Slot 18",
			"Preparing"
	);

	@Shadow
	protected abstract @Nullable SlotWidget getHoveredSlot();

	@Shadow
	@Final
	protected T menu;

	@Shadow
	protected abstract List<Component> getTooltipFromContainerItem(ItemStack stack);

	protected AbstractContainerScreenMixin(Component title) {
		super(title);
	}

	@Inject(at = @At("HEAD"), method = "keyPressed")
	public void skyblocker$keyPressed(KeyEvent input, CallbackInfoReturnable<Boolean> cir) {
		SlotWidget hoveredSlotWidget = this.getHoveredSlot();
		Slot hoveredSlot = hoveredSlotWidget != null ? hoveredSlotWidget.slot() : null;
		if (this.minecraft.player != null && hoveredSlot != null && !input.isEscape() && !this.minecraft.options.keyInventory.matches(input) && Utils.isOnSkyblock()) {
			SkyblockerConfig config = SkyblockerConfigManager.get();

			// Wiki lookup
			WikiLookupManager.handleWikiLookup(this.getTitle().getString(), Either.left(hoveredSlot), this.minecraft.player, input);

			//item protection
			if (ItemProtection.itemProtection.matches(input)) {
				ItemProtection.itemProtection.consumeClick();
				boolean ownItem = hoveredSlot.container == this.minecraft.player.getInventory()
						|| ItemProtection.isPersonalStorage(this.getTitle().getString());
				if (ownItem) {
					ItemProtection.handleKeyPressed(hoveredSlot.getItem());
				}
			}
			//Item Price Lookup
			if (config.helpers.itemPrice.enableItemPriceLookup && ItemPrice.ITEM_PRICE_LOOKUP.matches(input)) {
				ItemPrice.itemPriceLookup(minecraft.player, hoveredSlot);
			}
		}
	}

	@ModifyExpressionValue(method = "mouseClicked", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"))
	public boolean skyblocker$passThroughSearchFieldUnfocusedClicks(boolean superClicked, MouseButtonEvent click, boolean doubled) {
		//Handle Search Field clicks - as of 1.21.4 the game will only send clicks to the selected element rather than trying to send one to each and stopping when the first returns true (if any).
		if (!superClicked) {
			Optional<AbstractWidget> searchField = Screens.getWidgets(this).stream()
					.filter(InventorySearch.SearchTextFieldWidget.class::isInstance)
					.findFirst();

			if (searchField.isPresent() && searchField.get().mouseClicked(click, doubled)) {
				return true;
			}
		}

		return superClicked;
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void skyblocker$clearDeferredSlotTooltip(CallbackInfo ci) {
		DeferredSlotTooltip.clear();
	}

	/// Container solver highlights, drawn over the slots (this used to run at the start of `extractTooltip`, which 26.4 removed).
	@Inject(method = "extractContents", at = @At("TAIL"))
	private void skyblocker$extractSolverOverlay(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		ContainerSolverManager.onExtract(graphics, (AbstractContainerScreen<?>) (Object) this, this.menu.slots);
	}

	/// Slot tooltips that Skyblocker replaces are drawn last, see [DeferredSlotTooltip].
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void skyblocker$extractDeferredSlotTooltip(CallbackInfo ci) {
		DeferredSlotTooltip.flush();
	}

	@Unique
	private ItemStack skyblocker$modifyDisplayStack(Slot slot, ItemStack stack, @Nullable ContainerSolver solver) {
		if (solver instanceof StackDisplayModifier modifier && solver.isSolverSlot(slot, this)) {
			return modifier.modifyDisplayStack(slot.getContainerSlot(), stack);
		}
		return stack;
	}

	/**
	 * The naming of this method in yarn is half true, its mostly to handle slot/item interactions (which are mouse or keyboard clicks).
	 * For example, using the drop key bind while hovering over an item will invoke this method to drop the players item.
	 *
	 * @implNote This runs before {@link AbstractContainerMenu#clicked(int, int, ContainerInput, net.minecraft.world.entity.player.Player)}
	 */
	@Inject(method = "slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;handleContainerInput(IIILnet/minecraft/world/inventory/ContainerInput;Lnet/minecraft/world/entity/player/Player;)V"), cancellable = true)
	private void skyblocker$onSlotClick(@Nullable SlotWidget slotWidget, int slotId, int button, ContainerInput containerInput, CallbackInfo ci) {
		if (!Utils.isOnSkyblock()) return;
		// Clicks made without a widget (e.g. Skyblocker's own buttons) still name the slot by id
		Slot slot = slotWidget != null ? slotWidget.slot() : slotId >= 0 && slotId < this.menu.slots.size() ? this.menu.getSlot(slotId) : null;

		// Item Protection
		// When you try and drop the item by picking it up then clicking outside the screen
		if (slotId == OUT_OF_BOUNDS_SLOT && ItemProtection.isItemProtected(this.menu.getCarried())) {
			ci.cancel();
			return;
		}

		if (slot == null) return;
		String title = getTitle().getString();
		ContainerSolver currentSolver = ContainerSolverManager.getCurrentSolver();
		ItemStack stack = skyblocker$modifyDisplayStack(slot, slot.getItem(), currentSolver);

		boolean isTitleEmptyOrFiller = FILLER_ITEMS.contains(stack.getHoverName().getString());
		if (isTitleEmptyOrFiller) {
			var tooltip = stack.getTooltipLines(Item.TooltipContext.EMPTY, Minecraft.getInstance().player, TooltipFlag.NORMAL).stream().map(Component::getString).toList();
			String lore = String.join("\n", tooltip);
			isTitleEmptyOrFiller = lore.isBlank() || FILLER_ITEMS.contains(tooltip.getFirst());
		}


		// Prevent clicks on filler items
		if (SkyblockerConfigManager.get().uiAndVisuals.hideEmptyTooltips && isTitleEmptyOrFiller &&
				// Allow clicks in Ultrasequencer and Superpairs
				(!UltrasequencerSolver.INSTANCE.test(title) || SkyblockerConfigManager.get().helpers.experiments.enableUltrasequencerSolver)) {
			ci.cancel();
			return;
		}
		// Item Protection
		// When you click your drop key while hovering over an item
		if (containerInput == ContainerInput.THROW && ItemProtection.isItemProtected(stack)) {
			ci.cancel();
			return;
		}
		// Prevent salvaging
		// TODO in future maybe also block clicking the salvage button if a protected item manages to get into the menu
		if (title.equals("Salvage Items") && ItemProtection.isItemProtected(stack)) {
			ci.cancel();
			return;
		}
		// Prevent Trading
		if (title.startsWith("You  ") && ItemProtection.isItemProtected(stack)) { //Terrible way to detect the trade menu lol
			ci.cancel();
			return;
		}
		// Prevent Auctioning
		boolean isInAuctionGUI = title.endsWith("Auction House") // "Co-op Auction House" in Co-op profile
				|| title.equals("Create Auction")
				|| title.equals("Create BIN Auction");
		if (isInAuctionGUI && ItemProtection.isItemProtected(stack)) {
			ci.cancel();
			return;
		}
		// Prevent swapping the item with a secret in a dungeon chest (which drops the item if you don't take it out before closing the chest)
		if (Utils.isInDungeons() && title.equals("Chest") && ItemProtection.isItemProtected(stack)) {
			ci.cancel();
			return;
		}

		// Prevent selling protected items to NPC shops
		if (this.menu instanceof ChestMenu && ItemProtection.isItemProtected(stack)
				&& !ItemProtection.isNpcSellButton(slot) && ItemProtection.isNpcSellMenu(this.menu)) {
			ci.cancel();
			return;
		}

		switch (this.menu) {
			case ChestMenu genericContainerScreenHandler when genericContainerScreenHandler.getRowCount() == 6 -> {
				VisitorHelper.onSlotClick(slot, slotId, title, genericContainerScreenHandler.getSlot(13));
			}

			case ChestMenu genericContainerScreenHandler when title.equals(MuseumItemCache.DONATION_CONFIRMATION_SCREEN_TITLE) -> //Museum Item Cache donation tracking
					MuseumItemCache.handleClick(slot, slotId, genericContainerScreenHandler.slots);

			default -> {}
		}

		//Pet Caching
		if (ContainerUtils.getMouseClickButton(button) == InputConstants.MOUSE_BUTTON_LEFT && title.startsWith("Pets")) {
			PetCache.handlePetEquip(slot, slotId);
		}

		if (currentSolver != null) {
			boolean disallowed = ContainerSolverManager.onSlotClick(slotId, stack, ContainerUtils.getMouseClickButton(button));

			if (disallowed) ci.cancel();
		}

		// Bazaar Max Tracking

		BazaarMax.INSTANCE.checkMaxValue(slot);

	}

	@WrapWithCondition(method = "extractLabels", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V", ordinal = 0))
	private boolean skyblocker$hideChestName(GuiGraphicsExtractor graphics, Font font, Component component, int x, int y, int colour, boolean shadow) {
		return !ChestValue.hideChestNameLabel;
	}
}
