package com.jedk1.jedcore.util;

import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.command.Commands;
import com.projectkorra.projectkorra.region.RegionProtection;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A thrown knife item. It flies in a slight arc and damages the first creature it hits. Knives that miss drop on the
 * ground as items so they can be picked back up.
 */
public class ThrownKnife {

	private static final List<ThrownKnife> INSTANCES = new CopyOnWriteArrayList<>();
	private static final double STEP = 0.25;
	private static final double HIT_RADIUS = 0.6;
	private static final double GRAVITY = 0.025;

	@FunctionalInterface
	public interface HitHandler {
		void onHit(ThrownKnife knife, LivingEntity target);
	}

	private final CoreAbility ability;
	private final Player thrower;
	private final ItemStack item;
	private final HitHandler hitHandler;
	private final Location location;
	private final Vector velocity;
	private final ItemDisplay display;
	private int ticksLeft;
	private int age;

	private ThrownKnife(CoreAbility ability, Player thrower, ItemStack item, Location origin, Vector velocity, int maxTicks, HitHandler hitHandler) {
		this.ability = ability;
		this.thrower = thrower;
		this.item = item;
		this.hitHandler = hitHandler;
		this.location = origin.clone();
		this.velocity = velocity.clone();
		this.ticksLeft = maxTicks;
		this.display = origin.getWorld().spawn(origin, ItemDisplay.class, entity -> {
			entity.setItemStack(item);
			entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
			entity.setTeleportDuration(1);
			entity.setInterpolationDuration(1);
			entity.setPersistent(false);
		});
	}

	/**
	 * Throws one knife. The item should be a single knife already taken from the thrower.
	 */
	public static ThrownKnife launch(CoreAbility ability, Player thrower, ItemStack item, Location origin, Vector velocity, int maxTicks, HitHandler hitHandler) {
		ThrownKnife knife = new ThrownKnife(ability, thrower, item, origin, velocity, maxTicks, hitHandler);
		INSTANCES.add(knife);
		origin.getWorld().playSound(origin, Sound.ITEM_TRIDENT_THROW, 0.6f, 1.6f);
		return knife;
	}

	/**
	 * Takes up to the given number of knives from the player's main hand. Creative players don't use up knives.
	 * Returns a single knife item to throw, or null if they weren't holding any.
	 */
	public static ItemStack takeFromHand(Player player, int amount) {
		PlayerInventory inventory = player.getInventory();
		ItemStack held = inventory.getItemInMainHand();
		if (held.getType().isAir()) {
			return null;
		}

		ItemStack single = held.clone();
		single.setAmount(1);
		if (player.getGameMode() != GameMode.CREATIVE) {
			held.setAmount(held.getAmount() - amount);
			inventory.setItemInMainHand(held.getAmount() > 0 ? held : null);
		}
		return single;
	}

	private boolean update() {
		if (!display.isValid()) {
			drop();
			return false;
		}

		double distance = velocity.length();
		Vector step = velocity.clone().normalize().multiply(STEP);
		for (double travelled = 0; travelled < distance; travelled += STEP) {
			Location next = location.clone().add(step);

			if (!next.getBlock().isPassable() || RegionProtection.isRegionProtected(ability, next)) {
				next.getWorld().playSound(next, Sound.BLOCK_CHAIN_HIT, 0.6f, 1.4f);
				drop();
				return false;
			}

			for (Entity entity : GeneralMethods.getEntitiesAroundPoint(next, HIT_RADIUS)) {
				if (entity instanceof LivingEntity target && canHit(target)) {
					remove();
					hitHandler.onHit(this, target);
					return false;
				}
			}
			location.add(step);
		}

		velocity.setY(velocity.getY() - GRAVITY);
		if (--ticksLeft <= 0) {
			drop();
			return false;
		}

		// Point along the flight path and spin end over end.
		Location displayLocation = location.clone().setDirection(velocity);
		display.teleport(displayLocation);
		age++;
		display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(new AxisAngle4f(age * 0.9f, 1, 0, 0)),
				new Vector3f(0.8f, 0.8f, 0.8f), new Quaternionf()));
		return true;
	}

	private boolean canHit(LivingEntity target) {
		if (target.getEntityId() == thrower.getEntityId() || target instanceof ArmorStand) return false;
		if (target instanceof Player player && (player.getGameMode() == GameMode.SPECTATOR || Commands.invincible.contains(player.getName()))) {
			return false;
		}
		return !RegionProtection.isRegionProtected(ability, target.getLocation());
	}

	/**
	 * Drops the knife where it is so it can be picked back up.
	 */
	private void drop() {
		remove();
		location.getWorld().dropItem(location, item, dropped -> dropped.setVelocity(new Vector()));
	}

	private void remove() {
		display.remove();
	}

	public Location getLocation() {
		return location;
	}

	public CoreAbility getAbility() {
		return ability;
	}

	public static List<Location> getLocations(CoreAbility ability) {
		return INSTANCES.stream().filter(knife -> knife.ability == ability).map(ThrownKnife::getLocation).toList();
	}

	public static void updateAll() {
		INSTANCES.removeIf(knife -> !knife.update());
	}

	/**
	 * Drops every knife in flight, e.g. when the plugin is disabled, so none are lost.
	 */
	public static void dropAll() {
		INSTANCES.forEach(ThrownKnife::drop);
		INSTANCES.clear();
	}
}
