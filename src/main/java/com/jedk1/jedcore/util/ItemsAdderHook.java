package com.jedk1.jedcore.util;

import com.jedk1.jedcore.JedCore;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;

/**
 * Reads ItemsAdder custom item IDs without depending on ItemsAdder at compile time, so JedCore still works on servers
 * without it.
 */
public final class ItemsAdderHook {

	private static Method byItemStack;
	private static Method getNamespacedId;
	private static boolean failed;

	private ItemsAdderHook() {
	}

	/**
	 * Returns the ItemsAdder ID of the item (e.g. "tbmcia:throwing_knife"), or null if it isn't an ItemsAdder item.
	 */
	public static String getId(ItemStack item) {
		if (item == null || item.getType().isAir() || !resolve()) {
			return null;
		}
		try {
			Object customStack = byItemStack.invoke(null, item);
			return customStack == null ? null : (String) getNamespacedId.invoke(customStack);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}

	public static boolean is(ItemStack item, String id) {
		return id != null && id.equalsIgnoreCase(getId(item));
	}

	private static boolean resolve() {
		if (byItemStack != null) return true;
		if (failed) return false;

		Plugin itemsAdder = Bukkit.getPluginManager().getPlugin("ItemsAdder");
		if (itemsAdder == null || !itemsAdder.isEnabled()) {
			return false;
		}
		try {
			Class<?> customStack = Class.forName("dev.lone.itemsadder.api.CustomStack", true, itemsAdder.getClass().getClassLoader());
			byItemStack = customStack.getMethod("byItemStack", ItemStack.class);
			getNamespacedId = customStack.getMethod("getNamespacedID");
			return true;
		} catch (ReflectiveOperationException e) {
			failed = true;
			JedCore.log.warning("Could not hook into ItemsAdder's API, ItemsAdder items won't be recognized: " + e);
			return false;
		}
	}
}
