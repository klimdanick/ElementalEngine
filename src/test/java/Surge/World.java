package Surge;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import nl.klimdanick.E2.Core.Entity.Collisions.CollisionSystem;
import nl.klimdanick.E2.Core.Rendering.ShapeBatch;
import nl.klimdanick.E2.Utils.E2Color;

final class World implements Body.Contacts {

	static final class Popup {
		final String text;
		final E2Color color;
		final float x;
		final int scale;
		float y, age;

		Popup(String text, float x, float y, E2Color color, int scale) {
			this.text = text;
			this.x = x;
			this.y = y;
			this.color = color;
			this.scale = scale;
		}
	}

	static final float STEP = 1 / 120f;
	private static final float SHAKE_MAX = 8;
	private static final float POPUP_LIFE = 1.0f;
	private static final float DEATH_DELAY = 2.2f;
	private static final float COMBO_WINDOW = 2.5f;

	final Random random = new Random();
	final Arena arena = new Arena();
	final Fx fx;
	final Combat combat = new Combat(this);
	final WaveDirector director = new WaveDirector(this);
	final List<Enemy> enemies = new ArrayList<>();
	final List<Bolt> bolts = new ArrayList<>();
	final List<Hazard> hazards = new ArrayList<>();
	final List<Pickup> pickups = new ArrayList<>();
	Player player;
	Boss boss;
	int score, combo, bestCombo, kills;
	float surgeCharge, flash, hurtFlash, time;
	private final List<Popup> popups = new ArrayList<>();
	private final List<Enemy> drawOrder = new ArrayList<>();
	private final CollisionSystem collisions = new CollisionSystem();
	private float accumulator, comboTimer, shake, shakeX, shakeY, deathTimer;

	World(Fx fx) {
		this.fx = fx;
		Body.contacts = this;
		reset();
	}

	void reset() {
		collisions.clear();
		enemies.clear();
		bolts.clear();
		hazards.clear();
		pickups.clear();
		popups.clear();
		fx.clear();
		arena.addColliders(collisions);
		player = new Player(Arena.CENTER_X, Arena.CENTER_Y);
		collisions.add(player);
		boss = null;
		score = combo = bestCombo = kills = 0;
		surgeCharge = flash = hurtFlash = shake = accumulator = comboTimer = deathTimer = 0;
		combat.reset();
		director.start(1);
	}

	boolean isOver() {
		return player.dead && deathTimer > DEATH_DELAY;
	}

