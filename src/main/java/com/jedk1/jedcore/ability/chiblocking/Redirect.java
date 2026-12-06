package com.jedk1.jedcore.ability.chiblocking;

import com.jedk1.jedcore.JedCore;
import com.jedk1.jedcore.configuration.JedCoreConfig;
import com.jedk1.jedcore.util.ThrownEntityTracker;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.command.Commands;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A judo throw. Left-click shortly after someone attacks you (in melee or with bending) to grab them and throw them in
 * the direction you're looking, using their own momentum against them.
 */
public class Redirect extends ChiAbility implements AddonAbility {

	private record Attack(UUID attacker, long time) {}

	// Player -> the last entity that attacked them.
	private static final Map<UUID, Attack> LAST_ATTACKS = new ConcurrentHashMap<>();

	@Attribute(Attribute.COOLDOWN)
	private long cooldown;
	@Attribute(Attribute.DAMAGE)
	private double damage;
	@Attribute(Attribute.KNOCKBACK)
	private double throwPower;
	private double throwHeight;
	private double momentumFactor;

	private Redirect(Player player, LivingEntity target) {
		super(player);
		setFields();
		start();
		if (isRemoved()) {
			return;
		}

		throwTarget(target);
		LAST_ATTACKS.remove(player.getUniqueId());
		bPlayer.addCooldown(this);
		remove();
	}

	public void setFields() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);

		cooldown = config.getLong("Abilities.Chi.Redirect.Cooldown");
		damage = config.getDouble("Abilities.Chi.Redirect.Damage");
		throwPower = config.getDouble("Abilities.Chi.Redirect.ThrowPower");
		throwHeight = config.getDouble("Abilities.Chi.Redirect.ThrowHeight");
		momentumFactor = config.getDouble("Abilities.Chi.Redirect.MomentumFactor");
	}

	/**
	 * Remembers who last attacked a player, so they can be redirected.
	 */
	public static void recordAttack(Player victim, Entity attacker) {
		if (attacker != null && attacker.getEntityId() != victim.getEntityId()) {
			LAST_ATTACKS.put(victim.getUniqueId(), new Attack(attacker.getUniqueId(), System.currentTimeMillis()));
		}
	}

	/**
	 * Tries to throw whoever last attacked the player. If a target is given, only that entity can be thrown (used when
	 * the player clicks their attacker directly). Returns true if someone was thrown.
	 */
	public static boolean tryRedirect(Player player, Entity clicked) {
		BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
		CoreAbility definition = getAbility(Redirect.class);
		if (bPlayer == null || definition == null || !bPlayer.canBend(definition)) return false;

		Attack attack = LAST_ATTACKS.get(player.getUniqueId());
		if (attack == null) return false;
		if (clicked != null && !clicked.getUniqueId().equals(attack.attacker())) return false;

		ConfigurationSection config = JedCoreConfig.getConfig(player);
		if (System.currentTimeMillis() > attack.time() + config.getLong("Abilities.Chi.Redirect.Window")) return false;

		Entity attacker = Bukkit.getEntity(attack.attacker());
		double range = config.getDouble("Abilities.Chi.Redirect.Range");
		if (!(attacker instanceof LivingEntity target) || target.isDead() || target.getWorld() != player.getWorld()
				|| target.getLocation().distanceSquared(player.getLocation()) > range * range) {
			return false;
		}
		if (target instanceof Player targetPlayer && (targetPlayer.getGameMode() == GameMode.SPECTATOR || Commands.invincible.contains(targetPlayer.getName()))) {
			return false;
		}
		if (RegionProtection.isRegionProtected(player, target.getLocation(), definition)) return false;

		new Redirect(player, target);
		return true;
	}

	private void throwTarget(LivingEntity target) {
		Vector direction = player.getEyeLocation().getDirection().setY(0);
		if (direction.lengthSquared() == 0) {
			direction = target.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
		}
		direction.normalize().multiply(throwPower);

		// The faster they were coming at you, the harder they're thrown.
		Vector momentum = target.getVelocity().setY(0);
		direction.add(direction.clone().normalize().multiply(momentum.length() * momentumFactor));
		direction.setY(throwHeight);

		DamageHandler.damageEntity(target, damage, this);
		GeneralMethods.setVelocity(this, target, direction);
		new ThrownEntityTracker(this, target, player, 200L);

		Location location = target.getLocation().add(0, 1, 0);
		target.getWorld().playSound(location, Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 1, 0.8f);
		target.getWorld().spawnParticle(Particle.SWEEP_ATTACK, location, 1);
		target.getWorld().spawnParticle(Particle.CLOUD, location, 10, 0.3, 0.3, 0.3, 0.05);
	}

	public static void clear(Player player) {
		LAST_ATTACKS.remove(player.getUniqueId());
	}

	@Override
	public void progress() {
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
		return "Redirect";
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
		return "* JedCore Addon *\n" + config.getString("Abilities.Chi.Redirect.Description");
	}

	@Override
	public void load() {}

	@Override
	public void stop() {}

	@Override
	public boolean isEnabled() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return config.getBoolean("Abilities.Chi.Redirect.Enabled");
	}
}
