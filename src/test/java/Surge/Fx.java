package Surge;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Utils.E2Color;

import Surge.PixelParticles.Bit;

final class Fx {
	private static final int FIRE_CAPACITY = 1700, WATER_CAPACITY = 1200, EARTH_CAPACITY = 1400;
	private static final int AIR_CAPACITY = 900, SPARK_CAPACITY = 800;
	// SpriteBatch holds 10000 sprites per upload; staying below that keeps every layer to a single upload.
	private static final int SPRITE_BUDGET = 8000;
	private static final int MIN_HALOS = 150, MAX_HALOS = 2500;
	private static final int MAX_WAVES = 128, MAX_DECALS = 40, MAX_FLARES = 512;
	private static final float MAX_HIT_STOP = 0.25f;
	// Effects keep creeping during a hit-stop so the freeze reads as impact rather than a stalled frame.
	private static final float HIT_STOP_CREEP = 0.1f;
	private static final float SHOCKWAVE_TIME = 0.35f;
	private static final float RING_GLOW = 0.55f;
	private static final float SMALL_RING = 22f;
	private static final float DECAL_LIFE = 8f, DECAL_FADE = 3f, DECAL_APPEAR = 0.12f, DECAL_HEAT = 1.6f;
	private static final float WISP_RATE = 14f, BOLT_RATE = 70f;
	private static final float WISP_HEAT = 0.6f, BOLT_HEAT = 1.3f;
	private static final float TELEGRAPH_RADIUS = 28f;
	private static final float HAZARD_DENSITY = 0.011f, HAZARD_MAX_RATE = 120f;

	private static final E2Color HEAL = new E2Color(0.45f, 1.00f, 0.60f, 1f);
	private static final E2Color HEAL_DEEP = new E2Color(0.10f, 0.45f, 0.25f, 1f);
	private static final E2Color DANGER_DEEP = new E2Color(0.45f, 0.04f, 0.08f, 1f);
	private static final Map<Element, E2Color> SCORCH_TINT = new EnumMap<>(Map.of(
			Element.FIRE, new E2Color(0.10f, 0.05f, 0.04f, 0.85f),
			Element.WATER, new E2Color(0.04f, 0.10f, 0.20f, 0.60f),
			Element.EARTH, new E2Color(0.16f, 0.11f, 0.06f, 0.85f),
			Element.AIR, new E2Color(0.55f, 0.65f, 0.70f, 0.18f)));

	private static final class Wave {
		Atlas.Sprite sprite;
		float x, y, from, to, age, duration, alpha;
		boolean solid, active;
		final E2Color start = new E2Color(1f, 1f, 1f, 1f), end = new E2Color(1f, 1f, 1f, 1f);

		Wave tint(E2Color start, E2Color end) {
			copy(start, this.start);
			copy(end, this.end);
			return this;
		}

		Wave delayed(float seconds) {
			age = -seconds;
			return this;
		}

		Wave opacity(float alpha) {
			this.alpha = alpha;
			return this;
		}
	}

	private static final class Decal {
		float x, y, size, rotation, age;
		boolean hot, active;
		final E2Color tint = new E2Color(0f, 0f, 0f, 1f);
	}

	private static final class Flare {
		Atlas.Sprite sprite;
		float x, y, size;
		final E2Color color = new E2Color(1f, 1f, 1f, 1f);
	}

	private static final class Scheduled {
		float wait;
		final Runnable action;

		Scheduled(float wait, Runnable action) {
			this.wait = wait;
			this.action = action;
		}
	}