	int wave() {
		return director.wave;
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

	float boltSpeed() {
		return Math.min(150, 92 + 4 * wave());
	}

	void update(float dt, Controls controls) {
		time += dt;
		if (!player.dead) combat.act(controls);
		accumulator = Math.min(accumulator + dt, 0.25f);
		while (accumulator >= STEP) {
			step(STEP);
			accumulator -= STEP;
		}
		director.update(dt);
		player.tick(dt);
		combat.update(dt);
		for (Hazard h : hazards) h.tick(dt);
		emitAmbient(dt);
		agePopups(dt);
		comboTimer -= dt;
		if (comboTimer <= 0) combo = 0;
		if (player.dead) deathTimer += dt;
		settle(dt);
	}

	void animateTitle(float dt) {
		time += dt;
		fx.playerTrail(Element.FIRE, 0, 0, 0, 0, false);
		for (Element e : Element.values()) {
			float[] at = orbit(e);
			fx.wispTrail(e, at[0], at[1], 0, 0, dt);
		}
		shake = 0;
		settle(dt);
	}

	private void settle(float dt) {
		shake = Math.max(0, shake - dt * 18);
		flash = Math.max(0, flash - dt * 2.5f);
		hurtFlash = Math.max(0, hurtFlash - dt * 2.5f);
		shakeX = (random.nextFloat() * 2 - 1) * shake;
		shakeY = (random.nextFloat() * 2 - 1) * shake;
	}

	private void step(float h) {
		Body.step++;
		player.rememberPosition();
		for (Enemy e : enemies) e.rememberPosition();
		for (Bolt b : bolts) b.rememberPosition();
		for (Pickup p : pickups) p.rememberPosition();
		combat.step(h);
		if (!player.dead) player.applySteering();
		for (Enemy e : enemies) e.think(this, h);
		for (Pickup p : pickups) p.attract(player, h);
		for (Bolt b : bolts) b.age(h);
		if (!player.dead) player.updatePhysics(h);
		for (Enemy e : enemies) e.updatePhysics(h);
		for (Bolt b : bolts) b.updatePhysics(h);
		for (Pickup p : pickups) p.updatePhysics(h);
		combat.restoreSurfaces();
		collisions.update();
		sweep();
	}

	private void sweep() {
		for (Bolt b : bolts) {
			if (b.hitWall) fx.boltPop(b.element, b.x(), b.y());
		}
		collisions.getColliders().removeIf(c -> c instanceof Body b && b.dead);
		enemies.removeIf(e -> e.dead);
		bolts.removeIf(b -> b.dead);
		pickups.removeIf(p -> p.dead);
		hazards.removeIf(h -> h.dead);
		if (boss != null && boss.dead) boss = null;
	}

	@Override
	public boolean touch(Body a, Body b) {
		return combat.touch(a, b);
	}

	void addShake(float amount) {
		shake = Math.min(SHAKE_MAX, shake + amount);
	}

	void addScore(int points, float x, float y, E2Color color) {
		score += points;
		popup("+" + points, x, y - 8, color, 1);
	}

	void popup(String text, float x, float y, E2Color color, int scale) {
		popups.add(new Popup(text, x, y, color, scale));
	}

	void countKill() {
		kills++;
		combo++;
		bestCombo = Math.max(bestCombo, combo);
		comboTimer = COMBO_WINDOW;
	}

	void breakCombo() {
		combo = 0;
		comboTimer = 0;
	}

	void charge(float amount) {
		surgeCharge = Math.min(1, surgeCharge + amount);
	}

	void onWaveCleared(int wave, boolean bossWave) {
		int bonus = 200 * wave;
		score += bonus;
		popup("WAVE CLEAR +" + bonus, Arena.CENTER_X, Arena.CENTER_Y - 30, Palette.TEXT, 1);
		if (bossWave) {
			player.heal(2);
			popup("+2 HP", player.x(), player.y() - 16, Palette.DANGER, 1);
		}
		for (Element e : Element.values()) fx.shockwave(e, player.x(), player.y(), 40 + 20 * e.ordinal());
		for (Bolt b : bolts) b.dead = true;
	}

	void spawn(Enemy enemy) {
		enemies.add(enemy);
		collisions.add(enemy);
		if (enemy instanceof Boss b) boss = b;
		fx.spawn(enemy.element, enemy.x(), enemy.y());
	}

	void fireBolt(Element element, float x, float y, double angle, float speed) {
		Bolt bolt = new Bolt(element, x, y, angle, speed);
		bolts.add(bolt);
		collisions.add(bolt);
	}

	void addHazard(Hazard hazard) {
		hazards.add(hazard);
		collisions.add(hazard);
	}

	private void addPickup(Pickup pickup) {
		pickups.add(pickup);
		collisions.add(pickup);
	}

	void summonAround(Boss summoner, int count) {
		for (int i = 0; i < count; i++) {
			double angle = random.nextDouble() * Math.PI * 2;
			float x = summoner.x() + (float) Math.cos(angle) * 36;
			float y = summoner.y() + (float) Math.sin(angle) * 36;
			if (arena.blocked(x, y, 10)) continue;
			director.telegraph(x, y, Element.values()[random.nextInt(4)], WaveDirector.Kind.WISP);
		}
	}

	void drop(Enemy enemy) {
		float angle = random.nextFloat() * (float) Math.PI * 2;
		float speed = 30 + random.nextFloat() * 40;
		float vx = (float) Math.cos(angle) * speed, vy = (float) Math.sin(angle) * speed;
		addPickup(new Pickup(Pickup.Kind.ESSENCE, enemy.element, enemy.x(), enemy.y(), vx, vy));
		boolean heartOut = pickups.stream().anyMatch(p -> p.kind == Pickup.Kind.HEART);
		if (!heartOut && player.hp < Player.MAX_HP && random.nextFloat() < 0.05f) {
			addPickup(new Pickup(Pickup.Kind.HEART, enemy.element, enemy.x(), enemy.y(), -vx, -vy));
		}
	}

	void collect(Pickup p) {
		p.dead = true;
		if (p.kind == Pickup.Kind.HEART) {
			player.heal(1);
			fx.heal(p.x(), p.y());
			popup("+1 HP", p.x(), p.y() - 10, Palette.DANGER, 1);
		} else {
			charge(0.04f);
			score += 10 * multiplier();
			fx.pickup(p.element, p.x(), p.y());
		}
	}

	private void emitAmbient(float dt) {
		boolean moving = !player.dead && player.speed() > 25;
		fx.playerTrail(player.element, player.x(), player.y(), player.vx(), player.vy(), moving);
		for (Enemy e : enemies) fx.wispTrail(e.element, e.x(), e.y(), e.vx(), e.vy(), dt);
		for (Bolt b : bolts) fx.bolt(b.element, b.x(), b.y(), b.vx(), b.vy(), dt);
		for (Hazard h : hazards) fx.hazardAmbient(h.element, h.x(), h.y(), h.radius, dt);
	}

	private void agePopups(float dt) {
		for (Popup p : popups) {
			p.age += dt;
			p.y -= 14 * dt;
		}
		popups.removeIf(p -> p.age >= POPUP_LIFE);
	}

	void draw(Gfx g) {
		arena.drawFloor(g);
		for (Hazard h : hazards) h.draw(g, time);
		director.drawTelegraphs(g, time);
		g.fx().drawDecals();
		float alpha = accumulator / STEP;
		player.interpolate(alpha);
		for (Bolt b : bolts) b.interpolate(alpha);
		for (Pickup p : pickups) p.interpolate(alpha);
		drawOrder.clear();
		for (Enemy e : enemies) {
			e.interpolate(alpha);
			drawOrder.add(e);
		}
		drawOrder.sort(Comparator.comparingDouble(e -> e.drawY + e.radius));
		drawActors(g);
		for (Pickup p : pickups) p.draw(g, time);
		for (Bolt b : bolts) b.draw(g, time);
	}

	// Pillars are taller than their footprint, so they are depth-sorted with the bodies around them.
	private void drawActors(Gfx g) {
		float playerBase = player.drawY + player.radius;
		boolean playerDrawn = player.dead;
		int pillar = 0;
		float[][] pillars = Arena.PILLARS;
		for (Enemy e : drawOrder) {
			float base = e.drawY + e.radius;
			while (pillar < pillars.length && Arena.pillarBase(pillars[pillar]) <= base) {
				if (!playerDrawn && playerBase <= Arena.pillarBase(pillars[pillar])) {
					player.draw(g, time);
					playerDrawn = true;
				}
				Arena.drawPillar(g, pillars[pillar++]);
			}
			if (!playerDrawn && playerBase <= base) {
				player.draw(g, time);
				playerDrawn = true;
			}
			e.draw(g, time);
		}
		while (pillar < pillars.length) {
			if (!playerDrawn && playerBase <= Arena.pillarBase(pillars[pillar])) {
				player.draw(g, time);
				playerDrawn = true;
			}
			Arena.drawPillar(g, pillars[pillar++]);
		}
		if (!playerDrawn) player.draw(g, time);
	}

	void drawPopups(ShapeBatch batch) {
		for (Popup p : popups) {
			E2Color color = Palette.alpha(p.color, Math.min(1, 2.5f * (1 - p.age / POPUP_LIFE)));
			PixelFont.drawCentered(batch, p.text, p.x, p.y, p.scale, color);
		}
	}

	void drawTitle(Gfx g) {
		arena.drawFloor(g);
		Sprites s = g.sprites();
		for (Element e : Element.values()) {
			float[] at = orbit(e);
			g.shadow(at[0], at[1] + 8, 14);
			g.fx().glow(e.color, at[0], at[1], 26, 0.6f);
			s.player[e.ordinal()].draw(g.layers().actors, (int) (time * 8), at[0], at[1], s.white(1));
		}
	}

	private float[] orbit(Element e) {
		double angle = time * 0.8 + e.ordinal() * Math.PI / 2;
		return new float[] { Arena.CENTER_X + (float) Math.cos(angle) * 80, 150 + (float) Math.sin(angle) * 26 };
	}
}
