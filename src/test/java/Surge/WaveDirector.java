package Surge;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import nl.klimdanick.E2.Core.Rendering.ShapeBatch;

final class WaveDirector {

	static final class Telegraph {
		final float x, y;
		final Element element;
		final Wisp.Kind kind;
		float age;

		Telegraph(float x, float y, Element element, Wisp.Kind kind) {
			this.x = x;
			this.y = y;
			this.element = element;
			this.kind = kind;
		}
	}

	static final float BANNER_TIME = 2.6f;
	private static final float TELEGRAPH_TIME = 0.9f;
	private static final float INTERMISSION = 2.5f;

	int wave;
	float banner;
	private final World world;
	private final ArrayDeque<Element> pending = new ArrayDeque<>();
	private final List<Telegraph> telegraphs = new ArrayList<>();
	private float spawnTimer, intermission;

	WaveDirector(World world) {
		this.world = world;
	}

	void start(int number) {
		wave = number;
		pending.clear();
		telegraphs.clear();
		intermission = 0;
		Element[] pool = pool(number);
		int count = Math.min(4 + number * 2, 36);
		for (int i = 0; i < count; i++) pending.add(pool[world.random.nextInt(pool.length)]);
		banner = BANNER_TIME;
		spawnTimer = 1.4f;
	}

	String hint() {
		return switch (wave) {
			case 1 -> "FIRE BEATS EARTH - RAM THEM!";
			case 2 -> "AIR IS WEAK TO EARTH - PRESS 3";
			case 3 -> "WATER IS WEAK TO AIR - PRESS 4";
			case 4 -> "ALL FOUR - WATER BEATS FIRE";
			default -> "";
		};
	}

	float pace(Wisp.Kind kind) {
		return kind == Wisp.Kind.DRIFTER ? Math.min(55 + 5 * wave, 120) : Math.min(150 + 12 * wave, 320);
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
		spawnTimer -= dt;
		if (spawnTimer <= 0 && !pending.isEmpty() && world.wisps.size() + telegraphs.size() < maxAlive()) {
			telegraphs.add(telegraph());
			spawnTimer = Math.max(0.3f, 1.0f - wave * 0.06f);
		}
		advanceTelegraphs(dt);
		boolean cleared = pending.isEmpty() && telegraphs.isEmpty() && world.wisps.isEmpty();
		if (cleared && !world.player.dead) {
			world.onWaveCleared(wave);
			intermission = INTERMISSION;
		}
	}

	private Telegraph telegraph() {
		float[] at = world.findSpawnPoint();
		boolean drift = wave >= 2 && world.random.nextFloat() < 0.3f;
		return new Telegraph(at[0], at[1], pending.poll(), drift ? Wisp.Kind.DRIFTER : Wisp.Kind.HUNTER);
	}

	private void advanceTelegraphs(float dt) {
		Iterator<Telegraph> it = telegraphs.iterator();
		while (it.hasNext()) {
			Telegraph t = it.next();
			t.age += dt;
			if (world.random.nextFloat() < dt * 45) gather(t);
			if (t.age >= TELEGRAPH_TIME) {
				it.remove();
				world.spawnWisp(t);
			}
		}
	}

	private void gather(Telegraph t) {
		double angle = world.random.nextDouble() * Math.PI * 2;
		float cos = (float) Math.cos(angle);
		float sin = (float) Math.sin(angle);
		world.particles.emit(t.element, t.x + cos * 18, t.y + sin * 18, -cos * 50, -sin * 50, 0.35f, 2f);
	}

	private int maxAlive() {
		return Math.min(5 + wave * 2, 22);
	}

	private static Element[] pool(int wave) {
		return switch (wave) {
			case 1 -> new Element[] { Element.EARTH };
			case 2 -> new Element[] { Element.EARTH, Element.AIR };
			case 3 -> new Element[] { Element.EARTH, Element.AIR, Element.WATER };
			default -> Element.values();
		};
	}

	void drawTelegraphs(ShapeBatch batch) {
		for (Telegraph t : telegraphs) {
			float progress = t.age / TELEGRAPH_TIME;
			batch.circle(t.x, t.y, 5.5f + 9 * (1 - progress), Palette.alpha(t.element.color, 0.12f));
			batch.circle(t.x, t.y, 2 + 3.5f * progress, Palette.alpha(t.element.color, 0.2f + 0.6f * progress));
		}
	}
}