	private final Layers layers;
	private final FireParticles fire;
	private final WaterParticles water;
	private final EarthParticles earth;
	private final AirParticles air;
	private final SparkParticles sparks;
	private final ElementalParticles[] byElement = new ElementalParticles[Element.values().length];
	private final PixelParticles[] systems;
	private final Atlas.Sprite ring, ringThin, glowS, glowM, glowL, scorchMark;
	private final Wave[] waves = new Wave[MAX_WAVES];
	private final Decal[] decals = new Decal[MAX_DECALS];
	private final Flare[] flares = new Flare[MAX_FLARES];
	private final List<Scheduled> scheduled = new ArrayList<>();
	private final Random random = new Random();
	private final E2Color scratch = new E2Color(1f, 1f, 1f, 1f);
	private int waveCursor, decalCursor, flareCount;
	private float hitStop;

	Fx(Renderer renderer, Atlas atlas, Layers layers) {
		this.layers = layers;
		fire = new FireParticles(FIRE_CAPACITY, renderer, atlas, layers);
		water = new WaterParticles(WATER_CAPACITY, renderer, atlas, layers);
		earth = new EarthParticles(EARTH_CAPACITY, renderer, atlas, layers);
		air = new AirParticles(AIR_CAPACITY, renderer, atlas, layers);
		sparks = new SparkParticles(SPARK_CAPACITY, renderer, atlas, layers);
		for (ElementalParticles system : new ElementalParticles[] { fire, water, earth, air }) {
			byElement[system.element.ordinal()] = system;
		}
		systems = new PixelParticles[] { fire, water, earth, air, sparks };
		ring = atlas.get("ring");
		ringThin = atlas.get("ring_thin");
		glowS = atlas.get("glow_s");
		glowM = atlas.get("glow_m");
		glowL = atlas.get("glow_l");
		scorchMark = atlas.get("scorch");
		for (int i = 0; i < waves.length; i++) waves[i] = new Wave();
		for (int i = 0; i < decals.length; i++) decals[i] = new Decal();
		for (int i = 0; i < flares.length; i++) flares[i] = new Flare();
	}

	private ElementalParticles of(Element e) {
		return byElement[e.ordinal()];
	}

	void update(float dt) {
		hitStop = Math.max(0, hitStop - dt);
		float fxDt = hitStop > 0 ? dt * HIT_STOP_CREEP : dt;
		runScheduled(fxDt);
		for (PixelParticles system : systems) system.update(fxDt);
		// Trails only emit while playerTrail keeps being called, so a player that stops reporting leaves no trail.
		for (ElementalParticles system : byElement) system.trail.stop();
		for (Wave w : waves) {
			if (w.active && (w.age += fxDt) >= w.duration) w.active = false;
		}
		for (Decal d : decals) {
			if (d.active && (d.age += dt) >= DECAL_LIFE) d.active = false;
		}
	}

	private void runScheduled(float dt) {
		for (int i = 0; i < scheduled.size();) {
			Scheduled s = scheduled.get(i);
			s.wait -= dt;
			if (s.wait > 0) {
				i++;
				continue;
			}
			scheduled.remove(i);
			s.action.run();
		}
	}

	void drawDecals() {
		for (Decal d : decals) {
			if (d.active) drawDecal(d);
		}
	}

	void draw(float time) {
		int sprites = flareCount, live = 0, bright = 0;
		for (Decal d : decals) {
			if (d.active) sprites += 2;
		}
		for (Wave w : waves) {
			if (w.active && w.age >= 0) {
				drawWave(w);
				sprites += 2;
			}
		}
		for (PixelParticles system : systems) {
			live += system.live();
			bright += system.bright();
		}
		int halos = clamp(SPRITE_BUDGET - live - sprites, MIN_HALOS, MAX_HALOS);
		int haloStride = (bright + halos - 1) / halos;
		for (PixelParticles system : systems) {
			system.beginDraw(time, haloStride);
			system.renderAll();
		}
		for (int i = 0; i < flareCount; i++) {
			Flare f = flares[i];
			f.sprite.drawSized(layers.glow, 0, f.x, f.y, f.size, f.size, 0, f.color);
		}
		flareCount = 0;
	}

