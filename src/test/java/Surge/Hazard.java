package Surge;

final class Hazard extends Body {
	static final float MIN_RADIUS = 7;

	final Element element;
	final boolean playerMade;
	float age, life;

	private Hazard(Element element, float x, float y, float radius, boolean playerMade, float life) {
		super(x, y, radius, 1, 0);
		makeStatic();
		this.element = element;
		this.playerMade = playerMade;
		this.life = life;
	}

	static Hazard pool(Element element, float x, float y, float radius) {
		return new Hazard(element, x, y, radius, false, Float.POSITIVE_INFINITY);
	}

	static Hazard flame(float x, float y) {
		return new Hazard(Element.FIRE, x, y, 7, true, 2.6f);
	}

	@Override
	boolean sensor() {
		return true;
	}

	// The collision system reports any overlap with the rim; a pool only takes hold once a body is mostly inside it.
	boolean covers(Body body) {
		return body.distanceTo(this) < radius + body.radius * 0.3f;
	}

	boolean shrunkAwayBy(float amount) {
		radius -= amount;
		if (radius < MIN_RADIUS) dead = true;
		return dead;
	}

	void tick(float dt) {
		age += dt;
		if (age >= life) dead = true;
	}

	float fade() {
		float spawn = Math.min(1, age / 0.4f);
		float expire = playerMade ? Math.min(1, (life - age) / 0.6f) : 1;
		return Math.max(0, Math.min(spawn, expire));
	}

	@Override
	void draw(Gfx g, float time) {
		Sprites s = g.sprites();
		float size = radius * 2 * (0.6f + 0.4f * Math.min(1, age / 0.4f));
		int frame = (int) (time * 5 + x());
		s.hazard[element.ordinal()].drawSized(g.layers().ground, frame, x(), y(), size, size, 0, s.white(fade()));
		float light = element == Element.FIRE ? 0.45f : 0.2f;
		g.fx().glow(element.color, x(), y(), radius * 1.6f, light * fade());
	}
}
