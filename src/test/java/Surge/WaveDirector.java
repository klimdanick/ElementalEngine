package Surge;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

final class WaveDirector {

	enum Kind {
		WISP(1, 1, 4), DRIFTER(1, 2, 2), CASTER(3, 3, 2), CHARGER(2, 4, 2), BRUTE(4, 6, 1), SHIFTER(2, 7, 2);

		final int cost, unlock, weight;

		Kind(int cost, int unlock, int weight) {
			this.cost = cost;
			this.unlock = unlock;
			this.weight = weight;
		}
	}

	static final class Telegraph {
		final float x, y;
		final Element element;
		final Kind kind;
		float age;

		Telegraph(float x, float y, Element element, Kind kind) {
			this.x = x;
			this.y = y;
			this.element = element;
			this.kind = kind;
		}
	}

	private record Spawn(Kind kind, Element element) {}

	static final float BANNER_TIME = 3f;
	static final int BOSS_EVERY = 5;
	private static final float TELEGRAPH_TIME = 0.9f;
	private static final float INTERMISSION = 2.5f;
	private static final float BOSS_ENTRANCE = 1.6f;

	int wave;
	float banner;
	boolean bossWave;
	private final World world;
	private final ArrayDeque<Spawn> pending = new ArrayDeque<>();
	private final List<Telegraph> telegraphs = new ArrayList<>();
	private float spawnTimer, intermission, bossTimer;
	private boolean bossPending;

	WaveDirector(World world) {
		this.world = world;
	}

	void start(int number) {
		wave = number;
		bossWave = number % BOSS_EVERY == 0;
		pending.clear();
		telegraphs.clear();
		intermission = 0;
		bossPending = bossWave;
		bossTimer = BOSS_ENTRANCE;
		int budget = bossWave ? 3 + number : Math.min(6 + 4 * number, 80);
		Element[] pool = pool(number);
		while (budget > 0) {
			Kind kind = pickKind(budget);
			pending.add(new Spawn(kind, pool[world.random.nextInt(pool.length)]));
			budget -= kind.cost;
		}
		placeHazards(number);
		banner = BANNER_TIME;
		spawnTimer = bossWave ? 4f : 1.4f;
	}

	private Kind pickKind(int budget) {
		int total = 0;
		for (Kind k : Kind.values()) {
			if (affordable(k, budget)) total += k.weight;
		}
		int roll = world.random.nextInt(total);
		for (Kind k : Kind.values()) {
			if (!affordable(k, budget)) continue;
			roll -= k.weight;
			if (roll < 0) return k;
		}
		return Kind.WISP;
	}

	private boolean affordable(Kind kind, int budget) {
		return kind.unlock <= wave && (kind.cost <= budget || kind == Kind.WISP);
	}

	String title() {
		return bossWave ? "BOSS WAVE " + wave : "WAVE " + wave;
	}

	String hint() {
		if (bossWave) return "HIT THE HEART WITH WHAT BEATS ITS COLOUR";
		return switch (wave) {
			case 1 -> "FIRE BEATS EARTH - RAM THEM!";
			case 2 -> "SPACE: ELEMENT POWER - EACH ELEMENT HAS ONE";
			case 3 -> "CASTERS: ABSORB, DODGE OR DEFLECT THEIR BOLTS";
			case 4 -> "CHARGERS WIND UP - STEP OUT OF THE RED LINE";
			case 6 -> "BRUTES TAKE THREE HITS";
			case 7 -> "SHIFTERS CHANGE ELEMENT WHEN THEY FLASH";
			case 8 -> "KILLS BURST - CHAIN THEM THROUGH A CROWD";
			default -> "";
		};
	}

	float pace(Kind kind) {
		float scale = Math.min(1.9f, 1 + 0.07f * (wave - 1));
		return switch (kind) {
			case CASTER -> 140 * scale;
			case BRUTE -> 170 * scale;
			default -> 150 * scale;
		};
	}

	boolean between() {
		return intermission > 0;
	}

	void update(float dt) {
		banner = Math.max(0, banner - dt);
		if (intermission > 0) {
			intermission -= dt;
			if (intermission <= 0) start(wave + 1);
			return;
		}
		if (bossPending) enterBoss(dt);
		spawnTimer -= dt;
		if (spawnTimer <= 0 && !pending.isEmpty() && world.enemies.size() + telegraphs.size() < maxAlive()) {
			Spawn next = pending.poll();
			float[] at = world.arena.findSpawnPoint(world.random, world.player, world.hazards, 100);
			telegraph(at[0], at[1], next.element(), next.kind());
			spawnTimer = Math.max(0.3f, 0.9f - wave * 0.06f) * (bossWave ? 2.2f : 1f);
		}
		advanceTelegraphs(dt);
		boolean cleared = !bossPending && pending.isEmpty() && telegraphs.isEmpty() && world.enemies.isEmpty();
		if (cleared && !world.player.dead) {
			world.onWaveCleared(wave, bossWave);
			intermission = INTERMISSION;
		}
	}

