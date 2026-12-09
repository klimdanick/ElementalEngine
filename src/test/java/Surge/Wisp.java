package Surge;

class Wisp extends Enemy {
	private static final float FLEE_RADIUS = 110;
	private static final float FLEE_ACCELERATION = 130;
	private static final float WANDER_ACCELERATION = 45;

	final boolean drifter;

	Wisp(float x, float y, Element element, boolean drifter, float pace, float phase) {
		super(x, y, 5.5f, 1f, drifter ? 0.15f : 2.3f, element, 1, pace, phase);
		this.drifter = drifter;
	}

	@Override
	void behave(World world, float h) {
		if (drifter) {
			cruise();
			return;
		}
		Player player = world.player;
		if (player.dead) return;
		float distance = distanceTo(player);
		if (prey && distance > FLEE_RADIUS) {
			// Idle prey would otherwise settle in a far corner and stall the end of a wave.
			float cx = Arena.CENTER_X, cy = Arena.CENTER_Y;
			if (distanceTo(cx, cy) > 30) seek(cx, cy, WANDER_ACCELERATION, 0);
		} else if (prey) {
			// Fleeing stays well below the slowest element's top speed, so prey can always be caught.
			pushAway(player.x(), player.y(), Math.min(force() * 0.65f, FLEE_ACCELERATION));
		} else {
			seek(player.x(), player.y(), force(), 0.45f);
		}
	}

	private void cruise() {
		float speed = speed();
		float target = force() * 0.4f;
		if (speed < 1) {
			setVelocity((float) Math.cos(phase) * target, (float) Math.sin(phase) * target);
		} else if (speed < target) {
			accelerate(vx() / speed * 200, vy() / speed * 200);
		}
	}

	@Override
	float wallRestitution() {
		return drifter ? 1f : super.wallRestitution();
	}

	@Override
	Atlas.Sprite sprite(Sprites sprites) {
		return sprites.wisp[element.ordinal()];
	}
}
