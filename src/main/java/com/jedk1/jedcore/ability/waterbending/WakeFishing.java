package com.jedk1.jedcore.ability.waterbending;

import com.projectkorra.projectkorra.GeneralMethods;
import com.jedk1.jedcore.JedCore;
import com.jedk1.jedcore.configuration.JedCoreConfig;
import com.jedk1.jedcore.event.WakeFishingCatchEvent;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.WaterAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.TempBlock;

import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class WakeFishing extends WaterAbility implements AddonAbility {

	private final static Material[] FISH_TYPES = {
			Material.COD, Material.PUFFERFISH, Material.TROPICAL_FISH, Material.SALMON
	};

	// How far (in blocks) the player's line of sight can drift from the focused block before the ability stops.
	private static final double FOCUS_TOLERANCE = 1.5;

	private Block focusedBlock;
	private Location location;
	private int point;

	@Attribute(Attribute.COOLDOWN)
	private long cooldown;
	@Attribute(Attribute.DURATION)
	private long duration;
	@Attribute(Attribute.RANGE)
	private long range;

	Random rand = new Random();

	public WakeFishing(Player player) {
		super(player);
		if (!bPlayer.canBend(this)) {
			return;
		}

		setFields();

		if (prepare())
			start();
	}
	
	public void setFields() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);

		cooldown = config.getLong("Abilities.Water.WakeFishing.Cooldown");
		duration = config.getLong("Abilities.Water.WakeFishing.Duration");
		range = config.getLong("Abilities.Water.WakeFishing.Range");
		
		applyModifiers();
	}
	
	private void applyModifiers() {
		if (isNight(player.getWorld())) {
			cooldown -= ((long) getNightFactor(cooldown) - cooldown);
			range = (long) getNightFactor(range);
		}
	}

	private boolean prepare() {
		Block block = getTargetedWater();
		if (block == null) {
			return false;
		}
		focusedBlock = block;
		location = focusedBlock.getLocation();
		return true;
	}

	/**
	 * Finds the water the player is looking at. PK's generic water sourcing also accepts ice, snow and plants (and
	 * caches whatever it found), so standing on ice or looking past shoreline plants would select the wrong block.
	 */
	private Block getTargetedWater() {
		Location eye = player.getEyeLocation();
		RayTraceResult result = player.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.ALWAYS, true);
		if (result == null || result.getHitBlock() == null) {
			return null;
		}

		Block block = result.getHitBlock();
		if (!isWater(block) || (TempBlock.isTempBlock(block) && !isBendableWaterTempBlock(block))) {
			return null;
		}
		if (RegionProtection.isRegionProtected(this, block.getLocation())) {
			return null;
		}
		return block;
	}

	/**
	 * The player stays focused while they keep looking roughly at the focused block, so small head movements don't
	 * cancel the ability (and put it on cooldown).
	 */
	private boolean isFocused() {
		if (!isWater(focusedBlock)) {
			return false;
		}

		Location eye = player.getEyeLocation();
		Vector direction = eye.getDirection();
		Vector toBlock = focusedBlock.getLocation().add(0.5, 0.5, 0.5).toVector().subtract(eye.toVector());
		double along = toBlock.dot(direction);
		if (along < 0 || along > range + 1) {
			return false;
		}

		Vector offset = toBlock.subtract(direction.multiply(along));
		return offset.lengthSquared() <= FOCUS_TOLERANCE * FOCUS_TOLERANCE;
	}

	@Override
	public void progress() {
		if (player.isDead() || !GeneralMethods.isOnline(player) || !player.isSneaking()) {
			remove();
			return;
		}
		if (!bPlayer.canBendIgnoreCooldowns(this) || !isFocused()) {
			bPlayer.addCooldown(this);
			remove();
			return;
		}
		if (System.currentTimeMillis() > getStartTime() + duration) {
			bPlayer.addCooldown(this);
			remove();
			return;
		}
		displayParticles();
		spawnFishRandom();
	}

	private void displayParticles() {
		point++;
		if (point == 32)
			point = 0;
		for (int i = 0; i < 4; i++) {
			location.getWorld().spawnParticle(Particle.SPLASH,
					getCirclePoints(focusedBlock.getLocation().clone().add(0.5, 0, 0.5), 32, (i * 90), 1).get(point),
					3, 0, 0, 0, 0.05);
			location.getWorld().spawnParticle(Particle.FISHING,
					getCirclePoints(focusedBlock.getLocation().clone().add(0.5, -0.6, 0.5), 32, (i * 90), 1).get(point),
					1, 0, 0, 0, 0.02);
		}
		location.getWorld().spawnParticle(Particle.SMOKE,
				focusedBlock.getLocation().clone().add(0.5, 0.5, 0.5),
				2, 0, 0, 0, 0.001);
	}

	private void spawnFishRandom() {
		if (rand.nextInt(50) == 0) {
			Material fishType = FISH_TYPES[rand.nextInt(FISH_TYPES.length)];
			ItemStack fish = new ItemStack(fishType, 1);

			// Lets other plugins change or cancel the catch
			WakeFishingCatchEvent event = new WakeFishingCatchEvent(player, fish);
			Bukkit.getPluginManager().callEvent(event);
			if (event.isCancelled() || event.getFish() == null || event.getFish().isEmpty()) {
				return;
			}
			fish = event.getFish();

			Item item = player.getWorld().dropItemNaturally(focusedBlock.getLocation().clone().add(.5, 1.5, .5), fish);
			Vector v = player.getEyeLocation().toVector().subtract(focusedBlock.getLocation().clone().add(.5, 1.5, .5).toVector());
			item.setVelocity(v.multiply(.15));
		}
	}

	private List<Location> getCirclePoints(Location location, int points, int startAngle, double size) {
		List<Location> locations = new ArrayList<Location>();
		for (int i = 0; i < 360; i += 360 / points) {
			double angle = (i * Math.PI / 180);
			double x = size * Math.cos(angle + startAngle);
			double z = size * Math.sin(angle + startAngle);
			Location loc = location.clone();
			loc.add(x, 1, z);
			locations.add(loc);
		}
		return locations;
	}
	
	@Override
	public long getCooldown() {
		return cooldown;
	}

	@Override
	public Location getLocation() {
		return location;
	}

	@Override
	public String getName() {
		return "WakeFishing";
	}

	@Override
	public boolean isHarmlessAbility() {
		return true;
	}

	@Override
	public boolean isSneakAbility() {
		return true;
	}

	@Override
	public String getAuthor() {
		return JedCore.dev;
	}

	@Override
	public String getVersion() {
		return JedCore.version;
	}

	@Override
	public String getDescription() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return "* JedCore Addon *\n" + config.getString("Abilities.Water.WakeFishing.Description");
	}

	public Block getFocusedBlock() {
		return focusedBlock;
	}

	public void setFocusedBlock(Block focusedBlock) {
		this.focusedBlock = focusedBlock;
	}

	public void setLocation(Location location) {
		this.location = location;
	}

	public int getPoint() {
		return point;
	}

	public void setPoint(int point) {
		this.point = point;
	}

	public void setCooldown(long cooldown) {
		this.cooldown = cooldown;
	}

	public long getDuration() {
		return duration;
	}

	public void setDuration(long duration) {
		this.duration = duration;
	}

	public long getRange() {
		return range;
	}

	public void setRange(long range) {
		this.range = range;
	}

	@Override
	public void load() {}

	@Override
	public void stop() {}
	
	@Override
	public boolean isEnabled() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return config.getBoolean("Abilities.Water.WakeFishing.Enabled");
	}
}