	private void enterBoss(float dt) {
		bossTimer -= dt;
		float x = world.player.x() < Arena.CENTER_X ? Arena.RIGHT - 80 : Arena.LEFT + 80;
		float y = Arena.CENTER_Y;
		world.fx.telegraph(Element.values()[(int) (bossTimer * 6) & 3], x, y, 1 - bossTimer / BOSS_ENTRANCE, dt);
		if (bossTimer > 0) return;
		bossPending = false;
		int tier = wave / BOSS_EVERY - 1;
		Element element = world.player.element.next();
		world.spawn(new Boss(x, y, element, tier, world.random.nextFloat() * 6.28f));
		world.fx.shockwave(element, x, y, 90);
		world.addShake(6);
	}

	void telegraph(float x, float y, Element element, Kind kind) {
		telegraphs.add(new Telegraph(x, y, element, kind));
	}

	private void advanceTelegraphs(float dt) {
		Iterator<Telegraph> it = telegraphs.iterator();
		while (it.hasNext()) {
			Telegraph t = it.next();
			t.age += dt;
			world.fx.telegraph(t.element, t.x, t.y, t.age / TELEGRAPH_TIME, dt);
			if (t.age >= TELEGRAPH_TIME) {
				it.remove();
				world.spawn(create(t));
			}
		}
	}

	private Enemy create(Telegraph t) {
		float x = t.x, y = t.y;
		Player player = world.player;
		// The spot was clear when the telegraph appeared, but the player may have run onto it since.
		if (player.distanceTo(x, y) < player.radius + 24) {
			float[] elsewhere = world.arena.findSpawnPoint(world.random, player, world.hazards, 100);
			x = elsewhere[0];
			y = elsewhere[1];
		}
		float phase = world.random.nextFloat() * (float) Math.PI * 2;
		float pace = pace(t.kind);
		Element e = t.element;
		return switch (t.kind) {
			case WISP -> new Wisp(x, y, e, false, pace, phase);
			case DRIFTER -> new Wisp(x, y, e, true, pace, phase);
			case CASTER -> new Caster(x, y, e, pace, phase);
			case CHARGER -> new Charger(x, y, e, pace, phase);
			case BRUTE -> new Brute(x, y, e, pace, phase);
			case SHIFTER -> new Shifter(x, y, e, pace, phase);
		};
	}

	private int maxAlive() {
		return bossWave ? 4 + wave / 4 : Math.min(5 + 2 * wave, 18);
	}

	private void placeHazards(int number) {
		int target = number < 2 ? 0 : Math.min(1 + number / 3, 4);
		long existing = world.hazards.stream().filter(h -> !h.playerMade).count();
		Element[] pool = pool(Math.max(number, 4));
		for (int i = 0; i < target - existing; i++) {
			float radius = 16 + world.random.nextInt(11);
			float[] at = clearSpot(radius);
			if (at == null) continue;
			Element element = pool[world.random.nextInt(pool.length)];
			world.addHazard(Hazard.pool(element, at[0], at[1], radius));
		}
	}

	private float[] clearSpot(float radius) {
		for (int attempt = 0; attempt < 30; attempt++) {
			float[] at = world.arena.findSpawnPoint(world.random, world.player, world.hazards, 70);
			boolean roomy = !world.arena.blocked(at[0], at[1], radius) && !Arena.nearPillar(at[0], at[1], radius + 6);
			if (roomy && !Arena.inHazard(at[0], at[1], world.hazards, radius + 12)) return at;
		}
		return null;
	}

	private static Element[] pool(int wave) {
		return switch (wave) {
			case 1 -> new Element[] { Element.EARTH };
			case 2 -> new Element[] { Element.EARTH, Element.AIR };
			case 3 -> new Element[] { Element.EARTH, Element.AIR, Element.WATER };
			default -> Element.values();
		};
	}

	void drawTelegraphs(Gfx g, float time) {
		Sprites s = g.sprites();
		for (Telegraph t : telegraphs) {
			float progress = Math.min(1, t.age / TELEGRAPH_TIME);
			float size = 24 * (1.4f - 0.5f * progress);
			s.telegraph.drawSized(g.layers().ground, (int) (time * 10), t.x, t.y, size, size, time * 120, s.tint(t.element.color, 0.4f + 0.6f * progress));
		}
	}
}
