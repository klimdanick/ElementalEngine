package Surge;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Particles.Particle;
import nl.klimdanick.E2.Utils.E2Color;

// Air: pale additive streaks and swirls that curve, flutter and spiral; over a hazard they are drawn into a vortex.
final class AirParticles extends ElementalParticles {
	private static final E2Color DEEP = new E2Color(0.32f, 0.58f, 0.68f, 1f);
	private static final float FLUTTER = 3f, FLUTTER_RATE = 11f;
	// A pull a little stronger than a circular orbit needs makes particles spiral inward instead of circling.
	private static final float VORTEX_PULL = 1.4f;

	AirParticles(int capacity, Renderer renderer, Atlas atlas, Layers layers) {
		super(Element.AIR, capacity, renderer, atlas, layers);
	}

	Bit gust(Bit b) {
		Bit gust = dash(b, HOT, element.accent, element.color);
		gust.wobble = FLUTTER;
		return gust;
	}

	Bit swirl(Bit b, float curl) {
		return eddy(b, element.accent, element.color, DEEP, curl);
	}

	@Override
	protected void steer(Bit b, float dt) {
		if (b.wobble != 0) turn(b.velocity, sin(b.life * FLUTTER_RATE + b.seed) * b.wobble * dt);
	}

	@Override
	void debris(float x, float y, float angle, float speed) {
		float vx = cos(angle) * speed, vy = sin(angle) * speed;
		if (chance(0.35f)) swirl(at(x, y, vx * 0.7f, vy * 0.7f, range(0.4f, 0.7f)), jitter(6));
		else gust(at(x, y, vx * 1.4f, vy * 1.4f, range(0.25f, 0.4f))).curling(jitter(4));
	}

	@Override
	void wake(Particle slot, float vx, float vy, float heat) {
		float x = slot.position.x, y = slot.position.y;
		gust(prepare(slot, vx, vy, 0.2f + 0.1f * heat)).curling(jitter(2.5f));
		if (chance(0.15f)) swirl(at(x, y, vx * 0.5f, vy * 0.5f, range(0.35f, 0.55f)), jitter(5));
	}

	@Override
	void ambient(float x, float y, float cx, float cy, float radius) {
		float a = angle(), r = radius * range(0.8f, 1f), speed = range(50, 80);
		float c = cos(a), s = sin(a);
		Bit b = at(cx + c * r, cy + s * r, -s * speed, c * speed, range(0.5f, 0.8f));
		if (chance(0.25f)) swirl(b, 3);
		else gust(b);
		b.drifting(0, 0).pulledTo(cx, cy, VORTEX_PULL * speed * speed / r);
	}
}
