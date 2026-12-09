package Surge;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

import nl.klimdanick.E2.Core.E2;
import nl.klimdanick.E2.Core.Game;
import nl.klimdanick.E2.Core.Input.Input;
import nl.klimdanick.E2.Core.Rendering.Camera2D;
import nl.klimdanick.E2.Core.Rendering.ShapeBatch;

public final class ElementalSurge extends Game {
	static final int WIDTH = 480, HEIGHT = 270;
	private static final int PARTICLES = 6000;

	private final Hud hud = new Hud();
	private GameState state = GameState.TITLE;
	private World world;
	private ElementParticles particles;
	private ShapeBatch bodies, overlay;
	private int best;
	private boolean newBest;
	private float time;

	public static void main(String[] args) {
		requestModernContext();
		E2 engine = new E2(new ElementalSurge(), WIDTH, HEIGHT);
		engine.title = "Elemental Surge";
		engine.run();
	}

	private static void requestModernContext() {
		if (!GLFW.glfwInit()) throw new IllegalStateException("Could not initialise GLFW");
		// E2 creates its window without context hints, and macOS then only offers OpenGL 2.1,
		// which lacks the vertex arrays and GLSL 3.30 shaders E2 relies on.
		GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
		GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
		GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
		GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
		// E2 sizes its viewport in window coordinates, which would only cover a quarter of a Retina framebuffer.
		GLFW.glfwWindowHint(GLFW.GLFW_COCOA_RETINA_FRAMEBUFFER, GLFW.GLFW_FALSE);
	}

	@Override
	public void init() {
		fitWindowToScreen();
		// E2 switches vsync off, which renders thousands of identical frames per second.
		GLFW.glfwSwapInterval(1);
		// E2 polls key state once per frame, so a press and release between two polls would otherwise be lost.
		GLFW.glfwSetInputMode(GLFW.glfwGetCurrentContext(), GLFW.GLFW_STICKY_KEYS, GLFW.GLFW_TRUE);
		Controls.bindKeys();
		particles = new ElementParticles(PARTICLES, renderer);
		bodies = new ShapeBatch(renderer.camera);
		bodies.priority = 3;
		overlay = new ShapeBatch(new Camera2D(WIDTH, HEIGHT));
		overlay.priority = 5;
		renderer.batches.add(particles.batch);
		renderer.batches.add(bodies);
		renderer.batches.add(overlay);
		world = new World(particles);
	}

	private static void fitWindowToScreen() {
		GLFWVidMode mode = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor());
		if (mode == null) return;
		int scale = Math.max(1, (int) Math.min(mode.width() * 0.85 / WIDTH, mode.height() * 0.85 / HEIGHT));
		int width = WIDTH * scale, height = HEIGHT * scale;
		long window = GLFW.glfwGetCurrentContext();
		GLFW.glfwSetWindowSize(window, width, height);
		GLFW.glfwSetWindowPos(window, (mode.width() - width) / 2, (mode.height() - height) / 2);
	}

	@Override
	public void update(float dt) {
		waitWhileMinimized();
		dt = Math.min(dt, 0.1f);
		time += dt;
		if (Input.pressed("debug")) engine.debug = !engine.debug;
		switch (state) {
			case TITLE -> {
				world.animateTitle(dt);
				if (Input.pressed("start")) startRun();
				else if (Input.pressed("back")) GLFW.glfwSetWindowShouldClose(GLFW.glfwGetCurrentContext(), true);
			}
			case PLAYING -> {
				if (Input.pressed("back") || Input.pressed("pause")) {
					state = GameState.PAUSED;
					return;
				}
				world.update(dt, Controls.read());
				if (world.isOver()) finishRun();
			}
			case PAUSED -> {
				if (Input.pressed("back") || Input.pressed("pause")) state = GameState.PLAYING;
				else if (Input.pressed("menu")) state = GameState.TITLE;
			}
			case GAME_OVER -> {
				world.update(dt, Controls.NONE);
				if (Input.pressed("start")) startRun();
				else if (Input.pressed("back")) state = GameState.TITLE;
			}
		}
		boolean live = state == GameState.PLAYING || state == GameState.GAME_OVER;
		renderer.camera.position.set(live ? world.shakeX() : 0, live ? world.shakeY() : 0);
	}

	// A minimised window reports a 0x0 size on Windows, and E2's Input.update divides by the window size.
	// Blocking here, before the next frame's input poll, keeps that division from ever seeing zero.
	private void waitWhileMinimized() {
		long window = GLFW.glfwGetCurrentContext();
		while (GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE) {
			if (GLFW.glfwWindowShouldClose(window)) return;
			if (state == GameState.PLAYING) state = GameState.PAUSED;
			GLFW.glfwWaitEvents();
		}
	}

	private void startRun() {
		world.reset();
		newBest = false;
		state = GameState.PLAYING;
	}

	private void finishRun() {
		newBest = world.score > best;
		best = Math.max(best, world.score);
		state = GameState.GAME_OVER;
	}

	@Override
	public void render() {
		world.drawArena(renderer.shape);
		if (state == GameState.TITLE) world.drawTitleOrbs(bodies);
		else world.drawBodies(bodies);
		particles.draw();
		hud.draw(overlay, world, state, best, newBest, time);
	}
}
