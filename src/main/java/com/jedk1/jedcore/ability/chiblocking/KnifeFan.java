package com.jedk1.jedcore.ability.chiblocking;

import com.jedk1.jedcore.JedCore;
import com.jedk1.jedcore.configuration.JedCoreConfig;
import com.jedk1.jedcore.util.ItemsAdderHook;
import com.jedk1.jedcore.util.ThrownKnife;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.util.ChatUtil;
import com.projectkorra.projectkorra.util.DamageHandler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.List;

/**
 * Throw a fan of throwing knives. Requires a stack of throwing knives in hand, and uses up the knives thrown. The
 * number of knives thrown and their damage scale with Positive Jing.
 */
public class KnifeFan extends WarriorAbility implements AddonAbility {

	@Attribute(Attribute.COOLDOWN)
	private long cooldown;
	@Attribute(Attribute.DAMAGE)
	private double damage;
	@Attribute(Attribute.SPEED)
	private double speed;
	// Named so ProjectKorra's Jing system adds knives with Positive Jing.
	@Attribute("KnifeCount")
	private int knifeCount;
	private int minimumKnives;
	private double spreadAngle;
	private int range;
	private String knifeItem;

	public KnifeFan(Player player) {
		super(player);
		if (!bPlayer.canBend(this)) {
			return;
		}

		setFields();
		ItemStack held = player.getInventory().getItemInMainHand();
		if (!ItemsAdderHook.is(held, knifeItem) || held.getAmount() < minimumKnives) {
			ChatUtil.sendActionBar(Component.text("You need a stack of at least " + minimumKnives + " throwing knives in your hand.", NamedTextColor.RED), player);
			return;
		}

		start();
		if (isRemoved()) {
			return;
		}

		throwKnives(Math.min(knifeCount, held.getAmount()));
		bPlayer.addCooldown(this);
		remove();
	}

	public void setFields() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);

		cooldown = config.getLong("Abilities.Chi.KnifeFan.Cooldown");
		damage = config.getDouble("Abilities.Chi.KnifeFan.Damage");
		speed = config.getDouble("Abilities.Chi.KnifeFan.Speed");
		knifeCount = config.getInt("Abilities.Chi.KnifeFan.Knives");
		minimumKnives = Math.max(1, config.getInt("Abilities.Chi.KnifeFan.MinimumKnives"));
		spreadAngle = config.getDouble("Abilities.Chi.KnifeFan.SpreadAngle");
		range = config.getInt("Abilities.Chi.KnifeFan.Range");
		knifeItem = config.getString("Abilities.Chi.DaggerThrow.ThrowingKnife.Item");
	}

	/**
	 * Spreads the knives evenly across a horizontal fan centered on where the player is looking.
	 */
	private void throwKnives(int amount) {
		ItemStack knife = ThrownKnife.takeFromHand(player, amount);
		if (knife == null) return;

		Location eye = player.getEyeLocation();
		int maxTicks = (int) Math.ceil(range / Math.max(0.1, speed));
		for (int i = 0; i < amount; i++) {
			double offset = amount == 1 ? 0 : -spreadAngle / 2 + spreadAngle * i / (amount - 1);
			Location aim = eye.clone();
			aim.setYaw((float) (aim.getYaw() + offset));
			Vector direction = aim.getDirection();

			Location origin = eye.clone().add(direction.clone().multiply(0.6));
			ThrownKnife.launch(this, player, knife.clone(), origin, direction.multiply(speed), maxTicks, (thrown, target) -> {
				target.setNoDamageTicks(0);
				DamageHandler.damageEntity(target, damage, this);
			});
		}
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
	public List<Location> getLocations() {
		return ThrownKnife.getLocations(this);
	}

	@Override
	public String getName() {
		return "KnifeFan";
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
		return "* JedCore Addon *\n" + config.getString("Abilities.Chi.KnifeFan.Description");
	}

	@Override
	public void load() {}

	@Override
	public void stop() {}

	@Override
	public boolean isEnabled() {
		ConfigurationSection config = JedCoreConfig.getConfig(this.player);
		return config.getBoolean("Abilities.Chi.KnifeFan.Enabled");
	}
}
