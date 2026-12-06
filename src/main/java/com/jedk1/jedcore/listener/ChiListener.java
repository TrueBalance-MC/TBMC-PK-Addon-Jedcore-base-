package com.jedk1.jedcore.listener;

import com.jedk1.jedcore.ability.chiblocking.FocusStance;
import com.jedk1.jedcore.ability.chiblocking.Parry;
import com.jedk1.jedcore.ability.chiblocking.PressurePoint;
import com.jedk1.jedcore.ability.chiblocking.Redirect;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.util.BendingDamage;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/**
 * Combat hooks for the chi abilities that react to being attacked or to landing hits.
 */
public class ChiListener implements Listener {

	@EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
	public void onHit(EntityDamageByEntityEvent event) {
		Entity attacker = getAttacker(event.getDamager());

		// Defensive: Parry blocks melee and projectiles, FocusStance sidesteps them.
		if (event.getEntity() instanceof Player victim && !BendingDamage.isBending(event)) {
			Parry.tryParry(victim, event);
			if (event.isCancelled()) return;

			if (isMeleeOrProjectile(event) && FocusStance.trySidestep(victim, attacker)) {
				event.setCancelled(true);
				return;
			}
		}

		// Offensive: clicking whoever just attacked you with Redirect bound throws them instead of punching.
		if (event.getDamager() instanceof Player player && isMelee(event) && isBound(player, Redirect.class)) {
			if (Redirect.tryRedirect(player, event.getEntity())) {
				event.setCancelled(true);
			}
		}
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onHitLanded(EntityDamageByEntityEvent event) {
		if (!(event.getEntity() instanceof Player victim)) return;

		Entity attacker = getAttacker(event.getDamager());
		if (attacker instanceof LivingEntity && !BendingDamage.isBending(event)) {
			Redirect.recordAttack(victim, attacker);
		}

		if (event.getDamager() instanceof Player player && isMelee(event) && isBound(player, PressurePoint.class)) {
			PressurePoint.strike(player, victim);
		}
	}

	@EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
	public void onAbilityHit(AbilityDamageEntityEvent event) {
		if (event.getEntity() instanceof Player victim && event.getSource() != null && !victim.equals(event.getSource())) {
			if (FocusStance.trySidestep(victim, event.getSource())) {
				event.setCancelled(true);
			}
		}
	}

	@EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
	public void onAbilityHitLanded(AbilityDamageEntityEvent event) {
		if (event.getEntity() instanceof Player victim && event.getSource() != null) {
			Redirect.recordAttack(victim, event.getSource());
		}
	}

	private static Entity getAttacker(Entity damager) {
		if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
			return shooter;
		}
		return damager;
	}

	private static boolean isMelee(EntityDamageByEntityEvent event) {
		return !BendingDamage.isBending(event) && (event.getCause() == DamageCause.ENTITY_ATTACK || event.getCause() == DamageCause.ENTITY_SWEEP_ATTACK);
	}

	private static boolean isMeleeOrProjectile(EntityDamageByEntityEvent event) {
		return isMelee(event) || event.getCause() == DamageCause.PROJECTILE;
	}

	private static boolean isBound(Player player, Class<? extends CoreAbility> ability) {
		BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
		CoreAbility bound = bPlayer == null ? null : bPlayer.getBoundAbility();
		return bound != null && bound.getClass().equals(ability);
	}
}