	void clear() {
		for (PixelParticles system : systems) system.clear();
		for (ElementalParticles system : byElement) system.trail.reset();
		for (Wave w : waves) w.active = false;
		for (Decal d : decals) d.active = false;
		scheduled.clear();
		flareCount = 0;
		hitStop = 0;
	}

	void hitStop(float seconds) {
		hitStop = Math.max(hitStop, Math.min(seconds, MAX_HIT_STOP));
	}

	float timeScale() {
		return hitStop > 0 ? 0 : 1;
	}

	// ---- continuous effects ----

	void playerTrail(Element e, float x, float y, float vx, float vy, boolean active) {
		for (ElementalParticles system : byElement) system.trail.follow(x, y, vx, vy, active && system.element == e);
	}

	void wispTrail(Element e, float x, float y, float vx, float vy, float dt) {
		ElementalParticles system = of(e);
		for (int i = count(WISP_RATE, dt); i > 0; i--) {
			float driftX = -vx * 0.1f + jitter(8), driftY = -vy * 0.1f + jitter(8);
			system.wake(system.spawn(x + jitter(2), y + jitter(2)), driftX, driftY, WISP_HEAT);
		}
	}

	void bolt(Element e, float x, float y, float vx, float vy, float dt) {
		ElementalParticles system = of(e);
		for (int i = count(BOLT_RATE, dt); i > 0; i--) {
			float back = range(0, dt);
			float sx = x - vx * back + jitter(1.5f), sy = y - vy * back + jitter(1.5f);
			float driftX = -vx * 0.15f + jitter(12), driftY = -vy * 0.15f + jitter(12);
			system.wake(system.spawn(sx, sy), driftX, driftY, BOLT_HEAT);
		}
		glow(e.color, x, y, 12, 0.45f);
	}

	void telegraph(Element e, float x, float y, float progress, float dt) {
		float radius = TELEGRAPH_RADIUS * (1 - 0.4f * progress);
		for (int i = count(25 + 110 * progress, dt); i > 0; i--) {
			float a = angle(), r = radius * range(0.7f, 1.15f);
			float life = range(0.3f, 0.45f), speed = r / life;
			float c = cos(a), s = sin(a);
			Bit b = sparks.at(x + c * r, y + s * r, -c * speed - s * speed * 0.3f, -s * speed + c * speed * 0.3f, life);
			float roll = random.nextFloat();
			if (roll < 0.4f) sparks.spark(b, e);
			else if (roll < 0.7f) sparks.mote(b, e);
			else sparks.streak(b, e);
			b.drifting(0, 0);
		}
		float pulse = progress * 3 % 1;
		flare(ringThin, e.accent, x, y, radius * 2.2f, 0.15f + 0.4f * progress);
		flare(ringThin, e.color, x, y, radius * 2.2f * (1 - pulse), 0.5f * pulse);
		glow(e.color, x, y, 8 + 22 * progress, 0.2f + 0.45f * progress);
	}

	void hazardAmbient(Element e, float x, float y, float radius, float dt) {
		ElementalParticles system = of(e);
		for (int i = count(Math.min(HAZARD_MAX_RATE, HAZARD_DENSITY * radius * radius), dt); i > 0; i--) {
			float a = angle(), r = radius * (float) Math.sqrt(random.nextFloat());
			system.ambient(x + cos(a) * r, y + sin(a) * r, x, y, radius);
		}
	}

	void glow(E2Color color, float x, float y, float radius, float alpha) {
		float size = radius * 2;
		Atlas.Sprite sprite = size <= glowS.width ? glowS : size <= glowM.width ? glowM : glowL;
		flare(sprite, color, x, y, size, alpha);
	}

	private void flare(Atlas.Sprite sprite, E2Color color, float x, float y, float size, float alpha) {
		if (flareCount == flares.length || alpha <= 0) return;
		Flare f = flares[flareCount++];
		f.sprite = sprite;
		f.x = x;
		f.y = y;
		f.size = size;
		copy(color, f.color);
		f.color.a = alpha;
	}

