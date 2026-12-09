package Surge;

final class Pickup extends Body {
	enum Kind { ESSENCE, HEART }

	private static final float LIFE = 8f;
	private static final float MAGNET = 42;
	static final float READY_AGE = 0.25f;

	final Kind kind;
	final Element element;
	float age;
	private final float bobPhase;

	Pickup(Kind kind, Element element, float x, float y, float vx, float vy) {
		super(x, y, 3, 0.3f, 4);
		this.kind = kind;
		this.element = element;
		setVelocity(vx, vy);
		bobPhase = x * 0.37f + y * 0.11f;
	}

	void attract(Player player, float h) {
		age += h;
		if (age > LIFE) dead = true;
		if (player.dead || age < READY_AGE) return;
		float distance = player.distanceTo(this);
		if (distance >= MAGNET || distance < 0.001f) return;
		float pull = 900 * (1 - distance / MAGNET) + 200;
		accelerate((player.x() - x()) / distance * pull, (player.y() - y()) / distance * pull);
	}

	@Override
	boolean sensor() {
		return true;
	}

	@Override
	float wallRestitution() {
		return 0.6f;
	}

	@Override
	void draw(Gfx g, float time) {
		boolean expiring = LIFE - age < 2;
		if (expiring && ((int) (age * 10)) % 2 == 0) return;
		Sprites s = g.sprites();
		float bob = (float) Math.sin(time * 6 + bobPhase) * 1.5f;
		g.shadow(drawX, drawY + 5, 7);
		if (kind == Kind.HEART) {
			g.fx().glow(Palette.DANGER, drawX, drawY, 12, 0.5f);
			s.heart.draw(g.layers().actors, (int) (time * 3), drawX, drawY - 2 + bob, s.white(1));
		} else {
			g.fx().glow(element.color, drawX, drawY, 9, 0.45f);
			s.essence.draw(g.layers().actors, (int) (time * 10), drawX, drawY - 2 + bob, s.tint(element.accent, 1));
		}
	}
}
