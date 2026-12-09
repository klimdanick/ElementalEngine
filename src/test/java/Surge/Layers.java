package Surge;

import nl.klimdanick.E2.Core.Rendering.Batch;
import nl.klimdanick.E2.Core.Rendering.Camera2D;
import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Core.Rendering.ShapeBatch;
import nl.klimdanick.E2.Core.Rendering.SpriteBatch;

final class Layers {
	final SpriteBatch ground;
	final SpriteBatch actors;
	final SpriteBatch particles;
	final SpriteBatch glow;
	final ShapeBatch hud;
	final SpriteBatch ui;

	Layers(Renderer renderer, int width, int height) {
		renderer.shape.priority = -10;
		// Ground, actors and particles share one batch and are layered by drawing order: each extra
		// SpriteBatch costs a full-buffer upload every frame, which dominated the frame time.
		ground = actors = particles = renderer.sprite;
		glow = new SpriteBatch(renderer.camera);
		Camera2D screen = new Camera2D(width, height);
		hud = new ShapeBatch(screen);
		ui = new SpriteBatch(screen);
		add(renderer, new BlendMode(0, false));
		add(renderer, renderer.sprite, 2);
		add(renderer, new BlendMode(4, true));
		add(renderer, glow, 5);
		add(renderer, new BlendMode(6, false));
		add(renderer, hud, 7);
		add(renderer, ui, 8);
	}

	private static void add(Renderer renderer, Batch batch, int priority) {
		batch.priority = priority;
		add(renderer, batch);
	}

	private static void add(Renderer renderer, Batch batch) {
		if (!renderer.batches.contains(batch)) renderer.batches.add(batch);
	}
}
