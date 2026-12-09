package Surge;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import nl.klimdanick.E2.Core.Entity.Collisions.BoxCollider;
import nl.klimdanick.E2.Core.Entity.Collisions.CollisionSystem;
import nl.klimdanick.E2.Core.Rendering.ShapeBatch;
import nl.klimdanick.E2.Utils.E2Color;

final class World implements Body.Contacts {

	static final class Popup {
		final String text;
		final E2Color color;
		final float x;
		float y, age;

		Popup(String text, float x, float y, E2Color color) {
			this.text = text;
			this.x = x;
			this.y = y;
			this.color = color;
		}
	}

	static final float LEFT = 8, TOP = 22, RIGHT = 472, BOTTOM = 248;
	static final float CENTER_X = (LEFT + RIGHT) / 2, CENTER_Y = (TOP + BOTTOM) / 2;
	static final int SURGE_CHARGE = 10;
	private static final float STEP = 1 / 120f;
	private static final float WALL = 40;
	private static final float PILLAR = 14;
	private static final float[][] PILLARS = {
		{ LEFT + 120, TOP + 64 }, { RIGHT - 120, TOP + 64 }, { LEFT + 120, BOTTOM - 64 }, { RIGHT - 120, BOTTOM - 64 },
	};
	private static final float SURGE_RADIUS = 120;
	private static final float COMBO_WINDOW = 2.5f;
	private static final float SHAKE_MAX = 8;
	private static final float POPUP_LIFE = 0.9f;
	private static final float DEATH_DELAY = 1.8f;

	final Random random = new Random();
	final ElementParticles particles;
	final WaveDirector director = new WaveDirector(this);
	final List<Wisp> wisps = new ArrayList<>();
	Player player;
	int score, combo, absorbed;
	float surgeCharge, flash, hurtFlash, time;
	private final List<Popup> popups = new ArrayList<>();
	private final CollisionSystem collisions = new CollisionSystem();
	private final TrailEmitter trail;
	private float accumulator, comboTimer, shake, shakeX, shakeY, deathTimer;

	World(ElementParticles particles) {
		this.particles = particles;
		trail = new TrailEmitter(this);
		particles.addEmitter(trail);
		Body.contacts = this;
		reset();
	}

	void reset() {
		collisions.clear();
		wisps.clear();
		popups.clear();
		buildArena();
		player = new Player(CENTER_X, CENTER_Y);
		collisions.add(player);
		score = combo = absorbed = 0;
		surgeCharge = flash = hurtFlash = shake = accumulator = comboTimer = deathTimer = 0;
		director.start(1);
	}

	private void buildArena() {
		float width = RIGHT - LEFT, height = BOTTOM - TOP;
		collisions.add(new BoxCollider(LEFT - WALL / 2, CENTER_Y, WALL, height + WALL * 2, true));
		collisions.add(new BoxCollider(RIGHT + WALL / 2, CENTER_Y, WALL, height + WALL * 2, true));
		collisions.add(new BoxCollider(CENTER_X, TOP - WALL / 2, width + WALL * 2, WALL, true));
		collisions.add(new BoxCollider(CENTER_X, BOTTOM + WALL / 2, width + WALL * 2, WALL, true));
		for (float[] p : PILLARS) collisions.add(new BoxCollider(p[0], p[1], PILLAR, PILLAR, true));
	}

	boolean isOver() {
		return player.dead && deathTimer > DEATH_DELAY;
	}

	int multiplier() {
		return Math.max(1, Math.min(combo, 8));
	}

	float shakeX() {
		return shakeX;
	}

	float shakeY() {
		return shakeY;
	}

	void update(float dt, Controls controls) {
		time += dt;
		if (!player.dead) act(controls);
		accumulator = Math.min(accumulator + dt, 0.25f);
		while (accumulator >= STEP) {
			step(STEP);
			accumulator -= STEP;
		}
		director.update(dt);
		player.tick(dt);
		emitWispTrails(dt);
		trail.follow(player);
		particles.update(dt);
		agePopups(dt);
		comboTimer -= dt;
		if (comboTimer <= 0) combo = 0;
		if (player.dead) deathTimer += dt;
		settle(dt);
	}

	void animateTitle(float dt) {
		time += dt;
		trail.stop();
		for (Element e : Element.values()) {
			float[] at = orbit(e);
			if (random.nextFloat() < dt * 40) {
				particles.emit(e, at[0], at[1], particles.jitter(12), particles.jitter(12), 0.7f, 3f);
			}
		}
		particles.update(dt);
		shake = 0;
		settle(dt);
	}

