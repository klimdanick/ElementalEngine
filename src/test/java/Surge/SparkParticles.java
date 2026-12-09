package Surge;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Utils.E2Color;

// Element-neutral light: sparks that burn down to a single pixel, streaks pointing along their flight,
// twinkling stars and glowing motes. Used for hits, deflects, pickups, heals, summons and the surge.
final class SparkParticles extends PixelParticles {
	private static final float TWINKLE_RISE = -12f;

	SparkParticles(int capacity, Renderer renderer, Atlas atlas, Layers layers) {
		super(capacity, renderer, atlas, layers);
	}

	Bit spark(Bit b, E2Color from, E2Color mid, E2Color to) {
		return glint(b, from, mid, to);
	}

	Bit spark(Bit b, Element e) {
		return glint(b, HOT, e.accent, e.color);
	}

	Bit streak(Bit b, E2Color from, E2Color mid, E2Color to) {
		return dash(b, from, mid, to);
	}

	Bit streak(Bit b, Element e) {
		return dash(b, HOT, e.accent, e.color);
	}

	Bit star(Bit b, E2Color from, E2Color to) {
		return twinkle(b, from, to);
	}

	Bit mote(Bit b, Element e) {
		return fleck(b, e.accent, e.color, e.color);
	}

	// Stars float up once their burst has slowed, so a sparkle lingers above where it happened.
	@Override
	protected void steer(Bit b, float dt) {
		if (b.sprite == star) b.velocity.y += TWINKLE_RISE * dt;
	}
}
