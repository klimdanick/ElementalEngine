package Surge;

import java.util.Random;

import org.joml.Vector3f;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Particles.Particle;
import nl.klimdanick.E2.Particles.ParticleSystem;
import nl.klimdanick.E2.Utils.E2Color;

final class ElementParticles extends ParticleSystem {

	static final class Mote extends Particle {
		Element element = Element.FIRE;

		Mote() {
			super(1);
		}
	}

	private final Random random = new Random();
	private final E2Color scratch = new E2Color(0f, 0f, 0f, 0f);

	ElementParticles(int capacity, Renderer renderer) {
		super(capacity, renderer);
		for (int i = 0; i < particles.length; i++) particles[i] = new Mote();
	}

	void style(Particle particle, Element element, float vx, float vy, float life, float size) {
		Mote mote = (Mote) particle;
		mote.element = element;
		mote.velocity.set(vx, vy, 0);
		mote.position.z = 0;
		mote.life = life;
		mote.maxLife = life;
		mote.size = size;
	}

	void emit(Element element, float x, float y, float vx, float vy, float life, float size) {
		style(spawn(x, y), element, vx, vy, life, size);
	}

	void burst(Element element, float x, float y, int count, float minSpeed, float maxSpeed, float life, float size) {
		for (int i = 0; i < count; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			float speed = minSpeed + random.nextFloat() * (maxSpeed - minSpeed);
			float vx = (float) Math.cos(angle) * speed;
			float vy = (float) Math.sin(angle) * speed;
			emit(element, x, y, vx, vy, life * vary(), size * vary());
		}
	}

	void ring(Element element, float x, float y, int count, float speed, float life, float size) {
		for (int i = 0; i < count; i++) {
			double angle = i * Math.PI * 2 / count;
			float cos = (float) Math.cos(angle);
			float sin = (float) Math.sin(angle);
			emit(element, x + cos * 4, y + sin * 4, cos * speed, sin * speed, life, size);
		}
	}

	float jitter(float amount) {
		return (random.nextFloat() * 2 - 1) * amount;
	}

	private float vary() {
		return 0.65f + random.nextFloat() * 0.7f;
	}

	@Override
	public void updateSystem(float dt) {
		for (Particle particle : particles) {
			if (particle.active) drift((Mote) particle, dt);
		}
	}

	private static void drift(Mote mote, float dt) {
		Vector3f v = mote.velocity;
		switch (mote.element) {
			case FIRE -> {
				v.y -= 90 * dt;
				v.mul(1 - 1.6f * dt);
			}
			case WATER -> {
				v.y += 120 * dt;
				v.x *= 1 - 1.2f * dt;
			}
			case EARTH -> {
				v.y += 220 * dt;
				v.mul(1 - 3.5f * dt);
			}
			case AIR -> {
				float cos = (float) Math.cos(5 * dt);
				float sin = (float) Math.sin(5 * dt);
				v.set(v.x * cos - v.y * sin, v.x * sin + v.y * cos, 0);
				v.mul(1 - 0.8f * dt);
			}
		}
	}

	void draw() {
		for (Particle particle : particles) {
			if (!particle.active || particle.maxLife <= 0) continue;
			renderParticle(particle, Math.max(0, Math.min(1, particle.life / particle.maxLife)));
		}
	}

	@Override
	public void renderParticle(Particle particle, float t) {
		Element element = ((Mote) particle).element;
		scratch.r = Palette.lerp(element.color.r, element.accent.r, t);
		scratch.g = Palette.lerp(element.color.g, element.accent.g, t);
		scratch.b = Palette.lerp(element.color.b, element.accent.b, t);
		scratch.a = 0.9f * t;
		float size = particle.size * (0.35f + 0.65f * t);
		batch.rect(particle.position.x - size / 2, particle.position.y - size / 2, size, size, scratch);
	}
}
