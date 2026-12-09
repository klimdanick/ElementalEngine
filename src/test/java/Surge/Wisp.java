package Surge;

import nl.klimdanick.E2.Core.Rendering.ShapeBatch;

final class Wisp extends Body {

	enum Kind { HUNTER, DRIFTER }

	private static final float FLEE_RADIUS = 110;
	private static final float FLEE_ACCELERATION = 130;
	private static final float WANDER_ACCELERATION = 45;
	private static final float SPAWN_FLASH = 0.15f;

	final Element element;
	final Kind kind;
	float trail;
	private final float pace;
	private final float phase;
	private float age;
	private boolean prey, threat;

	Wisp(float x, float y, Element element, Kind kind, float pace, float phase) {
		super(x, y, 5.5f, 1f, kind == Kind.DRIFTER ? 0.15f : 2.3f);
		this.element = element;
		this.kind = kind;
		this.pace = pace;
		this.phase = phase;
	}

	void think(Player player, float dt) {
		age += dt;
		prey = !player.dead && player.element.beats() == element;
		threat = !player.dead && element.beats() == player.element;
		if (kind == Kind.DRIFTER) {
			cruise();
			return;
		}
		if (player.dead) return;
		float dx = player.x() - x();
		float dy = player.y() - y();
		float distance = (float) Math.hypot(dx, dy);
		if (distance < 0.001f) return;
		if (prey && distance > FLEE_RADIUS) {
			wanderToOpenGround();
			return;
		}
		dx /= distance;
		dy /= distance;
		// Fleeing stays well below the slowest element's top speed, so prey can always be caught.
		float force = prey ? Math.min(pace * 0.65f, FLEE_ACCELERATION) : pace;
		float toward = prey ? -1f : 1f;
		float wobble = (float) Math.sin(age * 3 + phase) * 0.45f;
		accelerate((dx * toward - dy * wobble) * force, (dy * toward + dx * wobble) * force);
	}

	// Idle prey would otherwise settle in a far corner and stall the end of a wave.
	private void wanderToOpenGround() {
		float dx = World.CENTER_X - x();
		float dy = World.CENTER_Y - y();
		float distance = (float) Math.hypot(dx, dy);
		if (distance < 30) return;
		accelerate(dx / distance * WANDER_ACCELERATION, dy / distance * WANDER_ACCELERATION);
	}

	private void cruise() {
		float speed = speed();
		if (speed < 1) {
			setVelocity((float) Math.cos(phase) * pace, (float) Math.sin(phase) * pace);
		} else if (speed < pace) {
			accelerate(vx() / speed * 200, vy() / speed * 200);
		}
	}

	@Override
	float wallRestitution() {
		return kind == Kind.DRIFTER ? 1f : super.wallRestitution();
	}

	@Override
	void draw(ShapeBatch batch, float time) {
		float flicker = 1 + 0.2f * (float) Math.sin(time * 10 + phase);
		float glow = kind == Kind.DRIFTER ? 0.32f : 0.16f;
		if (threat) {
			float pulse = 0.25f + 0.2f * (float) Math.sin(time * 9);
			batch.circle(drawX, drawY, radius + 4 * flicker, Palette.alpha(Palette.DANGER, pulse));
		}
		batch.circle(drawX, drawY, radius + 2.5f * flicker, Palette.alpha(element.color, glow));
		if (prey) batch.circle(drawX, drawY, radius + 1.2f, Palette.alpha(Palette.WHITE, 0.55f));
		batch.circle(drawX, drawY, radius, element.color);
		Icons.draw(batch, element, drawX, drawY, 1, Palette.INK);
		if (age < SPAWN_FLASH) batch.circle(drawX, drawY, radius, Palette.alpha(Palette.WHITE, 1 - age / SPAWN_FLASH));
	}
}