	private void settle(float dt) {
		shake = Math.max(0, shake - dt * 18);
		flash = Math.max(0, flash - dt * 2.5f);
		hurtFlash = Math.max(0, hurtFlash - dt * 2.5f);
		shakeX = particles.jitter(shake);
		shakeY = particles.jitter(shake);
	}

	private void act(Controls controls) {
		player.steer(controls.moveX(), controls.moveY());
		Element target = controls.select();
		if (target == null && controls.cycle() != 0) {
			target = controls.cycle() > 0 ? player.element.next() : player.element.previous();
		}
		if (target != null && player.switchTo(target)) {
			particles.ring(target, player.x(), player.y(), 26, 60, 0.45f, 2.5f);
		}
		if (controls.dash() && player.dash()) {
			particles.burst(player.element, player.x(), player.y(), 18, 30, 90, 0.4f, 3);
			addShake(1.5f);
		}
		if (controls.surge() && surgeCharge >= 1) unleashSurge();
	}

	private void step(float h) {
		Body.step++;
		player.rememberPosition();
		for (Wisp w : wisps) w.rememberPosition();
		if (!player.dead) player.applySteering();
		for (Wisp w : wisps) w.think(player, h);
		if (!player.dead) player.updatePhysics(h);
		for (Wisp w : wisps) w.updatePhysics(h);
		collisions.update();
		collisions.getColliders().removeIf(c -> c instanceof Body b && b.dead);
		wisps.removeIf(w -> w.dead);
	}

	@Override
	public boolean shouldBounce(Body a, Body b) {
		Player p = a instanceof Player pa ? pa : b instanceof Player pb ? pb : null;
		if (p == null) return true;
		Wisp wisp = (Wisp) (p == a ? b : a);
		if (p.element.beats() == wisp.element) {
			absorb(wisp);
			return false;
		}
		if (wisp.element.beats() == p.element) hurtPlayer(wisp);
		return true;
	}

	private void absorb(Wisp wisp) {
		wisp.dead = true;
		combo++;
		comboTimer = COMBO_WINDOW;
		absorbed++;
		int gained = 50 * multiplier();
		score += gained;
		surgeCharge = Math.min(1, surgeCharge + 1f / SURGE_CHARGE);
		particles.burst(wisp.element, wisp.x(), wisp.y(), 34, 20, 110, 0.7f, 3.5f);
		particles.burst(player.element, wisp.x(), wisp.y(), 10, 10, 60, 0.5f, 2.5f);
		popups.add(new Popup("+" + gained, wisp.x(), wisp.y() - 8, wisp.element.accent));
		addShake(1.2f);
	}

	private void hurtPlayer(Wisp wisp) {
		if (!player.hurt()) return;
		combo = 0;
		comboTimer = 0;
		float dx = player.x() - wisp.x(), dy = player.y() - wisp.y();
		float distance = Math.max(0.001f, (float) Math.hypot(dx, dy));
		player.kick(dx / distance * 150, dy / distance * 150);
		wisp.kick(-dx / distance * 80, -dy / distance * 80);
		particles.burst(wisp.element, player.x(), player.y(), 30, 30, 130, 0.6f, 3.5f);
		hurtFlash = 1;
		addShake(6);
		if (player.hp <= 0) killPlayer();
	}

	private void killPlayer() {
		player.dead = true;
		for (Element e : Element.values()) particles.burst(e, player.x(), player.y(), 60, 20, 180, 1.2f, 4);
		addShake(SHAKE_MAX);
	}

	private void unleashSurge() {
		float px = player.x(), py = player.y();
		for (Wisp w : wisps) {
			float dx = w.x() - px, dy = w.y() - py;
			float distance = Math.max(0.001f, (float) Math.hypot(dx, dy));
			if (distance < SURGE_RADIUS) absorb(w);
			else w.kick(dx / distance * 160, dy / distance * 160);
		}
		surgeCharge = 0;
		for (Element e : Element.values()) particles.ring(e, px, py, 50, 140 + 30 * e.ordinal(), 0.8f, 3.5f);
		flash = 1;
		addShake(SHAKE_MAX);
	}

	private void addShake(float amount) {
		shake = Math.min(SHAKE_MAX, shake + amount);
	}

	void onWaveCleared(int wave) {
		int bonus = 250 * wave;
		score += bonus;
		player.heal();
		popups.add(new Popup("WAVE CLEAR +" + bonus, CENTER_X, CENTER_Y - 30, Palette.TEXT));
		for (Element e : Element.values()) particles.ring(e, player.x(), player.y(), 20, 50 + 20 * e.ordinal(), 0.6f, 2.5f);
	}

