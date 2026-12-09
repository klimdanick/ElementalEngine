package Surge;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Particles.Particle;

abstract class ElementalParticles extends PixelParticles {
	final Element element;
	final TrailEmitter trail;

	ElementalParticles(Element element, int capacity, Renderer renderer, Atlas atlas, Layers layers) {
		super(capacity, renderer, atlas, layers);
		this.element = element;
		trail = new TrailEmitter(this);
		addEmitter(trail);
	}

	// One piece of the element's material flung outward from (x, y).
	abstract void debris(float x, float y, float angle, float speed);

	// Styles an already spawned particle as the wake of something moving; heat scales how lively it is.
	abstract void wake(Particle slot, float vx, float vy, float heat);

	// One ambient particle at (x, y) over a hazard pool centred on (cx, cy).
	abstract void ambient(float x, float y, float cx, float cy, float radius);
}
