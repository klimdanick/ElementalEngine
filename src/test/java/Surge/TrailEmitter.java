package Surge;

import nl.klimdanick.E2.Particles.Particle;
import nl.klimdanick.E2.Particles.ParticleEmitter;

final class TrailEmitter extends ParticleEmitter {
	private final World world;

	TrailEmitter(World world) {
		super(0, 0, 0);
		this.world = world;
	}

	void follow(Player player) {
		x = player.x();
		y = player.y();
		emissionRate = player.dead ? 0 : 18 + player.speed() * 0.45f;
	}

	void stop() {
		emissionRate = 0;
	}

	@Override
	protected void initParticle(Particle particle) {
		Player player = world.player;
		ElementParticles particles = world.particles;
		float vx = -player.vx() * 0.15f + particles.jitter(14);
		float vy = -player.vy() * 0.15f + particles.jitter(14);
		particle.position.x += particles.jitter(3);
		particle.position.y += particles.jitter(3);
		particles.style(particle, player.element, vx, vy, 0.4f + particles.jitter(0.12f), 3f + particles.jitter(0.6f));
	}
}
