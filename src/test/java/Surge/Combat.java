package Surge;

import java.util.ArrayList;
import java.util.List;

final class Combat {

	private record Burst(Element element, float x, float y, int depth, float delay) {}

	private static final float CHAIN_RADIUS = 38;
	private static final float CHAIN_DELAY = 0.12f;
	private static final int CHAIN_LIMIT = 8;
	private static final float TIDE_RADIUS = 80, QUAKE_RADIUS = 90, SURGE_RADIUS = 150;
	private static final float BLINK_DISTANCE = 72;
	private static final float BLAZE_TIME = 0.28f, FLAME_SPACING = 0.035f;
	private static final int MAX_POWER = 2;

	private final World world;
	private final List<Burst> bursts = new ArrayList<>();
	private final List<Burst> due = new ArrayList<>();
	private float blazeTime, flameClock;

	Combat(World world) {
		this.world = world;
	}

	void reset() {
		bursts.clear();
		blazeTime = 0;
	}

	void act(Controls controls) {
		Player player = world.player;
		player.steer(controls.moveX(), controls.moveY());
		Element target = controls.select();
		if (target == null && controls.cycle() != 0) {
			target = controls.cycle() > 0 ? player.element.next() : player.element.previous();
		}
		if (target != null && player.switchTo(target)) world.fx.elementSwitch(target, player.x(), player.y());
		if (controls.ability() && player.abilityReady()) {
			player.spendAbility();
			switch (player.element) {
				case FIRE -> blaze();
				case WATER -> tide();
				case EARTH -> quake();
				case AIR -> blink();
			}
		}
		if (controls.surge() && world.surgeCharge >= 1) surge();
	}

	void update(float dt) {
		due.clear();
		for (int i = bursts.size() - 1; i >= 0; i--) {
			Burst b = bursts.get(i);
			float delay = b.delay() - dt;
			if (delay <= 0) due.add(bursts.remove(i));
			else bursts.set(i, new Burst(b.element(), b.x(), b.y(), b.depth(), delay));
		}
		for (Burst b : due) detonate(b);
	}

	boolean touch(Body a, Body b) {
		Boolean bounce = rule(a, b);
		if (bounce == null) bounce = rule(b, a);
		return bounce == null || bounce;
	}

	// Returns null when no rule covers the pair in this order.
	private Boolean rule(Body a, Body b) {
		if (a instanceof Player p && b instanceof Enemy e) return playerMeets(p, e);
		if (a instanceof Enemy x && b instanceof Enemy y) return enemiesMeet(x, y);
		if (a instanceof Bolt bolt && b instanceof Player p) boltMeetsPlayer(bolt, p);
		else if (a instanceof Bolt bolt && b instanceof Enemy e) boltMeetsEnemy(bolt, e);
		else if (a instanceof Bolt x && b instanceof Bolt y) boltsMeet(x, y);
		else if (a instanceof Bolt bolt && b instanceof Hazard pool) boltMeetsPool(bolt, pool);
		else if (a instanceof Pickup pickup && b instanceof Player p) collect(pickup, p);
		else if (a instanceof Hazard pool && b instanceof Player p) playerInPool(p, pool);
		else if (a instanceof Hazard pool && b instanceof Enemy e) enemyInPool(e, pool);
		else return null;
		return false;
	}

	private boolean playerMeets(Player player, Enemy enemy) {
		if (player.dead || enemy.dead) return true;
		if (player.element.beats() == enemy.element) {
			if (struckDown(enemy, 1, player.element, 0)) return false;
			player.pushFrom(enemy.x(), enemy.y(), 120);
			world.fx.hitStop(0.04f);
			return true;
		}
		if (enemy.element.beats() == player.element && enemy.canHurt()) hurtPlayer(enemy.element, enemy.x(), enemy.y());
		return true;
	}