	// ---- one-shot events ----

	void spawn(Element e, float x, float y) {
		shockwave(e, x, y, 22);
		pulse(e.accent, x, y, 26, 0.2f, 0.8f);
		debris(e, x, y, 14, 30, 90);
		for (int i = 0; i < 8; i++) {
			sparks.spark(sparks.at(x + jitter(6), y + jitter(3), jitter(10), -range(40, 90), range(0.3f, 0.5f)), e);
		}
	}

	void absorb(Element victim, Element by, float x, float y) {
		debris(victim, x, y, 24, 40, 140);
		for (int i = 0; i < 6; i++) {
			float a = angle(), speed = range(150, 260);
			Bit b = sparks.at(x, y, cos(a) * speed, sin(a) * speed, range(0.2f, 0.35f));
			sparks.streak(b, by).drifting(5, 0).glowing(6);
		}
		for (int i = 0; i < 4; i++) {
			Bit b = sparks.at(x + jitter(8), y + jitter(8), jitter(20), -range(10, 30), range(0.4f, 0.7f));
			sparks.star(b, victim.accent, victim.color);
		}
		shockwave(victim, x, y, 28);
		ring(x, y, 36, 0.3f).tint(by.accent, by.color).delayed(0.05f).opacity(0.7f);
		pulse(PixelParticles.HOT, x, y, 30, 0.18f, 1f);
	}

	void chain(Element e, float x, float y, float radius) {
		ring(x, y, radius, 0.3f).tint(e.accent, e.color);
		pulse(e.color, x, y, radius * 0.8f, 0.25f, 0.6f);
		ElementalParticles system = of(e);
		int count = clamp((int) (radius * 0.5f), 10, 48);
		for (int i = 0; i < count; i++) {
			float a = i * PixelParticles.TAU / count + jitter(0.1f);
			system.debris(x, y, a, radius * range(1.6f, 2.4f));
		}
	}

	void hurt(Element source, float x, float y) {
		for (int i = 0; i < 16; i++) {
			float a = angle(), speed = range(120, 240);
			Bit b = sparks.at(x, y, cos(a) * speed, sin(a) * speed, range(0.2f, 0.3f));
			if (i % 3 == 0) sparks.streak(b, source).glowing(5);
			else sparks.streak(b, PixelParticles.HOT, Palette.DANGER, DANGER_DEEP).glowing(6);
			b.drifting(6, 0);
		}
		for (int i = 0; i < 5; i++) {
			float a = angle(), speed = range(40, 90);
			Bit b = sparks.at(x, y, cos(a) * speed, sin(a) * speed, range(0.25f, 0.4f));
			sparks.spark(b, Palette.WHITE, Palette.DANGER, DANGER_DEEP);
		}
		pulse(Palette.DANGER, x, y, 22, 0.15f, 0.9f);
		ring(x, y, 16, 0.2f).tint(Palette.WHITE, Palette.DANGER);
	}

	void death(float x, float y) {
		explosion(x, y, 1f);
	}

	void elementSwitch(Element e, float x, float y) {
		int count = 18;
		for (int i = 0; i < count; i++) {
			float a = i * PixelParticles.TAU / count, c = cos(a), s = sin(a);
			sparks.spark(sparks.at(x + c * 4, y + s * 4, c * 75, s * 75, range(0.3f, 0.4f)), e).drifting(4, 0);
		}
		debris(e, x, y, 8, 30, 60);
		for (int i = 0; i < 4; i++) {
			Bit b = sparks.at(x + jitter(6), y + jitter(4), jitter(8), -range(20, 40), range(0.4f, 0.6f));
			sparks.star(b, e.accent, e.color);
		}
		ring(x, y, 18, 0.25f).tint(e.accent, e.color);
		pulse(e.color, x, y, 20, 0.2f, 0.7f);
	}

