package Surge;

import nl.klimdanick.E2.Utils.E2Color;

final class Palette {
	static final E2Color FLOOR = new E2Color(0.055f, 0.060f, 0.100f, 1f);
	static final E2Color GRID = new E2Color(0.085f, 0.090f, 0.145f, 1f);
	static final E2Color BORDER = new E2Color(0.30f, 0.30f, 0.42f, 1f);
	static final E2Color STONE = new E2Color(0.30f, 0.28f, 0.34f, 1f);
	static final E2Color STONE_LIGHT = new E2Color(0.46f, 0.44f, 0.52f, 1f);
	static final E2Color INK = new E2Color(0.04f, 0.04f, 0.07f, 1f);
	static final E2Color BAR = new E2Color(0.03f, 0.03f, 0.06f, 0.92f);
	static final E2Color TEXT = new E2Color(0.92f, 0.94f, 1.00f, 1f);
	static final E2Color DIM = new E2Color(0.55f, 0.58f, 0.72f, 1f);
	static final E2Color DANGER = new E2Color(0.95f, 0.25f, 0.30f, 1f);
	static final E2Color WHITE = new E2Color(1f, 1f, 1f, 1f);

	private Palette() {}

	static E2Color alpha(E2Color c, float a) {
		return new E2Color(c.r, c.g, c.b, a);
	}

	static E2Color mix(E2Color from, E2Color to, float t, float a) {
		return new E2Color(lerp(from.r, to.r, t), lerp(from.g, to.g, t), lerp(from.b, to.b, t), a);
	}

	static float lerp(float from, float to, float t) {
		return from + (to - from) * t;
	}
}
