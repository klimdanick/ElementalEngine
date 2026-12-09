package Surge;

import org.joml.Vector2f;
import org.joml.Vector3f;

import nl.klimdanick.E2.Core.Entity.PhysicsEntity;
import nl.klimdanick.E2.Core.Entity.Collisions.AABB;
import nl.klimdanick.E2.Core.Entity.Collisions.Collider;
import nl.klimdanick.E2.Core.Entity.Collisions.SAT;
import nl.klimdanick.E2.Core.Rendering.ShapeBatch;

abstract class Body extends PhysicsEntity {

	interface Contacts {
		boolean shouldBounce(Body a, Body b);
	}

	private static final float WALL_RESTITUTION = 0.7f;
	private static final float BODY_RESTITUTION = 0.85f;

	static Contacts contacts = (a, b) -> true;
	static int step;

	final float radius;
	boolean dead;
	float drawX, drawY;
	private float previousX, previousY;
	private final float[] hull;
	private Body resolvedWith;
	private int resolvedStep = -1;

	Body(float x, float y, float radius, float mass, float damping) {
		this.radius = radius;
		this.hull = octagon(radius);
		position.set(x, y, 0);
		configure(mass, damping);
		rememberPosition();
		interpolate(1);
	}

	final void rememberPosition() {
		previousX = position.x;
		previousY = position.y;
	}

	// Physics runs at a fixed 120 Hz; blending between steps keeps motion smooth on displays that don't divide evenly.
	final void interpolate(float alpha) {
		drawX = Palette.lerp(previousX, position.x, alpha);
		drawY = Palette.lerp(previousY, position.y, alpha);
	}

	abstract void draw(ShapeBatch batch, float time);

	final void configure(float mass, float damping) {
		setMass(mass);
		linearDamping = damping;
	}

	float x() {
		return position.x;
	}

	float y() {
		return position.y;
	}

	float vx() {
		return velocity.x;
	}

	float vy() {
		return velocity.y;
	}

	float speed() {
		return (float) Math.hypot(velocity.x, velocity.y);
	}

	void accelerate(float ax, float ay) {
		applyForce(new Vector3f(ax * mass, ay * mass, 0));
	}

	void kick(float dvx, float dvy) {
		velocity.x += dvx;
		velocity.y += dvy;
	}

	void setVelocity(float vx, float vy) {
		velocity.set(vx, vy, 0);
	}

	float wallRestitution() {
		return WALL_RESTITUTION;
	}

	@Override
	public AABB getAABB() {
		// The inherited box is a fixed 5x5 whatever the body's size, so the broad phase would miss real overlaps.
		return new AABB(position.x, position.y, radius * 2, radius * 2);
	}

	@Override
	public SAT getSAT() {
		return new SAT(hull, position.x, position.y);
	}

	@Override
	public void onCollision(Collider other, Vector2f push, Vector2f location) {
		if (dead) return;
		if (!(other instanceof Body body)) {
			bounceOffStatic(push);
			return;
		}
		if (body.dead) return;
		position.x += push.x;
		position.y += push.y;
		// The collision system calls both bodies of a pair; the pair's outcome and impulse must only happen once.
		if (body.resolvedWith == this && body.resolvedStep == step) return;
		resolvedWith = body;
		resolvedStep = step;
		if (contacts.shouldBounce(this, body)) exchangeImpulse(body, push);
	}

	private void bounceOffStatic(Vector2f push) {
		// Each side of a contact is handed half the penetration, and a static collider never moves its half.
		position.x += push.x * 2;
		position.y += push.y * 2;
		float length = push.length();
		if (length == 0) return;
		float nx = push.x / length;
		float ny = push.y / length;
		float along = velocity.x * nx + velocity.y * ny;
		if (along >= 0) return;
		float change = (1 + wallRestitution()) * along;
		velocity.x -= change * nx;
		velocity.y -= change * ny;
	}

	private void exchangeImpulse(Body other, Vector2f push) {
		float length = push.length();
		if (length == 0) return;
		float nx = push.x / length;
		float ny = push.y / length;
		float along = (velocity.x - other.velocity.x) * nx + (velocity.y - other.velocity.y) * ny;
		if (along >= 0) return;
		float impulse = -(1 + BODY_RESTITUTION) * along / (inverseMass + other.inverseMass);
		velocity.x += impulse * inverseMass * nx;
		velocity.y += impulse * inverseMass * ny;
		other.velocity.x -= impulse * other.inverseMass * nx;
		other.velocity.y -= impulse * other.inverseMass * ny;
	}

	private static float[] octagon(float radius) {
		float[] vertices = new float[16];
		for (int i = 0; i < 8; i++) {
			double angle = Math.PI / 8 + i * Math.PI / 4;
			vertices[i * 2] = (float) (Math.cos(angle) * radius);
			vertices[i * 2 + 1] = (float) (Math.sin(angle) * radius);
		}
		return vertices;
	}
}
