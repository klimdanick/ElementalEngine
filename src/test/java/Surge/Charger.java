package Surge;

final class Charger extends Enemy {
	enum State { STALK, WIND_UP, CHARGE, RECOVER }

	static final float WIND_UP_TIME = 0.75f;
	private static final float CHARGE_TIME = 0.6f;
	private static final float RECOVER_TIME = 0.9f;
	private static final float RANGE = 105;

	State state = State.STALK;
	float aimX = 1, aimY;
	private float timer;

	Charger(float x, float y, Element element, float pace, float phase) {
		super(x, y, 6.5f, 1.3f, 2.2f, element, 1, pace, phase);
	}

	@Override
	void behave(World world, float h) {
		Player player = world.player;
		timer += h;
		switch (state) {
			case STALK -> stalk(player);
			case WIND_UP -> {
				lockOn(player);
				if (timer >= WIND_UP_TIME) enter(State.CHARGE);
			}
			case CHARGE -> {
				float speed = Math.min(330, force() * 1.6f + 40);
				setVelocity(aimX * speed, aimY * speed);
				if (timer >= CHARGE_TIME) enter(State.RECOVER);
			}
			case RECOVER -> {
				if (timer >= RECOVER_TIME) enter(State.STALK);
			}
		}
	}

	private void stalk(Player player) {
		if (player.dead) return;
		if (prey) {
			pushAway(player.x(), player.y(), force() * 0.6f);
			return;
		}
		seek(player.x(), player.y(), force() * 0.7f, 0.3f);
		if (age > 1 && distanceTo(player) < RANGE) {
			lockOn(player);
			enter(State.WIND_UP);
		}
	}

	private void lockOn(Player player) {
		float dx = player.x() - x(), dy = player.y() - y();
		float distance = Math.max(0.001f, (float) Math.hypot(dx, dy));
		aimX = dx / distance;
		aimY = dy / distance;
	}

	private void enter(State next) {
		state = next;
		timer = 0;
	}

	// A charge that slams into a wall or pillar ends there instead of grinding along it.
	@Override
	void onStaticContact() {
		if (state == State.CHARGE) enter(State.RECOVER);
	}

	@Override
	boolean canHurt() {
		return super.canHurt() && state != State.RECOVER;
	}

	float windUp() {
		return state == State.WIND_UP ? timer / WIND_UP_TIME : 0;
	}

	@Override
	int score() {
		return 80;
	}

	@Override
	float rotation() {
		return (float) Math.toDegrees(Math.atan2(aimY, aimX));
	}

	@Override
	int frame(float time) {
		return switch (state) {
			case WIND_UP -> 2 + (int) (time * 20) % 2;
			case CHARGE -> 3;
			default -> (int) (time * 6 + phase) % 2;
		};
	}

	@Override
	void draw(Gfx g, float time) {
		if (state == State.WIND_UP) drawAim(g);
		super.draw(g, time);
	}

	private void drawAim(Gfx g) {
		float t = windUp();
		Atlas.Sprite dot = g.sprites().dot;
		for (int i = 2; i < 20; i++) {
			float d = i * 6 * Math.min(1, t * 1.5f);
			float alpha = (1 - i / 20f) * (0.55f + 0.45f * t);
			float x = drawX + aimX * d, y = drawY + aimY * d;
			dot.draw(g.layers().ground, 0, x, y, g.sprites().tint(Palette.DANGER, alpha));
			dot.draw(g.layers().glow, 0, x, y, g.sprites().tint(Palette.DANGER, alpha * 0.6f));
		}
	}

	@Override
	Atlas.Sprite sprite(Sprites sprites) {
		return sprites.charger[element.ordinal()];
	}
}
