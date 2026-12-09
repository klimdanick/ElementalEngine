package Surge;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Particles.Particle;
import nl.klimdanick.E2.Utils.E2Color;

// Water: drops thrown into the air that arc down onto the floor and burst into splash pixels, faint glowing
// mist, droplet motes and glints on the surface.
final class WaterParticles extends ElementalParticles {
	private static final E2Color DEEP = new E2Color(0.06f, 0.18f, 0.50f, 1f);
	private static final float GRAVITY = 300f;
	private static final float SPLASH_LIFE = 0.4f;

	WaterParticles(int capacity, Renderer renderer, Atlas atlas, Layers layers) {
		super(Element.WATER, capacity, renderer, atlas, layers);
	}

	// A drop lives until it lands, so its life is derived from its flight; the fade-out covers the last third.
	Bit drop(Bit b, float z, float vz) {
		b.sprite = drop;
		b.shadow = true;
		b.life = b.maxLife = airTime(z, vz, GRAVITY) * 1.5f + 0.1f;
		return b.tint(element.accent, element.color, element.color).lofted(z, vz, GRAVITY);
	}

	Bit mist(Bit b) {
		puff(b, element.accent, element.color, 0.16f).drifting(1.2f, -4).sized(1f, 2f).additive = true;
		return b;
	}

	Bit droplet(Bit b) {
		return fleck(b, element.accent, element.color, DEEP);
	}

	private Bit sparkle(Bit b) {
		return twinkle(b, element.accent, element.color).opacity(0.7f);
	}

	@Override
	protected void land(Bit b) {
		if (b.sprite != drop) {
			settle(b);
			return;
		}
		b.active = false;
		b.life = 0;
		splash(b.position.x, b.position.y);
	}

	private void splash(float x, float y) {
		int count = 2 + pick(2);
		for (int i = 0; i < count; i++) {
			float a = angle(), speed = range(18, 40);
			Bit b = at(x, y, cos(a) * speed, sin(a) * speed * 0.6f, SPLASH_LIFE);
			b.tint(Palette.WHITE, element.accent, element.color).drifting(2, 0).lofted(0, range(25, 45), GRAVITY);
		}
	}

	@Override
	void debris(float x, float y, float angle, float speed) {
		float vx = cos(angle) * speed, vy = sin(angle) * speed;
		drop(at(x, y, vx * 0.6f, vy * 0.6f, 1), 2, range(40, 110));
		if (chance(0.2f)) mist(at(x, y, vx * 0.4f, vy * 0.4f, range(0.6f, 1f)));
	}

	@Override
	void wake(Particle slot, float vx, float vy, float heat) {
		float x = slot.position.x, y = slot.position.y;
		droplet(prepare(slot, vx, vy, 0.35f * vary()));
		if (chance(0.22f)) drop(at(x + jitter(2), y, vx * 0.3f, vy * 0.3f, 1), 2 + 2 * heat, range(0, 20));
		if (chance(0.1f * heat)) mist(at(x, y, vx * 0.3f, vy * 0.3f, range(0.5f, 0.8f)));
	}

	@Override
	void ambient(float x, float y, float cx, float cy, float radius) {
		float roll = unit();
		if (roll < 0.4f) mist(at(x, y, jitter(5), -range(2, 8), range(1.2f, 2f)));
		else if (roll < 0.7f) drop(at(x, y, jitter(10), jitter(6), 1), 0, range(40, 70));
		else sparkle(at(x, y, 0, 0, range(0.3f, 0.5f)));
	}
}