	void ability(Element e, float x, float y, float dirX, float dirY) {
		float length = (float) Math.hypot(dirX, dirY);
		float dx = length > 0.001f ? dirX / length : 1, dy = length > 0.001f ? dirY / length : 0;
		switch (e) {
			case FIRE -> flameBurst(x, y, -dx, -dy);
			case WATER -> tidalRing(x, y);
			case EARTH -> quake(x, y);
			case AIR -> gust(x, y, dx, dy);
		}
	}

	private void flameBurst(float x, float y, float backX, float backY) {
		float heading = (float) Math.atan2(backY, backX);
		for (int i = 0; i < 44; i++) {
			float a = heading + jitter(0.6f), speed = range(40, 160);
			fire.ember(fire.at(x + jitter(3), y + jitter(3), cos(a) * speed, sin(a) * speed, range(0.4f, 0.8f)));
		}
		for (int i = 0; i < 14; i++) {
			float a = heading + jitter(0.4f), speed = range(120, 220);
			fire.cinder(fire.at(x, y, cos(a) * speed, sin(a) * speed, range(0.2f, 0.35f)));
		}
		for (int i = 0; i < 10; i++) {
			float along = range(4, 16), sx = x + backX * along, sy = y + backY * along;
			Bit b = fire.at(sx, sy, backX * 20 + jitter(10), backY * 20 - 10, range(0.9f, 1.4f));
			fire.soot(b, 0.45f).sized(1.3f, 1.9f);
		}
		pulse(Element.FIRE.accent, x, y, 36, 0.25f, 0.9f);
		shockwave(Element.FIRE, x, y, 26);
		scorch(x, y, 22, Element.FIRE);
	}

	private void tidalRing(float x, float y) {
		Element e = Element.WATER;
		shockwave(e, x, y, 52);
		ring(x, y, 64, 0.45f).tint(Palette.WHITE, e.accent).delayed(0.08f).opacity(0.6f);
		for (int i = 0; i < 40; i++) {
			float a = angle(), speed = range(50, 120), c = cos(a), s = sin(a);
			water.drop(water.at(x + c * 6, y + s * 6, c * speed, s * speed, 1), 2, range(50, 120));
		}
		for (int i = 0; i < 16; i++) {
			float a = angle(), c = cos(a), s = sin(a);
			water.mist(water.at(x + c * 14, y + s * 14, c * 40, s * 40, range(0.8f, 1.2f)));
		}
		for (int i = 0; i < 12; i++) {
			float a = angle(), speed = range(90, 150);
			water.droplet(water.at(x, y, cos(a) * speed, sin(a) * speed, range(0.3f, 0.5f))).glowing(5);
		}
		pulse(e.color, x, y, 44, 0.3f, 0.6f);
	}

	private void quake(float x, float y) {
		Element e = Element.EARTH;
		shockwave(e, x, y, 46);
		int puffs = 28;
		for (int i = 0; i < puffs; i++) {
			float a = i * PixelParticles.TAU / puffs + jitter(0.1f), speed = range(60, 110);
			float c = cos(a), s = sin(a);
			Bit b = earth.at(x + c * 8, y + s * 8, c * speed, s * speed, range(0.6f, 1f));
			earth.dust(b, 0.55f).drifting(4, -4).sized(1.4f, 2.2f);
		}
		for (int i = 0; i < 26; i++) {
			float a = angle(), speed = range(30, 110);
			earth.stone(earth.at(x, y, cos(a) * speed, sin(a) * speed, 1), 0, range(80, 170));
		}
		scorch(x, y, 40, e);
		pulse(e.accent, x, y, 30, 0.2f, 0.5f);
	}

