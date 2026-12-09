package Surge;

final class Caster extends Enemy {
	static final float CHARGE_TIME = 0.6f;
	private static final float NEAR = 90, FAR = 140;

	private float reload, charge = -1;

	Caster(float x, float y, Element element, float pace, float phase) {
		super(x, y, 6.5f, 1.5f, 2.6f, element, 1, pace, phase);
		reload = 1.2f + phase % 1;
	}

	@Override
	void behave(World world, float h) {
		Player player = world.player;
		if (player.dead) return;
		float distance = distanceTo(player);
		float force = force() * 0.7f;
		if (prey || distance < NEAR) pushAway(player.x(), player.y(), prey ? force * 1.1f : force);
		else if (distance > FAR) seek(player.x(), player.y(), force, 0);
		else strafe(player, force * 0.6f);
		aim(world, h);
	}

	private void strafe(Player player, float force) {
		float dx = player.x() - x(), dy = player.y() - y();
		float distance = Math.max(0.001f, (float) Math.hypot(dx, dy));
		float side = Math.sin(phase) > 0 ? 1 : -1;
		accelerate(-dy / distance * force * side, dx / distance * force * side);
	}

	private void aim(World world, float h) {
		if (charge >= 0) {
			charge += h;
			if (charge >= CHARGE_TIME) {
				charge = -1;
				shoot(world);
			}
			return;
		}
		reload -= h;
		if (reload <= 0 && age > 1) {
			charge = 0;
			reload = Math.max(1.3f, 2.8f - 0.06f * world.wave());
		}
	}

	private void shoot(World world) {
		Player player = world.player;
		float dx = player.x() - x(), dy = player.y() - y();
		double angle = Math.atan2(dy, dx);
		int shots = world.wave() >= 9 ? 3 : 1;
		for (int i = 0; i < shots; i++) {
			double spread = (i - (shots - 1) / 2.0) * 0.28;
			world.fireBolt(element, x(), y(), angle + spread, world.boltSpeed());
		}
	}

	boolean charging() {
		return charge >= 0;
	}

	@Override
	int score() {
		return 80;
	}

	@Override
	int frame(float time) {
		return charging() ? 3 : (int) (time * 6 + phase) % 3;
	}

	@Override
	void draw(Gfx g, float time) {
		super.draw(g, time);
		if (charging()) {
			float t = charge / CHARGE_TIME;
			g.fx().glow(element.accent, drawX, drawY, 8 + 14 * t, 0.4f + 0.6f * t);
		}
	}

	@Override
	Atlas.Sprite sprite(Sprites sprites) {
		return sprites.caster[element.ordinal()];
	}
}
