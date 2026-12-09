package Surge;

final class Bolt extends Body {
	private static final float RADIUS = 3.5f;
	private static final float LIFE = 4.5f;

	final Element element;
	float age;
	boolean friendly, hitWall;

	Bolt(Element element, float x, float y, double angle, float speed) {
		super(x, y, RADIUS, 0.2f, 0);
		this.element = element;
		setVelocity((float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed);
	}

	void age(float h) {
		age += h;
		if (age > LIFE) dead = true;
	}

	@Override
	boolean sensor() {
		return true;
	}

	@Override
	void onStaticContact() {
		hitWall = true;
		dead = true;
	}

	void redirect(float dirX, float dirY, float speedScale) {
		float speed = speed() * speedScale;
		float length = Math.max(0.001f, (float) Math.hypot(dirX, dirY));
		setVelocity(dirX / length * speed, dirY / length * speed);
	}

	@Override
	void draw(Gfx g, float time) {
		Sprites s = g.sprites();
		float angle = (float) Math.toDegrees(Math.atan2(vy(), vx()));
		int frame = (int) (time * 12);
		Atlas.Sprite sprite = s.bolt[element.ordinal()];
		g.fx().glow(friendly ? Palette.WHITE : element.color, drawX, drawY, 12, friendly ? 0.6f : 0.5f);
		sprite.draw(g.layers().actors, frame, drawX, drawY, 1, angle, s.white(1));
		if (friendly) sprite.draw(g.layers().glow, frame, drawX, drawY, 1, angle, s.white(0.5f));
	}
}