	float[] findSpawnPoint() {
		float[] best = { CENTER_X, TOP + 20 };
		float bestScore = -1;
		for (int attempt = 0; attempt < 40; attempt++) {
			float x = LEFT + 16 + random.nextFloat() * (RIGHT - LEFT - 32);
			float y = TOP + 16 + random.nextFloat() * (BOTTOM - TOP - 32);
			if (nearPillar(x, y)) continue;
			float clearance = (float) Math.hypot(x - player.x(), y - player.y());
			if (clearance >= 100) return new float[] { x, y };
			if (clearance > bestScore) {
				bestScore = clearance;
				best = new float[] { x, y };
			}
		}
		return best;
	}

	private static boolean nearPillar(float x, float y) {
		for (float[] p : PILLARS) {
			if (Math.abs(x - p[0]) < PILLAR + 8 && Math.abs(y - p[1]) < PILLAR + 8) return true;
		}
		return false;
	}

	void spawnWisp(WaveDirector.Telegraph t) {
		float x = t.x, y = t.y;
		// The spot was clear when the telegraph appeared, but the player may have run onto it since.
		if (Math.hypot(x - player.x(), y - player.y()) < player.radius + 24) {
			float[] elsewhere = findSpawnPoint();
			x = elsewhere[0];
			y = elsewhere[1];
		}
		float phase = random.nextFloat() * (float) Math.PI * 2;
		Wisp wisp = new Wisp(x, y, t.element, t.kind, director.pace(t.kind), phase);
		wisps.add(wisp);
		collisions.add(wisp);
		particles.burst(t.element, x, y, 16, 20, 70, 0.5f, 3);
	}

	private void emitWispTrails(float dt) {
		for (Wisp w : wisps) {
			w.trail += dt * 12;
			while (w.trail >= 1) {
				w.trail--;
				float vx = -w.vx() * 0.1f + particles.jitter(8);
				float vy = -w.vy() * 0.1f + particles.jitter(8);
				particles.emit(w.element, w.x() + particles.jitter(2), w.y() + particles.jitter(2), vx, vy, 0.45f, 2f);
			}
		}
	}

	private void agePopups(float dt) {
		for (Popup p : popups) {
			p.age += dt;
			p.y -= 14 * dt;
		}
		popups.removeIf(p -> p.age >= POPUP_LIFE);
	}

	void drawArena(ShapeBatch batch) {
		float width = RIGHT - LEFT, height = BOTTOM - TOP;
		batch.rect(LEFT, TOP, width, height, Palette.FLOOR);
		for (float x = LEFT + 24; x < RIGHT; x += 24) batch.rect(x, TOP, 1, height, Palette.GRID);
		for (float y = TOP + 24; y < BOTTOM; y += 24) batch.rect(LEFT, y, width, 1, Palette.GRID);
		batch.rect(LEFT - 2, TOP - 2, width + 4, 2, Palette.BORDER);
		batch.rect(LEFT - 2, BOTTOM, width + 4, 2, Palette.BORDER);
		batch.rect(LEFT - 2, TOP, 2, height, Palette.BORDER);
		batch.rect(RIGHT, TOP, 2, height, Palette.BORDER);
		for (float[] p : PILLARS) {
			float x = p[0] - PILLAR / 2, y = p[1] - PILLAR / 2;
			batch.rect(x, y, PILLAR, PILLAR, Palette.STONE);
			batch.rect(x, y, PILLAR, 3, Palette.STONE_LIGHT);
		}
	}

	void drawBodies(ShapeBatch batch) {
		director.drawTelegraphs(batch);
		float alpha = accumulator / STEP;
		for (Wisp w : wisps) {
			if (w.dead) continue;
			w.interpolate(alpha);
			w.draw(batch, time);
		}
		if (!player.dead) {
			player.interpolate(alpha);
			player.draw(batch, time);
		}
		for (Popup p : popups) {
			E2Color color = Palette.alpha(p.color, 1 - p.age / POPUP_LIFE);
			PixelFont.drawCentered(batch, p.text, p.x, p.y, 1, color);
		}
	}

	void drawTitleOrbs(ShapeBatch batch) {
		for (Element e : Element.values()) {
			float[] at = orbit(e);
			batch.circle(at[0], at[1], 10, Palette.alpha(e.color, 0.2f));
			batch.circle(at[0], at[1], 7, e.color);
			batch.circle(at[0], at[1], 5, e.accent);
			Icons.draw(batch, e, at[0], at[1], 1, Palette.INK);
		}
	}

	private float[] orbit(Element e) {
		double angle = time * 0.8 + e.ordinal() * Math.PI / 2;
		return new float[] { CENTER_X + (float) Math.cos(angle) * 70, 146 + (float) Math.sin(angle) * 30 };
	}
}
