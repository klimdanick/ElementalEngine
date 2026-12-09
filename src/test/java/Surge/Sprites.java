package Surge;

import nl.klimdanick.E2.Utils.E2Color;

final class Sprites {
	final Atlas.Sprite[] player, wisp, caster, brute, charger, bolt, hazard, icon, ability;
	final Atlas.Sprite shifter, boss, shadow, essence, heart, telegraph, dot, ring, glow;
	final Atlas.Sprite floor, floorDetail, wall, pillar, heartFull, heartEmpty;

	// SpriteBatch copies colour floats as soon as a sprite is queued, so one scratch colour can be reused per call.
	private final E2Color scratch = new E2Color(1f, 1f, 1f, 1f);

	Sprites(Atlas atlas) {
		player = perElement(atlas, "player");
		wisp = perElement(atlas, "wisp");
		caster = perElement(atlas, "caster");
		brute = perElement(atlas, "brute");
		charger = perElement(atlas, "charger");
		bolt = perElement(atlas, "bolt");
		hazard = perElement(atlas, "hazard");
		icon = perElement(atlas, "icon");
		ability = perElement(atlas, "ability");
		shifter = atlas.get("shifter");
		boss = atlas.get("boss");
		shadow = atlas.get("shadow");
		essence = atlas.get("essence");
		heart = atlas.get("heart");
		telegraph = atlas.get("telegraph");
		dot = atlas.get("dot");
		ring = atlas.get("ring");
		glow = atlas.get("glow_m");
		floor = atlas.get("floor");
		floorDetail = atlas.get("floor_detail");
		wall = atlas.get("wall");
		pillar = atlas.get("pillar");
		heartFull = atlas.get("heart_full");
		heartEmpty = atlas.get("heart_empty");
	}

	private static Atlas.Sprite[] perElement(Atlas atlas, String prefix) {
		Atlas.Sprite[] sprites = new Atlas.Sprite[Element.values().length];
		for (Element e : Element.values()) sprites[e.ordinal()] = atlas.get(prefix, e);
		return sprites;
	}

	E2Color tint(float r, float g, float b, float a) {
		scratch.r = r;
		scratch.g = g;
		scratch.b = b;
		scratch.a = a;
		return scratch;
	}

	E2Color tint(E2Color c, float a) {
		return tint(c.r, c.g, c.b, a);
	}

	E2Color white(float a) {
		return tint(1, 1, 1, a);
	}
}