	private void gust(float x, float y, float dx, float dy) {
		Element e = Element.AIR;
		float perpX = -dy, perpY = dx;
		for (int i = 0; i < 40; i++) {
			float along = range(-10, 50), off = jitter(14), speed = range(150, 320), side = jitter(30);
			float sx = x + dx * along + perpX * off, sy = y + dy * along + perpY * off;
			Bit b = air.at(sx, sy, dx * speed + perpX * side, dy * speed + perpY * side, range(0.25f, 0.45f));
			air.gust(b).curling(jitter(1.5f));
		}
		for (int i = 0; i < 12; i++) {
			float along = range(0, 40), off = jitter(10), speed = range(60, 140);
			float sx = x + dx * along + perpX * off, sy = y + dy * along + perpY * off;
			air.swirl(air.at(sx, sy, dx * speed, dy * speed, range(0.5f, 0.8f)), i % 2 == 0 ? 5 : -5);
		}
		ring(x, y, 24, 0.25f).tint(e.accent, e.color);
		pulse(e.accent, x, y, 28, 0.2f, 0.5f);
	}

	void shockwave(Element e, float x, float y, float radius) {
		ring(x, y, radius, SHOCKWAVE_TIME).tint(e.accent, e.color);
		pulse(e.color, x, y, radius * 0.9f, 0.25f, 0.55f);
	}

	void surge(float x, float y) {
		pulse(PixelParticles.HOT, x, y, 260, 0.45f, 0.75f);
		Element[] elements = Element.values();
		for (int k = 0; k < elements.length; k++) {
			Element e = elements[k];
			ring(x, y, 300, 0.7f).tint(e.accent, e.color).delayed(k * 0.08f);
			ring(x, y, 60 + 20 * k, 0.4f).tint(Palette.WHITE, e.accent).delayed(k * 0.05f);
			pulse(e.color, x, y, 90 + 30 * k, 0.5f, 0.35f);
			debris(e, x, y, 26, 100, 300);
		}
		for (int i = 0; i < 50; i++) {
			Element e = elements[i % elements.length];
			Bit b = sparks.at(x + jitter(220), y + jitter(130), jitter(6), -range(5, 15), range(0.6f, 1.2f));
			sparks.star(b, e.accent, e.color);
		}
		for (int i = 0; i < 24; i++) {
			float a = angle(), speed = range(250, 400);
			Bit b = sparks.at(x, y, cos(a) * speed, sin(a) * speed, range(0.3f, 0.5f));
			sparks.streak(b, PixelParticles.HOT, Palette.WHITE, Palette.DIM).glowing(6);
		}
	}

	void boltPop(Element e, float x, float y) {
		debris(e, x, y, 8, 20, 70);
		pulse(e.color, x, y, 12, 0.12f, 0.7f);
		ring(x, y, 10, 0.18f).tint(e.accent, e.color);
	}

	void deflect(Element e, float x, float y) {
		for (int i = 0; i < 12; i++) {
			float a = angle(), speed = range(140, 260);
			Bit b = sparks.at(x, y, cos(a) * speed, sin(a) * speed, range(0.15f, 0.25f));
			sparks.streak(b, PixelParticles.HOT, Palette.WHITE, e.accent).drifting(7, 0).glowing(5);
		}
		for (int i = 0; i < 2; i++) {
			sparks.star(sparks.at(x + jitter(4), y + jitter(4), 0, 0, range(0.25f, 0.4f)), Palette.WHITE, e.accent);
		}
		pulse(Palette.WHITE, x, y, 18, 0.12f, 1f);
		ring(x, y, 14, 0.15f).tint(Palette.WHITE, e.accent);
	}

	void pickup(Element e, float x, float y) {
		for (int i = 0; i < 7; i++) {
			Bit b = sparks.at(x + jitter(4), y + jitter(3), jitter(18), -range(25, 60), range(0.4f, 0.7f));
			if (i % 2 == 0) sparks.star(b, e.accent, e.color);
			else sparks.spark(b, e).glowing(6);
			b.lift = -20;
		}
		pulse(e.accent, x, y, 14, 0.2f, 0.6f);
	}

