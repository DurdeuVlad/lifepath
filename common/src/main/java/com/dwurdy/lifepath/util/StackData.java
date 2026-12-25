package com.dwurdy.lifepath.util;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import org.jetbrains.annotations.Nullable;

/**
 * What an item stack carries, read from Minecraft 1.20.1's stack NBT. One
 * method per 1.21 data component Lifepath looks at.
 */
public final class StackData {
	private static final String ITEMS = "Items";

	private StackData() {
	}

	/** Component {@code potion_contents}: the stack is a potion of some kind. */
	public static boolean isPotion(ItemStack stack) {
		return stack.getItem() instanceof PotionItem
				|| stack.hasTag() && stack.getTag().contains(PotionUtils.TAG_POTION);
	}

	/** The id of the brewed potion, or null for a stack without one. */
	@Nullable
	public static ResourceLocation potionId(ItemStack stack) {
		Potion potion = PotionUtils.getPotion(stack);
		return potion == Potions.EMPTY ? null
				: net.minecraft.core.registries.BuiltInRegistries.POTION.getKey(potion);
	}

	/**
	 * Components {@code container} and {@code bundle_contents}: the stacks
	 * inside a shulker box, any other block that keeps its items when picked
	 * up, or a bundle. Empty for everything else.
	 */
	public static List<ItemStack> contents(ItemStack stack) {
		CompoundTag tag = stack.getItem() instanceof BundleItem ? stack.getTag()
				: stack.getItem() instanceof BlockItem ? BlockItem.getBlockEntityData(stack) : null;
		if (tag == null || !tag.contains(ITEMS, Tag.TAG_LIST)) {
			return List.of();
		}
		List<ItemStack> inside = new ArrayList<>();
		for (Tag entry : tag.getList(ITEMS, Tag.TAG_COMPOUND)) {
			ItemStack item = ItemStack.of((CompoundTag) entry);
			if (!item.isEmpty()) {
				inside.add(item);
			}
		}
		return inside;
	}

	/** Component {@code custom_data}: one string kept on the stack. */
	public static void putString(ItemStack stack, String key, String value) {
		stack.getOrCreateTag().putString(key, value);
	}

	/** Component {@code lore}: adds lines below the lore already there. */
	public static void appendLore(ItemStack stack, List<Component> lines) {
		CompoundTag display = stack.getOrCreateTagElement(ItemStack.TAG_DISPLAY);
		ListTag lore = display.getList(ItemStack.TAG_LORE, Tag.TAG_STRING);
		for (Component line : lines) {
			lore.add(StringTag.valueOf(Component.Serializer.toJson(line)));
		}
		display.put(ItemStack.TAG_LORE, lore);
	}
}
