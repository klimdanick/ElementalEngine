package Surge;

import nl.klimdanick.E2.Utils.E2Color;

abstract class Enemy extends Body {
	static final float SPAWN_GRACE = 0.35f;
	private static final float HIT_GUARD = 0.3f;
	private static final float HAZARD_MARGIN = 14;

	Element element;
	int hp, power;
	float age, stun, slow, hitFlash, hitGuard, trail;
	boolean prey, threat;
	final float pace, phase;

	Enemy(float x, float y, float radius, float mass, float damping, Element element, int hp, float pace, float phase) {
		super(x, y, radius, mass, damping);
		this.element = element;
		this.hp = hp;
		this.pace = pace;
		this.phase = phase;
	}

	final void think(World world, float h) {
		age += h;
		stun = Math.max(0, stun - h);
		slow = Math.max(0, slow - h);
		hitFlash = Math.max(0, hitFlash - h);
		hitGuard = Math.max(0, hitGuard - h);
		Player player = world.player;
		prey = !player.dead && player.element.beats() == element;
		threat = !player.dead && element.beats() == player.element;
		if (stun > 0) return;
		behave(world, h);
		avoidHazards(world);
	}

	abstract void behave(World world, float h);

	abstract Atlas.Sprite sprite(Sprites sprites);

	boolean canHurt() {
		return stun <= 0 && age > SPAWN_GRACE;
	}

	boolean stunnable() {
		return true;
	}

	int score() {
		return 50;
	}

	boolean killedBy(int amount) {
		if (hitGuard > 0) return false;
		hp -= amount;
		hitFlash = 0.15f;
		hitGuard = HIT_GUARD;
		return hp <= 0;
	}

	void empower() {
		power++;
		hp++;
	}

	float force() {
		return pace * (slow > 0 ? 0.45f : 1f) * (1 + 0.2f * power);
	}

	final void seek(float x, float y, float force, float wobble) {
		float dx = x - x(), dy = y - y();
		float distance = (float) Math.hypot(dx, dy);
		if (distance < 0.001f) return;
		dx /= distance;
		dy /= distance;
		float w = wobble * (float) Math.sin(age * 3 + phase);
		accelerate((dx - dy * w) * force, (dy + dx * w) * force);
	}

	private void avoidHazards(World world) {
		for (Hazard hazard : world.hazards) {
			if (hazard.playerMade || hazard.element.beats() != element) continue;
			float reach = hazard.radius + HAZARD_MARGIN;
			if (distanceTo(hazard) < reach) pushAway(hazard.x(), hazard.y(), 140);
		}
	}

	final void pushAway(float x, float y, float acceleration) {
		float dx = x() - x, dy = y() - y;
		float distance = Math.max(0.001f, (float) Math.hypot(dx, dy));
		accelerate(dx / distance * acceleration, dy / distance * acceleration);
	}

	int frame(float time) {
		return (int) (time * 8 + phase * 3);
	}

	float rotation() {
		return 0;
	}

	@Override
	void draw(Gfx g, float time) {
		Sprites s = g.sprites();
		Atlas.Sprite sprite = sprite(s);
		g.shadow(drawX, drawY + radius, radius * 2);
		g.fx().glow(element.color, drawX, drawY, radius * 2.6f, 0.35f + 0.1f * power);
		if (threat && canHurt()) {
			float pulse = 0.45f + 0.25f * (float) Math.sin(time * 9 + phase);
			g.fx().glow(Palette.DANGER, drawX, drawY, radius * 2.4f, pulse);
		}
		float jitter = stun > 0 ? 0 : (float) Math.sin(time * 6 + phase);
		float x = drawX, y = drawY - 1 + jitter * 0.8f;
		float spawn = Math.min(1, age / SPAWN_GRACE);
		float scale = 0.4f + 0.6f * spawn;
		sprite.draw(g.layers().actors, frame(time), x, y, scale, rotation(), bodyTint(s));
		if (hitFlash > 0 || spawn < 1) {
			float flash = Math.max(hitFlash / 0.15f, 1 - spawn);
			sprite.draw(g.layers().glow, frame(time), x, y, scale, rotation(), s.white(flash));
		}
		if (prey) {
			float ring = radius * 2 + 6 + (float) Math.sin(time * 7) * 1.5f;
			s.ring.drawSized(g.layers().actors, 0, x, y, ring, ring, 0, s.white(0.55f));
		}
		if (power > 0) {
			float halo = radius * 2 + 10;
			s.ring.drawSized(g.layers().glow, 0, x, y, halo, halo, time * 90, s.tint(element.accent, 0.5f));
		}
		if (stun > 0) drawStun(g, x, y, time);
	}

	E2Color bodyTint(Sprites s) {
		return s.white(1);
	}

	private void drawStun(Gfx g, float x, float y, float time) {
		Atlas.Sprite dot = g.sprites().dot;
		for (int i = 0; i < 3; i++) {
			double angle = time * 6 + i * Math.PI * 2 / 3;
			float sx = x + (float) Math.cos(angle) * (radius + 2);
			float sy = y - radius - 2 + (float) Math.sin(angle) * 2;
			dot.draw(g.layers().glow, 0, sx, sy, g.sprites().tint(1f, 0.95f, 0.5f, 0.9f));
		}
	}
}
