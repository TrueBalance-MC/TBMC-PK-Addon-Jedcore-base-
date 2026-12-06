package com.jedk1.jedcore.ability.chiblocking;

import com.jedk1.jedcore.JedCore;
import com.jedk1.jedcore.configuration.JedCoreConfig;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.BendingDamage;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/**
 * Tap sneak to raise your guard for a moment. The next melee hit or projectile from in front of you is blocked, and a
 * melee attacker is staggered. A successful parry has a shorter cooldown than a missed one.
 */
public class Parry extends ChiAbility implements AddonAbility {

	@Attribute(Attribute.COOLDOWN)
	private long cooldown;
	private long successCooldown;
	// The guard window. Named so Negative Jing lengthens it.
	@Attribute(Attribute.DURATION)
	private long duration;
	private double maxAngle;
	@Attribute(Attribute.KNOCKBACK)
	private double staggerKnockback;
	private long staggerDuration;
	private int staggerSlowness;

	private boolean success;

	public Parry(Player player) {
		super(player);
		if (hasAbility(player, Parry.class) || !bPlayer.canBend(this)) {
			return;
		}

		setFields();
		start();
		if (!isRemoved()) {
			player.getWorld().playSound(player.getLocation(), Sound.ITEM_ARMOR_EQUIP_IRON, 0.8f, 1.6f);
		}
	}

	public void setFields() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);

		cooldown = config.getLong("Abilities.Chi.Parry.Cooldown");
		successCooldown = config.getLong("Abilities.Chi.Parry.SuccessCooldown");
		duration = config.getLong("Abilities.Chi.Parry.Window");
		maxAngle = config.getDouble("Abilities.Chi.Parry.MaxAngle");
		staggerKnockback = config.getDouble("Abilities.Chi.Parry.Stagger.Knockback");
		staggerDuration = config.getLong("Abilities.Chi.Parry.Stagger.Duration");
		staggerSlowness = config.getInt("Abilities.Chi.Parry.Stagger.Slowness");
	}

	@Override
	public void progress() {
		if (!player.isOnline() || player.isDead() || System.currentTimeMillis() > getStartTime() + duration) {
			remove();
			return;
		}
		player.getWorld().spawnParticle(Particle.ENCHANTED_HIT, player.getEyeLocation().add(player.getEyeLocation().getDirection().multiply(0.7)), 2, 0.2, 0.2, 0.2, 0);
	}

	/**
	 * Called when a player is hit. Blocks the hit if they're parrying and it's a melee attack or a projectile coming
	 * from in front of them. Bending damage can't be parried.
	 */
	public static void tryParry(Player victim, EntityDamageByEntityEvent event) {
		Parry parry = getAbility(victim, Parry.class);
		if (parry == null || parry.success || BendingDamage.isBending(event)) return;

		DamageCause cause = event.getCause();
		boolean melee = cause == DamageCause.ENTITY_ATTACK || cause == DamageCause.ENTITY_SWEEP_ATTACK;
		boolean projectile = cause == DamageCause.PROJECTILE && event.getDamager() instanceof Projectile;
		if (!melee && !projectile) return;
		if (!parry.isInFront(event.getDamager())) return;

		event.setCancelled(true);
		parry.success = true;

		Location location = victim.getEyeLocation();
		victim.getWorld().playSound(location, Sound.ITEM_SHIELD_BLOCK, 1, 1.2f);
		victim.getWorld().playSound(location, Sound.BLOCK_ANVIL_LAND, 0.3f, 2f);
		victim.getWorld().spawnParticle(Particle.CRIT, location.add(location.getDirection().multiply(0.8)), 15, 0.3, 0.3, 0.3, 0.2);

		if (event.getDamager() instanceof Projectile thrown) {
			thrown.remove();
		} else if (event.getDamager() instanceof LivingEntity attacker) {
			parry.stagger(attacker);
		}
		parry.remove();
	}

	private boolean isInFront(Entity source) {
		Vector look = player.getEyeLocation().getDirection().setY(0);
		Vector toSource = source.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
		if (look.lengthSquared() == 0 || toSource.lengthSquared() == 0) return true;
		return Math.toDegrees(look.angle(toSource)) <= maxAngle / 2;
	}

	private void stagger(LivingEntity attacker) {
		Vector away = attacker.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
		if (away.lengthSquared() > 0) {
			GeneralMethods.setVelocity(this, attacker, away.normalize().multiply(staggerKnockback).setY(0.25));
		}
		attacker.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (staggerDuration / 50), staggerSlowness - 1));
		attacker.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, (int) (staggerDuration / 50), 0));
	}

	@Override
	public void remove() {
		super.remove();
		bPlayer.addCooldown(this, success ? successCooldown : cooldown);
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
		return "Parry";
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
		return "* JedCore Addon *\n" + config.getString("Abilities.Chi.Parry.Description");
	}

	@Override
	public void load() {}

	@Override
	public void stop() {}

	@Override
	public boolean isEnabled() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return config.getBoolean("Abilities.Chi.Parry.Enabled");
	}
}