	void heal(float x, float y) {
		int count = 14;
		for (int i = 0; i < count; i++) {
			float a = i * PixelParticles.TAU / count;
			Bit b = sparks.at(x + cos(a) * 10, y + sin(a) * 6, 0, -range(20, 50), range(0.5f, 0.8f));
			if (i % 2 == 0) sparks.star(b, HEAL, HEAL_DEEP);
			else sparks.spark(b, Palette.WHITE, HEAL, HEAL_DEEP).drifting(1, 0);
			b.curling(1.5f);
		}
		pulse(HEAL, x, y, 26, 0.3f, 0.6f);
		ring(x, y, 22, 0.3f).tint(Palette.WHITE, HEAL);
	}

	void bossDeath(float x, float y) {
		pulse(PixelParticles.HOT, x, y, 40, 0.3f, 0.8f);
		Element[] elements = Element.values();
		for (int i = 0; i < 7; i++) {
			Element e = elements[i % elements.length];
			float bx = x + jitter(24), by = y + jitter(16), power = 0.6f + i * 0.08f;
			after(i * 0.13f, () -> blast(e, bx, by, power));
		}
		after(0.95f, () -> explosion(x, y, 1.4f));
	}

	private void blast(Element e, float x, float y, float power) {
		debris(e, x, y, (int) (16 * power), 40 * power, 140 * power);
		for (int i = 0; i < 6; i++) {
			float a = angle(), speed = range(120, 220);
			sparks.streak(sparks.at(x, y, cos(a) * speed, sin(a) * speed, range(0.2f, 0.3f)), e).glowing(6);
		}
		for (int i = 0; i < 4; i++) {
			fire.soot(fire.at(x + jitter(4), y + jitter(4), jitter(15), -range(5, 20), range(0.8f, 1.2f)), 0.45f);
		}
		shockwave(e, x, y, 24 * power);
		pulse(PixelParticles.HOT, x, y, 22 * power, 0.15f, 0.8f);
		hitStop(0.03f);
	}

	private void explosion(float x, float y, float scale) {
		pulse(PixelParticles.HOT, x, y, 90 * scale, 0.5f, 1f);
		Element[] elements = Element.values();
		for (int k = 0; k < elements.length; k++) {
			Element e = elements[k];
			ring(x, y, (70 + 25 * k) * scale, 0.5f).tint(e.accent, e.color).delayed(k * 0.07f);
			pulse(e.color, x, y, (40 + 15 * k) * scale, 0.4f, 0.5f);
			debris(e, x, y, (int) (34 * scale), 60 * scale, 220 * scale);
		}
		for (int i = 0; i < (int) (24 * scale); i++) {
			float a = angle(), speed = range(20, 60);
			Bit b = fire.at(x + jitter(8), y + jitter(8), cos(a) * speed, sin(a) * speed - 10, range(1.2f, 1.8f));
			fire.soot(b, 0.5f).sized(1.5f, 2.2f);
		}
		for (int i = 0; i < (int) (20 * scale); i++) {
			float a = angle(), speed = range(200, 340);
			fire.cinder(fire.at(x, y, cos(a) * speed, sin(a) * speed, range(0.3f, 0.5f)));
		}
		for (int i = 0; i < (int) (18 * scale); i++) {
			Element e = elements[i % elements.length];
			float sx = x + jitter(40 * scale), sy = y + jitter(30 * scale);
			Bit b = sparks.at(sx, sy, jitter(10), -range(10, 30), range(0.6f, 1.1f));
			sparks.star(b, e.accent, e.color);
		}
		scorch(x, y, 36 * scale, Element.FIRE);
	}

	private void debris(Element e, float x, float y, int count, float minSpeed, float maxSpeed) {
		ElementalParticles system = of(e);
		for (int i = 0; i < count; i++) system.debris(x, y, angle(), range(minSpeed, maxSpeed));
	}