	// Enemies feed on the elements they beat, so a careless crowd turns into fewer but stronger enemies.
	// The cycle holds between enemies too, so a careless crowd turns into fewer but stronger enemies.
	private boolean enemiesMeet(Enemy x, Enemy y) {
		Enemy winner = x.element.beats() == y.element ? x : y.element.beats() == x.element ? y : null;
		if (winner == null || !winner.canHurt()) return true;
		Enemy loser = winner == x ? y : x;
		if (!harm(loser, 1, winner.element)) return true;
		feed(winner, loser);
		return false;
	}

	private void feed(Enemy winner, Enemy meal) {
		if (winner instanceof Boss boss) {
			boss.hp = Math.min(boss.maxHp, boss.hp + 1);
			world.popup("+1", boss.x(), boss.y() - 22, boss.element.accent, 1);
		} else if (winner.power < MAX_POWER) {
			winner.empower();
			world.popup("EMPOWERED", winner.x(), winner.y() - 12, winner.element.accent, 1);
		}
		world.fx.absorb(meal.element, winner.element, meal.x(), meal.y());
	}

	// Damage that the player did not deal: no score, combo or drops, and no chain burst.
	private boolean harm(Enemy enemy, int damage, Element cause) {
		if (enemy.dead) return true;
		if (enemy instanceof Boss) return struckDown(enemy, damage, cause, 0);
		if (!enemy.killedBy(damage)) {
			world.fx.boltPop(cause, enemy.x(), enemy.y());
			return false;
		}
		enemy.dead = true;
		world.fx.scorch(enemy.x(), enemy.y(), enemy.radius * 2.4f, enemy.element);
		return true;
	}

	void hurtPlayer(Element source, float x, float y) {
		Player player = world.player;
		if (!player.hurt()) return;
		world.breakCombo();
		player.pushFrom(x, y, 170);
		world.fx.hurt(source, player.x(), player.y());
		world.fx.hitStop(0.08f);
		world.hurtFlash = 1;
		world.addShake(6);
		if (player.hp <= 0) killPlayer();
	}

	private void killPlayer() {
		Player player = world.player;
		player.dead = true;
		world.fx.death(player.x(), player.y());
		world.fx.hitStop(0.25f);
		world.addShake(8);
	}

	boolean struckDown(Enemy enemy, int damage, Element cause, int depth) {
		if (enemy.dead) return true;
		if (!enemy.killedBy(damage)) {
			world.fx.boltPop(cause, enemy.x(), enemy.y());
			world.addShake(1);
			return false;
		}
		kill(enemy, depth);
		return true;
	}

	private void kill(Enemy enemy, int depth) {
		enemy.dead = true;
		world.countKill();
		int points = enemy.score() * world.multiplier() * (1 + depth);
		world.addScore(points, enemy.x(), enemy.y(), enemy.element.accent);
		world.charge(enemy instanceof Boss ? 1 : 0.08f);
		world.drop(enemy);
		if (enemy instanceof Boss) {
			world.fx.bossDeath(enemy.x(), enemy.y());
			world.fx.hitStop(0.3f);
			world.addShake(8);
			for (Bolt b : world.bolts) b.dead = true;
			return;
		}
		world.fx.absorb(enemy.element, world.player.element, enemy.x(), enemy.y());
		world.fx.scorch(enemy.x(), enemy.y(), enemy.radius * 2.4f, enemy.element);
		world.fx.hitStop(enemy instanceof Brute ? 0.07f : 0.025f);
		world.addShake(enemy instanceof Brute ? 3 : 1.2f);
		if (depth >= 1) world.popup("CHAIN X" + (depth + 1), enemy.x(), enemy.y() - 18, Palette.WHITE, 1);
		if (depth < CHAIN_LIMIT) bursts.add(new Burst(enemy.element, enemy.x(), enemy.y(), depth + 1, CHAIN_DELAY));
	}

