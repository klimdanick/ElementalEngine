package Surge;

import nl.klimdanick.E2.Utils.E2Color;

enum Element {
	FIRE("FIRE", "BLAZE", 1.1f, rgb(1.00f, 0.42f, 0.10f), rgb(1.00f, 0.86f, 0.32f), 0.8f, 3.2f, 520f),
	WATER("WATER", "TIDE", 2.4f, rgb(0.18f, 0.52f, 1.00f), rgb(0.62f, 0.88f, 1.00f), 1.2f, 1.4f, 300f),
	EARTH("EARTH", "QUAKE", 3.0f, rgb(0.72f, 0.52f, 0.26f), rgb(0.52f, 0.82f, 0.30f), 4.0f, 3.6f, 330f),
	AIR("AIR", "BLINK", 1.4f, rgb(0.80f, 0.90f, 0.96f), rgb(0.55f, 1.00f, 0.85f), 0.5f, 2.8f, 620f);

	final String label, ability;
	final float abilityCooldown;
	final E2Color color, accent;
	final float mass, damping, thrust;

	Element(String label, String ability, float cooldown, E2Color color, E2Color accent, float mass, float damping, float thrust) {
		this.label = label;
		this.ability = ability;
		this.abilityCooldown = cooldown;
		this.color = color;
		this.accent = accent;
		this.mass = mass;
		this.damping = damping;
		this.thrust = thrust;
	}

	Element beats() {
		return switch (this) {
			case WATER -> FIRE;
			case FIRE -> EARTH;
			case EARTH -> AIR;
			case AIR -> WATER;
		};
	}

	Element weakTo() {
		for (Element e : values()) {
			if (e.beats() == this) return e;
		}
		throw new IllegalStateException();
	}

	Element next() {
		return values()[(ordinal() + 1) % values().length];
	}

	Element previous() {
		return values()[(ordinal() + values().length - 1) % values().length];
	}

	String action() {
		return name().toLowerCase();
	}

	private static E2Color rgb(float r, float g, float b) {
		return new E2Color(r, g, b, 1f);
	}
}
