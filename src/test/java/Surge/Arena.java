package Surge;

import java.util.List;
import java.util.Random;

import nl.klimdanick.E2.Core.Entity.Collisions.BoxCollider;
import nl.klimdanick.E2.Core.Entity.Collisions.CollisionSystem;
import nl.klimdanick.E2.Core.Rendering.SpriteBatch;

final class Arena {
	static final int TILE = 16;
	static final float LEFT = 16, TOP = 40, RIGHT = 464, BOTTOM = 248;
	static final float CENTER_X = (LEFT + RIGHT) / 2, CENTER_Y = (TOP + BOTTOM) / 2;
	static final float PILLAR = 16;
	static final float[][] PILLARS = {
		{ LEFT + 112, TOP + 56 }, { RIGHT - 112, TOP + 56 }, { LEFT + 112, BOTTOM - 56 }, { RIGHT - 112, BOTTOM - 56 },
	};
	private static final float WALL = 40;
	private static final int COLUMNS = (int) (RIGHT - LEFT) / TILE, ROWS = (int) (BOTTOM - TOP) / TILE;

	private final int[] floorVariant = new int[COLUMNS * ROWS];
	private final int[] detail = new int[COLUMNS * ROWS];

	Arena() {
		Random random = new Random(7);
		for (int i = 0; i < floorVariant.length; i++) {
			floorVariant[i] = random.nextInt(10) < 6 ? 0 : 1 + random.nextInt(3);
			detail[i] = random.nextInt(9) == 0 ? random.nextInt(6) : -1;
		}
	}

	void addColliders(CollisionSystem collisions) {
		float width = RIGHT - LEFT, height = BOTTOM - TOP;
		collisions.add(new BoxCollider(LEFT - WALL / 2, CENTER_Y, WALL, height + WALL * 2, true));
		collisions.add(new BoxCollider(RIGHT + WALL / 2, CENTER_Y, WALL, height + WALL * 2, true));
		collisions.add(new BoxCollider(CENTER_X, TOP - WALL / 2, width + WALL * 2, WALL, true));
		collisions.add(new BoxCollider(CENTER_X, BOTTOM + WALL / 2, width + WALL * 2, WALL, true));
		for (float[] p : PILLARS) collisions.add(new BoxCollider(p[0], p[1], PILLAR, PILLAR, true));
	}

	boolean blocked(float x, float y, float radius) {
		if (x - radius < LEFT || x + radius > RIGHT || y - radius < TOP || y + radius > BOTTOM) return true;
		return nearPillar(x, y, radius);
	}

	static boolean nearPillar(float x, float y, float margin) {
		float reach = PILLAR / 2 + margin;
		for (float[] p : PILLARS) {
			if (Math.abs(x - p[0]) < reach && Math.abs(y - p[1]) < reach) return true;
		}
		return false;
	}

	float[] findSpawnPoint(Random random, Player player, List<Hazard> hazards, float minDistance) {
		float[] best = { CENTER_X, TOP + 20 };
		float bestClearance = -1;
		for (int attempt = 0; attempt < 60; attempt++) {
			float x = LEFT + 18 + random.nextFloat() * (RIGHT - LEFT - 36);
			float y = TOP + 18 + random.nextFloat() * (BOTTOM - TOP - 36);
			if (nearPillar(x, y, 10) || inHazard(x, y, hazards, 6)) continue;
			float clearance = player.distanceTo(x, y);
			if (clearance >= minDistance) return new float[] { x, y };
			if (clearance > bestClearance) {
				bestClearance = clearance;
				best = new float[] { x, y };
			}
		}
		return best;
	}

	static boolean inHazard(float x, float y, List<Hazard> hazards, float margin) {
		for (Hazard h : hazards) {
			if (h.distanceTo(x, y) < h.radius + margin) return true;
		}
		return false;
	}

	void drawFloor(Gfx g) {
		Sprites s = g.sprites();
		SpriteBatch ground = g.layers().ground;
		for (int row = 0; row < ROWS; row++) {
			for (int column = 0; column < COLUMNS; column++) {
				float x = LEFT + column * TILE + TILE / 2f, y = TOP + row * TILE + TILE / 2f;
				int i = row * COLUMNS + column;
				s.floor.draw(ground, floorVariant[i], x, y, s.white(1));
				if (detail[i] >= 0) s.floorDetail.draw(ground, detail[i], x, y, s.white(0.85f));
			}
		}
		drawWalls(g);
	}

	private void drawWalls(Gfx g) {
		Sprites s = g.sprites();
		SpriteBatch ground = g.layers().ground;
		int variant = 0;
		for (float x = 0; x < ElementalSurge.WIDTH; x += TILE) {
			s.wall.draw(ground, variant++ % 3, x + TILE / 2f, TOP - TILE / 2f, s.white(1));
			s.wall.draw(ground, variant % 3, x + TILE / 2f, BOTTOM + TILE / 2f, s.tint(0.7f, 0.7f, 0.75f, 1));
		}
		for (float y = TOP; y < BOTTOM; y += TILE) {
			s.wall.draw(ground, variant++ % 3, LEFT - TILE / 2f, y + TILE / 2f, s.tint(0.8f, 0.8f, 0.85f, 1));
			s.wall.draw(ground, variant % 3, RIGHT + TILE / 2f, y + TILE / 2f, s.tint(0.8f, 0.8f, 0.85f, 1));
		}
	}

	static float pillarBase(float[] pillar) {
		return pillar[1] + PILLAR / 2;
	}

	static void drawPillar(Gfx g, float[] p) {
		Sprites s = g.sprites();
		float base = pillarBase(p);
		s.pillar.draw(g.layers().actors, 0, p[0], base - s.pillar.height / 2f, s.white(1));
	}
}