	// A slain enemy bursts in its own element and takes down whatever that element beats.
	private void detonate(Burst burst) {
		boolean struck = false;
		for (Enemy e : List.copyOf(world.enemies)) {
			if (e.dead || burst.element().beats() != e.element) continue;
			if (e.distanceTo(burst.x(), burst.y()) > CHAIN_RADIUS + e.radius) continue;
			struckDown(e, 1, burst.element(), burst.depth());
			struck = true;
		}
		if (struck) world.fx.chain(burst.element(), burst.x(), burst.y(), CHAIN_RADIUS);
	}

	private void boltMeetsPlayer(Bolt bolt, Player player) {
		if (bolt.friendly || player.dead) return;
		if (player.element.beats() == bolt.element) {
			bolt.dead = true;
			world.charge(0.03f);
			world.score += 10 * world.multiplier();
			world.fx.boltPop(bolt.element, bolt.x(), bolt.y());
		} else if (bolt.element.beats() == player.element) {
			bolt.dead = true;
			world.fx.boltPop(bolt.element, bolt.x(), bolt.y());
			hurtPlayer(bolt.element, bolt.x(), bolt.y());
		} else {
			deflect(bolt, player.x(), player.y());
		}
	}

	private void deflect(Bolt bolt, float fromX, float fromY) {
		bolt.friendly = true;
		Enemy target = nearestEnemy(bolt.x(), bolt.y());
		if (target != null) bolt.redirect(target.x() - bolt.x(), target.y() - bolt.y(), 1.5f);
		else bolt.redirect(bolt.x() - fromX, bolt.y() - fromY, 1.5f);
		world.fx.deflect(bolt.element, bolt.x(), bolt.y());
		world.score += 20;
	}

	private void boltMeetsEnemy(Bolt bolt, Enemy enemy) {
		// Casters fire from inside themselves and through allies of their own element.
		if (!bolt.friendly && bolt.element == enemy.element) return;
		bolt.dead = true;
		world.fx.boltPop(bolt.element, bolt.x(), bolt.y());
		if (enemy.element.beats() == bolt.element) return;
		if (bolt.friendly) struckDown(enemy, bolt.element.beats() == enemy.element ? 2 : 1, bolt.element, 0);
		else if (bolt.element.beats() == enemy.element) harm(enemy, 1, bolt.element);
	}

	private void boltsMeet(Bolt x, Bolt y) {
		Bolt loser = x.element.beats() == y.element ? y : y.element.beats() == x.element ? x : null;
		if (loser == null) return;
		loser.dead = true;
		world.fx.boltPop(loser.element, loser.x(), loser.y());
	}

	private void boltMeetsPool(Bolt bolt, Hazard pool) {
		if (!pool.covers(bolt)) return;
		if (pool.element.beats() == bolt.element) {
			bolt.dead = true;
			world.fx.boltPop(bolt.element, bolt.x(), bolt.y());
		} else if (bolt.element.beats() == pool.element) {
			bolt.dead = true;
			world.fx.boltPop(bolt.element, bolt.x(), bolt.y());
			if (pool.shrunkAwayBy(5) && !pool.playerMade) world.fx.chain(pool.element, pool.x(), pool.y(), 30);
		}
	}

	private void collect(Pickup pickup, Player player) {
		if (!player.dead && pickup.age >= Pickup.READY_AGE) world.collect(pickup);
	}

	private Enemy nearestEnemy(float x, float y) {
		Enemy best = null;
		float bestDistance = Float.MAX_VALUE;
		for (Enemy e : world.enemies) {
			float d = e.distanceTo(x, y);
			if (!e.dead && d < bestDistance) {
				bestDistance = d;
				best = e;
			}
		}
		return best;
	}

	void step(float h) {
		if (blazeTime > 0) trailFlames(h);
	}

	// Pool contacts set damping during the collision pass, and it holds for exactly the next physics step.
	void restoreSurfaces() {
		Player player = world.player;
		player.setDamping(player.baseDamping);
		for (Enemy e : world.enemies) e.setDamping(e.baseDamping);
	}

