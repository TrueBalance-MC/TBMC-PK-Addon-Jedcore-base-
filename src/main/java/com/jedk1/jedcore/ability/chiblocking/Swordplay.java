package com.jedk1.jedcore.ability.chiblocking;

import com.jedk1.jedcore.JedCore;
import com.jedk1.jedcore.configuration.JedCoreConfig;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.command.Commands;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Sword techniques. Both require a sword in the main hand and an empty off-hand, so they can't be used by accident:
 * - Lunge: right-click while airborne to dash forward and strike the first creature in your path.
 * - Sweep: right-click while on the ground for a free swipe in front of you. It deals reduced damage and doesn't
 *   affect the lunge's cooldown.
 */
public class Swordplay extends WarriorAbility implements AddonAbility {

	private static final String SWEEP_COOLDOWN = "SwordplaySweep";

	@Attribute(Attribute.COOLDOWN)
	private long cooldown;
	@Attribute(Attribute.DAMAGE)
	private double damage;
	@Attribute(Attribute.SPEED)
	private double lungeSpeed;
	@Attribute(Attribute.KNOCKBACK)
	private double knockback;
	private long lungeDuration;
	private double sweepDamageMultiplier;
	@Attribute("Sweep" + Attribute.RADIUS)
	private double sweepRange;
	private double sweepAngle;
	private long sweepCooldown;

	private boolean lunging;
	private final Set<UUID> hit = new HashSet<>();

	private Swordplay(Player player, boolean lunge) {
		super(player);
		setFields();

		start();
		if (isRemoved()) {
			return;
		}

		if (lunge) {
			lunging = true;
			startLunge();
		} else {
			sweep();
			bPlayer.addCooldown(SWEEP_COOLDOWN, sweepCooldown);
			remove();
		}
	}

	public void setFields() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);

		cooldown = config.getLong("Abilities.Chi.Swordplay.Cooldown");
		damage = config.getDouble("Abilities.Chi.Swordplay.Damage");
		lungeSpeed = config.getDouble("Abilities.Chi.Swordplay.Lunge.Speed");
		lungeDuration = config.getLong("Abilities.Chi.Swordplay.Lunge.Duration");
		knockback = config.getDouble("Abilities.Chi.Swordplay.Lunge.Knockback");
		sweepDamageMultiplier = config.getDouble("Abilities.Chi.Swordplay.Sweep.DamageMultiplier");
		sweepRange = config.getDouble("Abilities.Chi.Swordplay.Sweep.Range");
		sweepAngle = config.getDouble("Abilities.Chi.Swordplay.Sweep.Angle");
		sweepCooldown = config.getLong("Abilities.Chi.Swordplay.Sweep.Cooldown");
	}

	/**
	 * Handles a right-click from a player with Swordplay bound.
	 */
	public static void rightClick(Player player) {
		BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
		if (bPlayer == null || hasAbility(player, Swordplay.class)) return;
		if (!Tag.ITEMS_SWORDS.isTagged(player.getInventory().getItemInMainHand().getType())) return;
		if (!player.getInventory().getItemInOffHand().getType().isAir()) return;

		CoreAbility definition = getAbility(Swordplay.class);
		if (definition == null) return;

		if (isAirborne(player)) {
			if (bPlayer.canBend(definition)) {
				new Swordplay(player, true);
			}
		} else if (bPlayer.canBendIgnoreCooldowns(definition) && !bPlayer.isOnCooldown(SWEEP_COOLDOWN)) {
			new Swordplay(player, false);
		}
	}

	private static boolean isAirborne(Player player) {
		return player.getLocation().subtract(0, 0.2, 0).getBlock().isPassable();
	}

	private void startLunge() {
		Vector direction = player.getEyeLocation().getDirection().multiply(lungeSpeed);
		GeneralMethods.setVelocity(this, player, direction);
		player.getWorld().playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_STRONG, 1, 1.2f);
	}

	@Override
	public void progress() {
		if (!lunging) {
			remove();
			return;
		}
		if (!player.isOnline() || player.isDead() || System.currentTimeMillis() > getStartTime() + lungeDuration) {
			remove();
			return;
		}

		player.setFallDistance(0);
		player.getWorld().spawnParticle(Particle.CRIT, player.getLocation().add(0, 1, 0), 3, 0.2, 0.2, 0.2, 0);

		for (Entity entity : GeneralMethods.getEntitiesAroundPoint(player.getLocation().add(0, 1, 0), 1.5)) {
			if (entity instanceof LivingEntity target && canHit(target)) {
				target.setNoDamageTicks(0);
				DamageHandler.damageEntity(target, damage, this);
				GeneralMethods.setVelocity(this, target, player.getEyeLocation().getDirection().multiply(knockback).setY(0.3));
				target.getWorld().playSound(target.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 1, 1);
				target.getWorld().spawnParticle(Particle.SWEEP_ATTACK, target.getLocation().add(0, 1, 0), 1);
				remove();
				return;
			}
		}
	}

	/**
	 * Damages everything in an arc in front of the player at a reduced rate.
	 */
	private void sweep() {
		Location eye = player.getEyeLocation();
		Vector look = eye.getDirection().setY(0).normalize();
		player.getWorld().playSound(eye, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1, 1);
		player.getWorld().spawnParticle(Particle.SWEEP_ATTACK, eye.clone().add(look.clone().multiply(1.5)).subtract(0, 0.4, 0), 1);

		for (Entity entity : GeneralMethods.getEntitiesAroundPoint(player.getLocation(), sweepRange)) {
			if (!(entity instanceof LivingEntity target) || !canHit(target)) continue;

			Vector toTarget = target.getLocation().toVector().subtract(player.getLocation().toVector()).setY(0);
			if (toTarget.lengthSquared() > 0 && Math.toDegrees(look.angle(toTarget)) > sweepAngle / 2) continue;

			DamageHandler.damageEntity(target, damage * sweepDamageMultiplier, this);
		}
	}

	private boolean canHit(LivingEntity target) {
		if (target.getEntityId() == player.getEntityId() || target instanceof ArmorStand || !hit.add(target.getUniqueId())) return false;
		if (target instanceof Player targetPlayer && (targetPlayer.getGameMode() == GameMode.SPECTATOR || Commands.invincible.contains(targetPlayer.getName()))) {
			return false;
		}
		return !RegionProtection.isRegionProtected(this, target.getLocation());
	}

	@Override
	public void remove() {
		super.remove();
		if (lunging) {
			bPlayer.addCooldown(this);
		}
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
		return "Swordplay";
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
		return "* JedCore Addon *\n" + config.getString("Abilities.Chi.Swordplay.Description");
	}

	@Override
	public void load() {}

	@Override
	public void stop() {}

	@Override
	public boolean isEnabled() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return config.getBoolean("Abilities.Chi.Swordplay.Enabled");
	}
}
