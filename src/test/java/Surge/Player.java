package Surge;

import nl.klimdanick.E2.Core.Rendering.ShapeBatch;

final class Player extends Body {
	static final int MAX_HP = 5;
	static final float DASH_COOLDOWN = 0.9f;
	private static final float DASH_SPEED = 230;
	private static final float SWITCH_COOLDOWN = 0.2f;
	private static final float INVULNERABLE_TIME = 1.3f;

	Element element = Element.FIRE;
	int hp = MAX_HP;
	float invulnerable, dashCooldown, switchCooldown;
	float facingX = 1, facingY = 0;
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
		accelerate(moveX * element.thrust, moveY * element.thrust);
	}

	boolean dash() {
		if (dashCooldown > 0) return false;
		kick(facingX * DASH_SPEED, facingY * DASH_SPEED);
		dashCooldown = DASH_COOLDOWN;
		return true;
	}

	boolean hurt() {
		if (invulnerable > 0 || dead) return false;
		hp--;
		invulnerable = INVULNERABLE_TIME;
		return true;
	}

	void heal() {
		hp = Math.min(MAX_HP, hp + 1);
	}

	void tick(float dt) {
		invulnerable = Math.max(0, invulnerable - dt);
		dashCooldown = Math.max(0, dashCooldown - dt);
		switchCooldown = Math.max(0, switchCooldown - dt);
	}

	@Override
	void draw(ShapeBatch batch, float time) {
		if (invulnerable > 0 && (int) (invulnerable * 14) % 2 == 0) return;
		float pulse = 1 + 0.15f * (float) Math.sin(time * 8);
		batch.circle(drawX, drawY, radius + 4 * pulse, Palette.alpha(element.color, 0.18f));
		batch.circle(drawX, drawY, radius, element.color);
		batch.circle(drawX, drawY, radius - 2, element.accent);
		Icons.draw(batch, element, drawX, drawY, 1, Palette.INK);
		float tip = radius + 3;
		batch.circle(drawX + facingX * tip, drawY + facingY * tip, 1.5f, element.accent);
	}
}