	private void playerInPool(Player player, Hazard pool) {
		if (player.dead || pool.playerMade || !pool.covers(player)) return;
		float h = World.STEP;
		Element mine = player.element;
		if (pool.element.beats() == mine) {
			hurtPlayer(pool.element, pool.x(), pool.y());
		} else if (mine.beats() == pool.element) {
			if (pool.shrunkAwayBy(14 * h)) cleansed(pool);
		} else if (mine == pool.element) {
			world.charge(0.12f * h);
			player.setDamping(player.baseDamping * 0.7f);
		} else {
			flow(player, pool);
		}
	}

	private void cleansed(Hazard pool) {
		world.charge(0.2f);
		world.addScore(150 * world.multiplier(), pool.x(), pool.y(), pool.element.accent);
		world.fx.chain(pool.element, pool.x(), pool.y(), 30);
		world.popup("CLEANSED", pool.x(), pool.y() - 18, Palette.WHITE, 1);
	}

	private void enemyInPool(Enemy enemy, Hazard pool) {
		if (enemy.dead || !pool.covers(enemy)) return;
		if (pool.playerMade) {
			if (pool.element.beats() == enemy.element) struckDown(enemy, 1, pool.element, 0);
			else if (enemy.element.beats() == pool.element) pool.dead = true;
			return;
		}
		if (pool.element.beats() == enemy.element) struckDown(enemy, 1, pool.element, 0);
		else if (enemy.element.beats() == pool.element) pool.shrunkAwayBy(4 * World.STEP);
		else if (pool.element != enemy.element) flow(enemy, pool);
	}

	private static void flow(Body body, Hazard pool) {
		switch (pool.element) {
			case WATER -> body.setDamping(body.baseDamping * 0.2f);
			case EARTH -> body.setDamping(body.baseDamping + 7);
			case FIRE -> body.setDamping(body.baseDamping + 2.5f);
			case AIR -> {
				float dx = pool.x() - body.x(), dy = pool.y() - body.y();
				float distance = Math.max(4, (float) Math.hypot(dx, dy));
				float pull = 260, swirl = 200;
				body.accelerate((dx * pull - dy * swirl) / distance, (dy * pull + dx * swirl) / distance);
			}
		}
	}

	private void blaze() {
		Player p = world.player;
		p.kick(p.facingX * 260, p.facingY * 260);
		p.shield(0.3f);
		blazeTime = BLAZE_TIME;
		flameClock = 0;
		world.fx.ability(Element.FIRE, p.x(), p.y(), p.facingX, p.facingY);
		world.addShake(2);
	}

	private void trailFlames(float h) {
		blazeTime -= h;
		flameClock -= h;
		if (flameClock > 0) return;
		flameClock = FLAME_SPACING;
		Player p = world.player;
		world.addHazard(Hazard.flame(p.x(), p.y()));
	}

	private void tide() {
		Player p = world.player;
		float px = p.x(), py = p.y();
		for (Enemy e : List.copyOf(world.enemies)) {
			if (e.dead || e.distanceTo(px, py) > TIDE_RADIUS + e.radius) continue;
			if (Element.WATER.beats() == e.element && struckDown(e, 1, Element.WATER, 0)) continue;
			e.pushFrom(px, py, 260);
			e.slow = 2.2f;
		}
		for (Bolt b : world.bolts) {
			if (!b.friendly && Math.hypot(b.x() - px, b.y() - py) < TIDE_RADIUS) deflect(b, px, py);
		}
		shrinkPools(Element.FIRE, px, py, TIDE_RADIUS, 12);
		world.fx.ability(Element.WATER, px, py, p.facingX, p.facingY);
		world.fx.shockwave(Element.WATER, px, py, TIDE_RADIUS);
		world.addShake(3);
	}

