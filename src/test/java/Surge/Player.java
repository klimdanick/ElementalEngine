package Surge;

final class Player extends Body {
	static final int MAX_HP = 5;
	private static final float SWITCH_COOLDOWN = 0.2f;
	private static final float HURT_INVULNERABILITY = 1.3f;

	Element element = Element.FIRE;
	int hp = MAX_HP;
	float invulnerable, switchCooldown, slowed;
	float facingX = 1, facingY = 0;
	final float[] cooldown = new float[Element.values().length];
	private float moveX, moveY;

	Player(float x, float y) {
		super(x, y, 7, Element.FIRE.mass, Element.FIRE.damping);
	}

	boolean switchTo(Element next) {
		if (next == element || switchCooldown > 0) return false;
		element = next;
		configure(next.mass, next.damping);
		switchCooldown = SWITCH_COOLDOWN;
		return true;
	}

	void steer(float x, float y) {
		moveX = x;
		moveY = y;
		if (x != 0 || y != 0) {
			facingX = x;
			facingY = y;
		}
	}

	void applySteering() {
		float thrust = element.thrust * (slowed > 0 ? 0.55f : 1f);
		accelerate(moveX * thrust, moveY * thrust);
	}

	boolean abilityReady() {
		return cooldown[element.ordinal()] <= 0;
	}

	float abilityCharge(Element e) {
		return 1 - cooldown[e.ordinal()] / e.abilityCooldown;
	}

	void spendAbility() {
		cooldown[element.ordinal()] = element.abilityCooldown;
	}

	void shield(float seconds) {
		invulnerable = Math.max(invulnerable, seconds);
	}

	boolean hurt() {
		if (invulnerable > 0 || dead) return false;
		hp--;
		invulnerable = HURT_INVULNERABILITY;
		return true;
	}

	void heal(int amount) {
		hp = Math.min(MAX_HP, hp + amount);
	}

	void tick(float dt) {
		invulnerable = Math.max(0, invulnerable - dt);
		switchCooldown = Math.max(0, switchCooldown - dt);
		slowed = Math.max(0, slowed - dt);
		for (int i = 0; i < cooldown.length; i++) cooldown[i] = Math.max(0, cooldown[i] - dt);
	}

	@Override
	void draw(Gfx g, float time) {
		g.shadow(drawX, drawY + 7, 14);
		g.fx().glow(element.color, drawX, drawY, 22, 0.55f);
		if (invulnerable > 0 && (int) (invulnerable * 14) % 2 == 0) return;
		int frame = (int) (time * 8);
		float bob = (float) Math.sin(time * 5) * 1f;
		g.sprites().player[element.ordinal()].draw(g.layers().actors, frame, drawX, drawY - 2 + bob, g.sprites().white(1));
		float tip = radius + 5;
		Atlas.Sprite dot = g.sprites().dot;
		dot.draw(g.layers().actors, 0, drawX + facingX * tip, drawY + facingY * tip, g.sprites().tint(element.accent, 0.9f));
	}
}
