package Surge;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Particles.Particle;
import nl.klimdanick.E2.Utils.E2Color;

// Flames: embers that rise, sway and flicker while shrinking through their frames, cinders that streak out,
// and dark soot puffs that drift upward.
final class FireParticles extends ElementalParticles {
	private static final E2Color DEEP = new E2Color(0.42f, 0.07f, 0.05f, 1f);
	private static final E2Color SOOT = new E2Color(0.20f, 0.13f, 0.12f, 1f);
	private static final E2Color ASH = new E2Color(0.05f, 0.04f, 0.05f, 1f);
	private static final float RISE = -70f;
	private static final float SWAY = 40f, SWAY_RATE = 9f;

	FireParticles(int capacity, Renderer renderer, Atlas atlas, Layers layers) {
		super(Element.FIRE, capacity, renderer, atlas, layers);
	}

	Bit ember(Bit b) {
		b.sprite = ember;
		b.anim = Anim.LIFE;
		b.flicker = true;
		b.wobble = SWAY;
		return b.tint(element.accent, element.color, DEEP).drifting(1.6f, RISE).glowing(9);
	}

	Bit cinder(Bit b) {
		return dash(b, HOT, element.accent, element.color).drifting(5, 0).glowing(6);
	}

	Bit soot(Bit b, float alpha) {
		return puff(b, SOOT, ASH, alpha);
	}

	private Bit bubble(Bit b) {
		Bit bubble = fleck(b, element.accent, element.color, DEEP).sized(1f, 2f).glowing(6);
		bubble.tail = null;
		return bubble;
	}

	@Override
	protected void steer(Bit b, float dt) {
		if (b.wobble != 0) b.velocity.x += cos(b.life * SWAY_RATE + b.seed) * b.wobble * dt;
	}

	@Override
	void debris(float x, float y, float angle, float speed) {
		float vx = cos(angle) * speed, vy = sin(angle) * speed;
		float life = range(0.45f, 0.85f);
		if (chance(0.3f)) cinder(at(x, y, vx * 1.6f, vy * 1.6f, life * 0.4f));
		else ember(at(x, y, vx, vy, life));
		if (chance(0.12f)) soot(at(x, y, vx * 0.3f, vy * 0.3f, range(0.8f, 1.2f)), 0.4f);
	}

	@Override
	void wake(Particle slot, float vx, float vy, float heat) {
		float x = slot.position.x, y = slot.position.y;
		Bit b = ember(prepare(slot, vx, vy, (0.25f + 0.2f * heat) * vary()));
		if (heat < 1) b.startingAt(1);
		if (chance(0.1f * heat)) soot(at(x, y - 2, vx * 0.5f, vy * 0.5f - 8, range(0.6f, 0.9f)), 0.35f);
	}

	@Override
	void ambient(float x, float y, float cx, float cy, float radius) {
		float roll = unit();
		if (roll < 0.45f) ember(at(x, y, jitter(6), -range(10, 30), range(0.6f, 1f))).startingAt(1);
		else if (roll < 0.62f) soot(at(x, y, jitter(4), -range(6, 14), range(1f, 1.6f)), 0.3f);
		else bubble(at(x, y, 0, 0, range(0.3f, 0.5f)));
	}
}
