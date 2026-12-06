package com.jedk1.jedcore.ability.chiblocking;

import com.jedk1.jedcore.util.JedCoreElements;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.ChiAbility;
import com.projectkorra.projectkorra.ability.SubAbility;
import org.bukkit.entity.Player;

/**
 * An ability of the Warrior chi sub-element: chiblockers trained to fight with weapons.
 */
public abstract class WarriorAbility extends ChiAbility implements SubAbility {

	public WarriorAbility(Player player) {
		super(player);
	}

	@Override
	public Class<? extends ChiAbility> getParentAbility() {
		return ChiAbility.class;
	}

	@Override
	public Element getElement() {
		return JedCoreElements.WARRIOR;
	}
}
