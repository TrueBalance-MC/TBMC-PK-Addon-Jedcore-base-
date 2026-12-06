package com.jedk1.jedcore.util;

import com.jedk1.jedcore.JedCore;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.Element.ElementType;
import com.projectkorra.projectkorra.Element.SubElement;

/**
 * Custom elements added by JedCore. This class must first be loaded after {@link JedCore#plugin} is set, since the
 * element's colors are read from JedCore's config.
 */
public final class JedCoreElements {

	/**
	 * Chiblockers trained with weapons. Granted with the bending.chi.warrior permission or /bending add warrior.
	 */
	public static final SubElement WARRIOR = new SubElement("Warrior", Element.CHI, ElementType.NO_SUFFIX, JedCore.plugin);

	private JedCoreElements() {
	}

	/**
	 * Registers the custom elements with ProjectKorra.
	 */
	public static void init() {
		// Loading the class registers the elements.
	}
}
