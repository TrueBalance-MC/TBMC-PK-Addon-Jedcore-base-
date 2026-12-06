package com.jedk1.jedcore.ability.chiblocking;

import com.jedk1.jedcore.JedCore;
import com.jedk1.jedcore.configuration.JedCoreConfig;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.StanceAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * The Neutral Jing stance. While focused you move slower, but the first attack that would hit you is sidestepped
 * entirely, which ends the stance. Left-click to toggle it, like the other chi stances.
 */
public class FocusStance extends ChiAbility implements AddonAbility, StanceAbility {

	@Attribute(Attribute.COOLDOWN)
	private long cooldown;
	@Attribute(Attribute.DURATION)
	private long duration;
	private int slowness;
	@Attribute(Attribute.SELF_PUSH)
	private double sidestepPower;

	public FocusStance(Player player) {
		super(player);
		if (!bPlayer.canBend(this)) {
			return;
		}

		// Using a stance replaces the current one, and using the same stance again toggles it off.
		StanceAbility current = bPlayer.getStance();
		if (current instanceof CoreAbility stance) {
			stance.remove();
			if (current instanceof FocusStance) {
				bPlayer.setStance(null);
				return;
			}
		}

		setFields();
		start();
		if (!isRemoved()) {
			bPlayer.setStance(this);
			player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.5f, 1.8f);
		}
	}

	public void setFields() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);

		cooldown = config.getLong("Abilities.Chi.FocusStance.Cooldown");
		duration = config.getLong("Abilities.Chi.FocusStance.Duration");
		slowness = config.getInt("Abilities.Chi.FocusStance.Slowness");
		sidestepPower = config.getDouble("Abilities.Chi.FocusStance.SidestepPower");
	}

	@Override
	public void progress() {
		if (!bPlayer.canBendIgnoreBinds(this) || !bPlayer.hasElement(Element.CHI)) {
			remove();
			return;
		}
		if (duration > 0 && System.currentTimeMillis() > getStartTime() + duration) {
			remove();
			return;
		}

		if (slowness > 0) {
			PotionEffect current = player.getPotionEffect(PotionEffectType.SLOWNESS);
			if (current == null || current.getDuration() <= 1) {
				player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 10, slowness - 1, true, false));
			}
		}
	}

	/**
	 * Called when a focused player is about to be hit. Returns true if the hit was sidestepped and should be cancelled.
	 */
	public static boolean trySidestep(Player victim, Entity attacker) {
		FocusStance stance = getAbility(victim, FocusStance.class);
		if (stance == null) return false;

		// Step to the side, away from the attacker if there is one.
		Vector look = victim.getEyeLocation().getDirection().setY(0);
		Vector side = new Vector(-look.getZ(), 0, look.getX());
		if (attacker != null) {
			Vector toAttacker = attacker.getLocation().toVector().subtract(victim.getLocation().toVector());
			if (side.dot(toAttacker) > 0) side.multiply(-1);
		}
		if (side.lengthSquared() > 0) {
			GeneralMethods.setVelocity(stance, victim, side.normalize().multiply(stance.sidestepPower).setY(0.15));
		}

		victim.getWorld().spawnParticle(Particle.CLOUD, victim.getLocation().add(0, 1, 0), 12, 0.3, 0.5, 0.3, 0.02);
		victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.8f, 1.4f);
		stance.remove();
		return true;
	}

	@Override
	public void remove() {
		super.remove();
		bPlayer.addCooldown(this);
		if (bPlayer.getStance() == this) {
			bPlayer.setStance(null);
		}
		// Only clear the stance's own slowness, not slowness from other sources.
		PotionEffect current = player.getPotionEffect(PotionEffectType.SLOWNESS);
		if (current != null && current.isAmbient() && current.getAmplifier() == slowness - 1) {
			player.removePotionEffect(PotionEffectType.SLOWNESS);
		}
	}

	@Override
	public String getStanceName() {
		return getName();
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
		return "FocusStance";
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
		return "* JedCore Addon *\n" + config.getString("Abilities.Chi.FocusStance.Description");
	}

	@Override
	public void load() {}

	@Override
	public void stop() {}

	@Override
	public boolean isEnabled() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return config.getBoolean("Abilities.Chi.FocusStance.Enabled");
	}
}
