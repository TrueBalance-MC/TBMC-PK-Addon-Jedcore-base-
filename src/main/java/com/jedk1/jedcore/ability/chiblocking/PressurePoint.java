package com.jedk1.jedcore.ability.chiblocking;

import com.jedk1.jedcore.JedCore;
import com.jedk1.jedcore.configuration.JedCoreConfig;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.command.Commands;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.ChatUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;

/**
 * Strike a player to seal the ability in the slot they're holding, preventing them from using it for a few seconds.
 */
public class PressurePoint extends ChiAbility implements AddonAbility {

	@Attribute(Attribute.COOLDOWN)
	private long cooldown;
	// How long the ability stays sealed. Named so Negative Jing lengthens it.
	@Attribute(Attribute.DURATION)
	private long duration;

	private Player target;
	private CoreAbility sealed;
	private int ticks;

	private PressurePoint(Player player, Player target, CoreAbility sealed) {
		super(player);
		this.target = target;
		this.sealed = sealed;
		setFields();
		start();
		if (isRemoved()) {
			return;
		}

		bPlayer.addCooldown(this);
		for (CoreAbility active : new ArrayList<>(CoreAbility.getAbilities(target, sealed.getClass()))) {
			active.remove();
		}

		ChatUtil.sendActionBar(Component.text("Your " + sealed.getName() + " has been sealed!", NamedTextColor.GOLD), target);
		target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1, 0.6f);
		target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.1);
	}

	public void setFields() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);

		cooldown = config.getLong("Abilities.Chi.PressurePoint.Cooldown");
		duration = config.getLong("Abilities.Chi.PressurePoint.SealDuration");
	}

	/**
	 * Called when a player with PressurePoint bound lands a melee hit on another player.
	 */
	public static void strike(Player player, Player target) {
		BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
		BendingPlayer targetBPlayer = BendingPlayer.getBendingPlayer(target);
		CoreAbility definition = getAbility(PressurePoint.class);
		if (bPlayer == null || targetBPlayer == null || definition == null || !bPlayer.canBend(definition)) return;
		if (Commands.invincible.contains(target.getName()) || RegionProtection.isRegionProtected(player, target.getLocation(), definition)) return;

		// Only seal an actual ability, so a whiff on an empty slot doesn't waste the cooldown.
		CoreAbility held = targetBPlayer.getBoundAbility();
		if (held == null || isSealed(target, held)) return;

		new PressurePoint(player, target, held);
	}

	@Override
	public void progress() {
		if (!target.isOnline() || System.currentTimeMillis() > getStartTime() + duration) {
			remove();
			return;
		}
		if (ticks++ % 10 == 0) {
			target.getWorld().spawnParticle(Particle.SMOKE, target.getLocation().add(0, 1, 0), 4, 0.2, 0.4, 0.2, 0);
		}
	}

	private static boolean isSealed(Player player, Ability ability) {
		for (PressurePoint point : getAbilities(PressurePoint.class)) {
			if (point.target.getUniqueId().equals(player.getUniqueId()) && point.sealed.getName().equalsIgnoreCase(ability.getName())) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Returns false if the ability has been sealed by a PressurePoint strike.
	 */
	public static boolean canUseWhileSealed(Player player, Ability ability) {
		return !isSealed(player, ability);
	}

	@Override
	public long getCooldown() {
		return cooldown;
	}

	@Override
	public Location getLocation() {
		return target != null ? target.getLocation() : player.getLocation();
	}

	@Override
	public String getName() {
		return "PressurePoint";
	}

	@Override
	public boolean isHarmlessAbility() {
		return false;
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
		return "* JedCore Addon *\n" + config.getString("Abilities.Chi.PressurePoint.Description");
	}

	@Override
	public void load() {}

	@Override
	public void stop() {}

	@Override
	public boolean isEnabled() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return config.getBoolean("Abilities.Chi.PressurePoint.Enabled");
	}
}
