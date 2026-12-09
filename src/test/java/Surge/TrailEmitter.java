package Surge;

import nl.klimdanick.E2.Particles.Particle;
import nl.klimdanick.E2.Particles.ParticleEmitter;

final class TrailEmitter extends ParticleEmitter {
	private static final float BASE_RATE = 20f;
	private static final float RATE_PER_SPEED = 0.45f;
	private static final float BACK_DRIFT = 0.15f;
	private static final float SPREAD = 14f;
	private static final float SCATTER = 3f;
	private static final float HEAT = 1.2f;

	private final ElementalParticles system;
	private float vx, vy, lastX, lastY;
	private boolean following;

	TrailEmitter(ElementalParticles system) {
		super(0, 0, 0);
		this.system = system;
	}

	void follow(float x, float y, float vx, float vy, boolean active) {
		this.vx = vx;
		this.vy = vy;
		lastX = following ? this.x : x;
		lastY = following ? this.y : y;
		this.x = x;
		this.y = y;
		following = active;
		emissionRate = active ? BASE_RATE + (float) Math.hypot(vx, vy) * RATE_PER_SPEED : 0;
	}

	void stop() {
		emissionRate = 0;
	}

	void reset() {
		stop();
		following = false;
	}

	// Particles are spread along the path covered since the last frame, so a fast dash leaves a solid trail.
	@Override
	protected void initParticle(Particle particle) {
		float along = system.unit();
		particle.position.x = lastX + (x - lastX) * along + system.jitter(SCATTER);
		particle.position.y = lastY + (y - lastY) * along + system.jitter(SCATTER);
		float driftX = -vx * BACK_DRIFT + system.jitter(SPREAD);
		float driftY = -vy * BACK_DRIFT + system.jitter(SPREAD);
		system.wake(particle, driftX, driftY, HEAT);
	}
}
