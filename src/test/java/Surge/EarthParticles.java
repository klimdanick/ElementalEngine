package Surge;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Particles.Particle;
import nl.klimdanick.E2.Utils.E2Color;

// Earth: pebbles and shards that tumble through the air, bounce on the floor and come to rest, brown dust
// that billows outward, and glowing spores that sway upward.
final class EarthParticles extends ElementalParticles {
	private static final E2Color DEEP = new E2Color(0.30f, 0.20f, 0.10f, 1f);
	private static final E2Color DUST = new E2Color(0.52f, 0.40f, 0.24f, 1f);
	private static final E2Color DUST_DARK = new E2Color(0.24f, 0.18f, 0.11f, 1f);
	private static final float GRAVITY = 430f;
	private static final int BOUNCES = 2;
	private static final float BOUNCE_KEEP = 0.42f, BOUNCE_FRICTION = 0.55f, SETTLE_SPEED = 16f;
	private static final float TUMBLE = 720f;
	private static final float SWAY_RATE = 9f;

	EarthParticles(int capacity, Renderer renderer, Atlas atlas, Layers layers) {
		super(Element.EARTH, capacity, renderer, atlas, layers);
	}

	// Stones rest on the floor after their bounces, so their life covers the flight plus a moment lying there.
	Bit stone(Bit b, float z, float vz) {
		boolean sharp = chance(0.35f);
		b.sprite = sharp ? shard : pebble;
		b.frame = pick(b.sprite.frameCount());
		b.shadow = true;
		b.snap = true;
		b.bounces = BOUNCES;
		b.rotation = quarterTurn();
		b.angularVelocity = jitter(TUMBLE);
		b.life = b.maxLife = Math.max(b.maxLife, airTime(z, vz, GRAVITY) * 2 + 0.5f);
		E2Color face = sharp ? element.accent : element.color;
		return b.tint(face, face, DEEP).drifting(0.3f, 0).lofted(z, vz, GRAVITY);
	}

	Bit dust(Bit b, float alpha) {
		return puff(b, DUST, DUST_DARK, alpha).drifting(3.2f, -6).sized(1f, 1.8f);
	}

	private Bit spore(Bit b) {
		Bit spore = fleck(b, element.accent, element.accent, DEEP).drifting(1, -6).glowing(5).opacity(0.8f);
		spore.wobble = 12;
		return spore;
	}

	@Override
	protected void land(Bit b) {
		if (b.bounces-- <= 0 || -b.velocity.z < SETTLE_SPEED) {
			settle(b);
			return;
		}
		b.velocity.set(b.velocity.x * BOUNCE_FRICTION, b.velocity.y * BOUNCE_FRICTION, -b.velocity.z * BOUNCE_KEEP);
		b.angularVelocity *= 0.5f;
	}

	@Override
	protected void steer(Bit b, float dt) {
		if (b.wobble != 0) b.velocity.x += cos(b.life * SWAY_RATE + b.seed) * b.wobble * dt;
	}

	@Override
	void debris(float x, float y, float angle, float speed) {
		float vx = cos(angle) * speed, vy = sin(angle) * speed;
		stone(at(x, y, vx * 0.55f, vy * 0.55f, 1), 1, range(60, 150));
		if (chance(0.3f)) dust(at(x, y, vx * 0.5f, vy * 0.5f, range(0.6f, 1f)), 0.45f);
	}

	@Override
	void wake(Particle slot, float vx, float vy, float heat) {
		float x = slot.position.x, y = slot.position.y;
		dust(prepare(slot, vx * 0.6f, vy * 0.6f, 0.5f * vary()), 0.25f + 0.1f * heat);
		float kickX = vx * 0.5f + jitter(10), kickY = vy * 0.5f + jitter(10);
		if (chance(0.18f)) stone(at(x, y, kickX, kickY, 0.8f), 3, range(10, 40));
	}

	@Override
	void ambient(float x, float y, float cx, float cy, float radius) {
		float roll = unit();
		if (roll < 0.45f) dust(at(x, y, jitter(6), -range(2, 6), range(1f, 1.5f)), 0.3f);
		else if (roll < 0.8f) spore(at(x, y, jitter(4), -range(4, 10), range(1.2f, 2f)));
		else stone(at(x, y, jitter(12), jitter(8), 0.8f), 0, range(30, 55));
	}
}
