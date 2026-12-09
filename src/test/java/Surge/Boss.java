package Surge;

import nl.klimdanick.E2.Utils.E2Color;

final class Boss extends Enemy {
	static final float SHIFT_PERIOD = 7f;
	static final float SHIFT_WARNING = 1.2f;
	private static final float ORBIT = 70;

	final int tier;
	final int maxHp;
	private float shiftClock, volleyClock, summonClock, spiralClock, spiralAngle;
	private int volleys;

	Boss(float x, float y, Element element, int tier, float phase) {
		super(x, y, 17, 40f, 3f, element, 14 + 6 * tier, 60 + 10 * tier, phase);
		this.tier = tier;
		this.maxHp = hp;
		volleyClock = 2f;
		summonClock = 5f;
	}

	@Override
	void behave(World world, float h) {
		drift(world, h);
		shiftClock += h;
		if (shiftClock >= SHIFT_PERIOD) {
			shiftClock = 0;
			element = pickElement(world);
			world.fx.elementSwitch(element, x(), y());
			world.fx.shockwave(element, x(), y(), 60);
		}
		volleyClock -= h;
		if (volleyClock <= 0) volley(world);
		summonClock -= h;
		if (summonClock <= 0) {
			summonClock = Math.max(5f, 9f - tier);
			world.summonAround(this, 2 + tier);
		}
		if (spiralClock > 0) spiral(world, h);
	}

	private void drift(World world, float h) {
		double angle = age * 0.35 + phase;
		float tx = Arena.CENTER_X + (float) Math.cos(angle) * ORBIT * 1.6f;
		float ty = Arena.CENTER_Y + (float) Math.sin(angle) * ORBIT * 0.7f;
		seek(tx, ty, force(), 0);
		Player player = world.player;
		if (!player.dead && distanceTo(player) < 140) seek(player.x(), player.y(), force() * 0.4f, 0);
	}

	// Never shifting to the element that the player currently beats keeps the fight from being won by standing still.
	private Element pickElement(World world) {
		Element current = element;
		Element next = current.next();
		if (next == world.player.element.beats()) next = next.next();
		return next == current ? current.next() : next;
	}

	private void volley(World world) {
		volleys++;
		boolean enraged = hp * 2 < maxHp;
		volleyClock = Math.max(1.8f, 3.4f - 0.3f * tier) * (enraged ? 0.75f : 1f);
		if (enraged && volleys % 2 == 0) {
			spiralClock = 1.6f;
			return;
		}
		int count = 10 + 2 * tier;
		double offset = volleys * 0.3;
		for (int i = 0; i < count; i++) {
			double angle = offset + i * Math.PI * 2 / count;
			world.fireBolt(element, x(), y(), angle, world.boltSpeed() * 0.85f);
		}
		world.fx.shockwave(element, x(), y(), 30);
	}

	private void spiral(World world, float h) {
		float before = spiralClock;
		spiralClock -= h;
		float interval = 0.09f;
		if ((int) (before / interval) != (int) (Math.max(0, spiralClock) / interval)) {
			spiralAngle += 0.55f;
			for (int arm = 0; arm < 2; arm++) {
				double angle = spiralAngle + arm * Math.PI;
				world.fireBolt(element, x(), y(), angle, world.boltSpeed() * 0.8f);
			}
		}
	}

	boolean shiftWarning() {
		return shiftClock > SHIFT_PERIOD - SHIFT_WARNING;
	}

	@Override
	boolean stunnable() {
		return false;
	}

	@Override
	boolean killedBy(int amount) {
		boolean fatal = super.killedBy(amount);
		if (!fatal) hitGuard = 0.45f;
		return fatal;
	}

	@Override
	int score() {
		return 2500 * (tier + 1);
	}

	@Override
	int frame(float time) {
		return (int) (time * 6);
	}

	@Override
	Atlas.Sprite sprite(Sprites sprites) {
		return sprites.boss;
	}

	@Override
	E2Color bodyTint(Sprites s) {
		E2Color c = element.color;
		if (shiftWarning() && ((int) (age * 10)) % 2 == 0) c = Palette.WHITE;
		return s.tint(c, 1);
	}

	@Override
	void draw(Gfx g, float time) {
		g.fx().glow(element.accent, drawX, drawY, 70, 0.35f + 0.1f * (float) Math.sin(time * 4));
		super.draw(g, time);
	}
}