	void scorch(float x, float y, float size, Element e) {
		Decal d = decals[decalCursor];
		decalCursor = (decalCursor + 1) % decals.length;
		d.x = x;
		d.y = y;
		d.size = size;
		d.rotation = random.nextInt(4) * 90f;
		d.age = 0;
		d.hot = e == Element.FIRE;
		d.active = true;
		copy(SCORCH_TINT.get(e), d.tint);
	}

	// ---- drawing ----

	private void drawDecal(Decal d) {
		float fade = Math.min(1, (DECAL_LIFE - d.age) / DECAL_FADE) * Math.min(1, d.age / DECAL_APPEAR);
		copy(d.tint, scratch);
		scratch.a = d.tint.a * fade;
		scorchMark.drawSized(layers.ground, 0, d.x, d.y, d.size, d.size, d.rotation, scratch);
		if (!d.hot || d.age >= DECAL_HEAT) return;
		copy(Element.FIRE.color, scratch);
		scratch.a = 0.5f * (1 - d.age / DECAL_HEAT);
		glowM.drawSized(layers.glow, 0, d.x, d.y, d.size * 1.1f, d.size * 1.1f, 0, scratch);
	}

	private void drawWave(Wave w) {
		float t = w.age / w.duration;
		float eased = 1 - (1 - t) * (1 - t) * (1 - t);
		float diameter = 2 * Palette.lerp(w.from, w.to, eased);
		float fade = (1 - t) * (1 - t) * w.alpha;
		scratch.r = Palette.lerp(w.start.r, w.end.r, t);
		scratch.g = Palette.lerp(w.start.g, w.end.g, t);
		scratch.b = Palette.lerp(w.start.b, w.end.b, t);
		scratch.a = fade;
		if (w.solid) {
			w.sprite.drawSized(layers.particles, 0, w.x, w.y, diameter, diameter, 0, scratch);
			scratch.a = fade * RING_GLOW;
			diameter += 2;
		}
		w.sprite.drawSized(layers.glow, 0, w.x, w.y, diameter, diameter, 0, scratch);
	}

	private Wave wave(Atlas.Sprite sprite, float x, float y, float from, float to, float duration) {
		Wave w = waves[waveCursor];
		waveCursor = (waveCursor + 1) % waves.length;
		w.sprite = sprite;
		w.x = x;
		w.y = y;
		w.from = from;
		w.to = to;
		w.duration = duration;
		w.age = 0;
		w.alpha = 1;
		w.solid = false;
		w.active = true;
		return w.tint(Palette.WHITE, Palette.WHITE);
	}

	private Wave ring(float x, float y, float radius, float duration) {
		Wave w = wave(radius > SMALL_RING ? ringThin : ring, x, y, radius * 0.1f, radius, duration);
		w.solid = true;
		return w;
	}

	private Wave pulse(E2Color color, float x, float y, float radius, float duration, float alpha) {
		return wave(glowL, x, y, radius * 0.7f, radius, duration).tint(color, color).opacity(alpha);
	}

	private void after(float seconds, Runnable action) {
		scheduled.add(new Scheduled(seconds, action));
	}

	// ---- helpers ----

	private int count(float rate, float dt) {
		float expected = rate * dt;
		int whole = (int) expected;
		return whole + (random.nextFloat() < expected - whole ? 1 : 0);
	}

	private float range(float min, float max) {
		return min + random.nextFloat() * (max - min);
	}

	private float jitter(float amount) {
		return (random.nextFloat() * 2 - 1) * amount;
	}

	private float angle() {
		return random.nextFloat() * PixelParticles.TAU;
	}

	private static float cos(float radians) {
		return (float) Math.cos(radians);
	}

	private static float sin(float radians) {
		return (float) Math.sin(radians);
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static void copy(E2Color from, E2Color to) {
		to.r = from.r;
		to.g = from.g;
		to.b = from.b;
		to.a = from.a;
	}
}
