package com.jedk1.jedcore.ability.chiblocking.combo;

import com.jedk1.jedcore.JedCore;
import com.jedk1.jedcore.configuration.JedCoreConfig;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.ability.ComboAbility;
import com.projectkorra.projectkorra.ability.util.ComboManager.AbilityInformation;
import com.projectkorra.projectkorra.ability.util.ComboUtil;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.region.RegionProtection;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.ArrayList;

/**
 * A SwiftKick combo: while airborne next to a wall, kick off it to launch yourself up and away from it.
 */
public class WallKick extends ChiAbility implements AddonAbility, ComboAbility {

	private static final BlockFace[] SIDES = { BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST };

	@Attribute(Attribute.COOLDOWN)
	private long cooldown;
	// Named so Negative Jing makes the kick stronger.
	@Attribute(Attribute.SELF_PUSH)
	private double horizontalPower;
	private double verticalPower;
	private double lookInfluence;

	public WallKick(Player player) {
		super(player);
		if (!bPlayer.canBendIgnoreBinds(this) || !isAirborne()) {
			return;
		}

		Block wall = findWall();
		if (wall == null || RegionProtection.isRegionProtected(this, wall.getLocation())) {
			return;
		}

		setFields();
		start();
		if (isRemoved()) {
			return;
		}

		kickOff(wall);
		bPlayer.addCooldown(this);
		remove();
	}

	public void setFields() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);

		cooldown = config.getLong("Abilities.Chi.ChiCombo.WallKick.Cooldown");
		horizontalPower = config.getDouble("Abilities.Chi.ChiCombo.WallKick.HorizontalPower");
		verticalPower = config.getDouble("Abilities.Chi.ChiCombo.WallKick.VerticalPower");
		lookInfluence = config.getDouble("Abilities.Chi.ChiCombo.WallKick.LookInfluence");
	}

	private boolean isAirborne() {
		return player.getLocation().subtract(0, 0.2, 0).getBlock().isPassable();
	}

	/**
	 * Finds a solid block right next to the player's feet or body.
	 */
	private Block findWall() {
		Location feet = player.getLocation();
		for (double height : new double[] { 0.2, 1.2 }) {
			Block level = feet.clone().add(0, height, 0).getBlock();
			for (BlockFace side : SIDES) {
				Block block = level.getRelative(side);
				// Only count it if the player is actually touching that side of their block.
				double distance = switch (side) {
					case NORTH -> feet.getZ() - level.getZ();
					case SOUTH -> level.getZ() + 1 - feet.getZ();
					case WEST -> feet.getX() - level.getX();
					default -> level.getX() + 1 - feet.getX();
				};
				if (distance < 0.5 && !block.isPassable()) {
					return block;
				}
			}
		}
		return null;
	}

	private void kickOff(Block wall) {
		Vector away = player.getLocation().toVector().subtract(wall.getLocation().add(0.5, 0, 0.5).toVector()).setY(0);
		if (away.lengthSquared() == 0) return;
		away.normalize();

		// Let the player steer a little with where they're looking.
		Vector look = player.getEyeLocation().getDirection().setY(0);
		if (look.lengthSquared() > 0) {
			away.add(look.normalize().multiply(lookInfluence)).normalize();
		}

		Vector velocity = away.multiply(horizontalPower).setY(verticalPower);
		GeneralMethods.setVelocity(this, player, velocity);
		player.setFallDistance(0);

		Location location = player.getLocation();
		player.getWorld().playSound(location, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1, 1.4f);
		player.getWorld().spawnParticle(Particle.BLOCK, location, 20, 0.3, 0.3, 0.3, wall.getBlockData());
		player.getWorld().spawnParticle(Particle.CLOUD, location, 6, 0.2, 0.1, 0.2, 0.02);
	}

	@Override
	public void progress() {
	}

	@Override
	public Object createNewComboInstance(Player player) {
		return new WallKick(player);
	}

	@Override
	public ArrayList<AbilityInformation> getCombination() {
		return ComboUtil.generateCombinationFromList(this, JedCoreConfig.getConfig(player).getStringList("Abilities.Chi.ChiCombo.WallKick.Combination"));
	}

	public String getInstructions() {
		return JedCoreConfig.getConfig(player).getString("Abilities.Chi.ChiCombo.WallKick.Instructions");
	}

	@Override
	public long getCooldown() {
		return cooldown;
	}

	@Override
	public Location getLocation() {
		return player.getLocation();
	}

	@Override
	public String getName() {
		return "WallKick";
	}

	@Override
	public boolean isHarmlessAbility() {
		return true;
	}

	@Override
	public boolean isSneakAbility() {
		return false;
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
		return "* JedCore Addon *\n" + config.getString("Abilities.Chi.ChiCombo.WallKick.Description");
	}

	@Override
	public void load() {}

	@Override
	public void stop() {}

	@Override
	public boolean isEnabled() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return config.getBoolean("Abilities.Chi.ChiCombo.WallKick.Enabled");
	}
}