	private void quake() {
		Player p = world.player;
		float px = p.x(), py = p.y();
		for (Enemy e : List.copyOf(world.enemies)) {
			if (e.dead || e.distanceTo(px, py) > QUAKE_RADIUS + e.radius) continue;
			if (Element.EARTH.beats() == e.element && struckDown(e, 1, Element.EARTH, 0)) continue;
			if (e.stunnable()) e.stun = 1.6f;
			e.pushFrom(px, py, 80);
		}
		for (Bolt b : world.bolts) {
			if (!b.friendly && Math.hypot(b.x() - px, b.y() - py) < QUAKE_RADIUS) b.dead = true;
		}
		shrinkPools(Element.AIR, px, py, QUAKE_RADIUS, 14);
		world.fx.ability(Element.EARTH, px, py, p.facingX, p.facingY);
		world.fx.shockwave(Element.EARTH, px, py, QUAKE_RADIUS);
		world.fx.hitStop(0.05f);
		world.addShake(5);
	}

	private void blink() {
		Player p = world.player;
		float fromX = p.x(), fromY = p.y();
		float dx = p.facingX, dy = p.facingY;
		float travelled = 0;
		while (travelled + 3 <= BLINK_DISTANCE) {
			float nx = fromX + dx * (travelled + 3), ny = fromY + dy * (travelled + 3);
			if (world.arena.blocked(nx, ny, p.radius + 1)) break;
			travelled += 3;
		}
		float toX = fromX + dx * travelled, toY = fromY + dy * travelled;
		for (Enemy e : List.copyOf(world.enemies)) {
			if (e.dead || distanceToSegment(e, fromX, fromY, toX, toY) > e.radius + 7) continue;
			if (Element.AIR.beats() == e.element && struckDown(e, 1, Element.AIR, 0)) continue;
			e.pushFrom(toX, toY, 150);
		}
		for (Bolt b : world.bolts) {
			if (b.friendly || distanceToSegment(b.x(), b.y(), fromX, fromY, toX, toY) > 8) continue;
			deflect(b, fromX, fromY);
		}
		world.fx.ability(Element.AIR, fromX, fromY, dx, dy);
		p.moveTo(toX, toY);
		p.rememberPosition();
		p.setVelocity(dx * 120, dy * 120);
		p.shield(0.4f);
		world.fx.elementSwitch(Element.AIR, toX, toY);
	}

	private void shrinkPools(Element element, float x, float y, float radius, float amount) {
		for (Hazard h : world.hazards) {
			if (h.playerMade || h.element != element) continue;
			if (Math.hypot(h.x() - x, h.y() - y) > radius + h.radius) continue;
			if (h.shrunkAwayBy(amount)) cleansed(h);
		}
	}

	private static float distanceToSegment(Body body, float ax, float ay, float bx, float by) {
		return distanceToSegment(body.x(), body.y(), ax, ay, bx, by);
	}

	private static float distanceToSegment(float px, float py, float ax, float ay, float bx, float by) {
		float abx = bx - ax, aby = by - ay;
		float lengthSquared = abx * abx + aby * aby;
		float t = lengthSquared == 0 ? 0 : ((px - ax) * abx + (py - ay) * aby) / lengthSquared;
		t = Math.max(0, Math.min(1, t));
		return (float) Math.hypot(px - (ax + abx * t), py - (ay + aby * t));
	}

	private void surge() {
		Player p = world.player;
		float px = p.x(), py = p.y();
		for (Enemy e : List.copyOf(world.enemies)) {
			if (e.dead) continue;
			if (e.distanceTo(px, py) < SURGE_RADIUS) struckDown(e, e instanceof Boss ? 3 : e.hp, p.element, 0);
			else e.pushFrom(px, py, 160);
		}
		for (Bolt b : world.bolts) {
			b.dead = true;
			world.fx.boltPop(b.element, b.x(), b.y());
		}
		for (Element e : Element.values()) shrinkPools(e, px, py, SURGE_RADIUS, 20);
		world.surgeCharge = 0;
		world.fx.surge(px, py);
		world.fx.hitStop(0.12f);
		world.flash = 1;
		world.addShake(8);
	}
}
