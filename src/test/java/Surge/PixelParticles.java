package Surge;

import java.util.Random;

import org.joml.Vector3f;

import nl.klimdanick.E2.Core.Rendering.Renderer;
import nl.klimdanick.E2.Core.Rendering.SpriteBatch;
import nl.klimdanick.E2.Particles.Particle;
import nl.klimdanick.E2.Particles.ParticleSystem;
import nl.klimdanick.E2.Utils.E2Color;

// Sprite particles for a top-down floor. position.z is a fake height above the floor: the engine integrates it
// from velocity.z like the other axes, and sprites are drawn lifted by it so debris can arc, fall and bounce.
// Everything is drawn as atlas sprites into the shared layers; the system's own ShapeBatch stays empty, so the
// begin/end that renderAll wraps around it costs nothing.
abstract class PixelParticles extends ParticleSystem {
	static final float TAU = (float) (Math.PI * 2);
	static final E2Color HOT = new E2Color(1.00f, 0.97f, 0.86f, 1f);

	private static final float FADE_OUT = 3f;
	private static final float FADE_IN = 8f;
	private static final float TAIL_AT = 0.35f;
	private static final float HALO_ALPHA = 0.32f;
	private static final float SMALL_HALO = 10f;
	private static final float SHADOW_ALPHA = 0.45f;
	private static final float FLICKER_RATE = 31f;

	enum Anim {
		FIXED, LIFE, LOOP
	}

	static final class Bit extends Particle {
		Atlas.Sprite sprite;
		// Drawn instead of sprite near the end of life, so a spark shrinks to a single pixel.
		Atlas.Sprite tail;
		Anim anim = Anim.FIXED;
		int frame;
		float fps;
		E2Color from, mid, to;
		float alpha, endSize;
		float drag, lift, wobble, curl, seed;
		float anchorX, anchorY, pull;
		float gravity;
		int bounces;
		boolean additive, orient, snap, shadow, fadeIn, flicker;
		float glow;

		Bit() {
			super(1);
		}

		Bit tint(E2Color from, E2Color mid, E2Color to) {
			this.from = from;
			this.mid = mid;
			this.to = to;
			return this;
		}

		Bit sized(float start, float end) {
			size = start;
			endSize = end;
			return this;
		}

		Bit lofted(float z, float vz, float gravity) {
			position.z = z;
			velocity.z = vz;
			this.gravity = gravity;
			return this;
		}

		Bit glowing(float diameter) {
			glow = diameter;
			return this;
		}

		Bit drifting(float drag, float lift) {
			this.drag = drag;
			this.lift = lift;
			return this;
		}

		Bit curling(float curl) {
			this.curl = curl;
			return this;
		}

		Bit pulledTo(float x, float y, float strength) {
			anchorX = x;
			anchorY = y;
			pull = strength;
			return this;
		}

		Bit opacity(float alpha) {
			this.alpha = alpha;
			return this;
		}

		Bit startingAt(int frame) {
			this.frame = frame;
			return this;
		}
	}

	private final Random random = new Random();
	private final E2Color scratch = new E2Color(1f, 1f, 1f, 1f);
	private final E2Color shade = new E2Color(0f, 0f, 0f, 1f);
	private final SpriteBatch normal, additive;
	private final Atlas.Sprite glowS, glowM;
	protected final Atlas.Sprite px, dot, spark, ember, drop, pebble, shard, swirl, smoke, streak, star;

	private float time;
	private int live, bright, haloStride = 1, haloCount;

	PixelParticles(int capacity, Renderer renderer, Atlas atlas, Layers layers) {
		super(capacity, renderer);
		for (int i = 0; i < particles.length; i++) particles[i] = new Bit();
		normal = layers.particles;
		additive = layers.glow;
		glowS = atlas.get("glow_s");
		glowM = atlas.get("glow_m");
		px = atlas.get("px");
		dot = atlas.get("dot");
		spark = atlas.get("spark");
		ember = atlas.get("ember");
		drop = atlas.get("drop");
		pebble = atlas.get("pebble");
		shard = atlas.get("shard");
		swirl = atlas.get("swirl");
		smoke = atlas.get("smoke");
		streak = atlas.get("streak");
		star = atlas.get("star");
	}

	int live() {
		return live;
	}

	int bright() {
		return bright;
	}

	void clear() {
		for (Particle p : particles) p.active = false;
		live = 0;
		bright = 0;
	}

	// renderParticle gets no frame time from the engine, so it is handed over here before renderAll.
	void beginDraw(float time, int haloStride) {
		this.time = time;
		this.haloStride = Math.max(1, haloStride);
		haloCount = 0;
	}

	// ---- randomness ----

	float unit() {
		return random.nextFloat();
	}

	float range(float min, float max) {
		return min + random.nextFloat() * (max - min);
	}

	float jitter(float amount) {
		return (random.nextFloat() * 2 - 1) * amount;
	}

	boolean chance(float probability) {
		return random.nextFloat() < probability;
	}

	float angle() {
		return random.nextFloat() * TAU;
	}

	int pick(int count) {
		return random.nextInt(count);
	}

	float vary() {
		return 0.7f + random.nextFloat() * 0.6f;
	}

	float quarterTurn() {
		return random.nextInt(4) * 90f;
	}

	// ---- spawning and shared looks ----

	Bit prepare(Particle particle, float vx, float vy, float life) {
		Bit b = (Bit) particle;
		b.sprite = px;
		b.tail = null;
		b.anim = Anim.FIXED;
		b.frame = 0;
		b.fps = 0;
		b.from = b.mid = b.to = Palette.WHITE;
		b.alpha = 1;
		b.size = b.endSize = 1;
		b.drag = b.lift = b.wobble = b.curl = b.pull = b.gravity = b.glow = 0;
		b.seed = random.nextFloat() * TAU;
		b.bounces = 0;
		b.additive = b.orient = b.snap = b.shadow = b.fadeIn = b.flicker = false;
		b.forcedActive = false;
		b.rotation = b.angularVelocity = 0;
		b.position.z = 0;
		b.velocity.set(vx, vy, 0);
		b.life = b.maxLife = life;
		return b;
	}

	Bit at(float x, float y, float vx, float vy, float life) {
		return prepare(spawn(x, y), vx, vy, life);
	}

	protected Bit puff(Bit b, E2Color light, E2Color dark, float alpha) {
		b.sprite = smoke;
		b.anim = Anim.LIFE;
		b.fadeIn = true;
		b.snap = true;
		b.rotation = quarterTurn();
		return b.tint(light, dark, dark).drifting(1.8f, -16).sized(1f, 1.5f).opacity(alpha);
	}

	protected Bit glint(Bit b, E2Color from, E2Color mid, E2Color to) {
		b.sprite = spark;
		b.tail = px;
		b.additive = true;
		return b.tint(from, mid, to).drifting(3f, 0).glowing(7);
	}

	protected Bit dash(Bit b, E2Color from, E2Color mid, E2Color to) {
		b.sprite = streak;
		b.orient = true;
		b.additive = true;
		return b.tint(from, mid, to).drifting(2.5f, 0).sized(1f, 0.4f);
	}

	protected Bit fleck(Bit b, E2Color from, E2Color mid, E2Color to) {
		b.sprite = dot;
		b.tail = px;
		b.additive = true;
		return b.tint(from, mid, to).drifting(2f, 0);
	}

	protected Bit twinkle(Bit b, E2Color from, E2Color to) {
		b.sprite = star;
		b.anim = Anim.LOOP;
		b.fps = 8;
		b.frame = random.nextInt(2);
		b.additive = true;
		return b.tint(HOT, from, to).drifting(2f, 0).glowing(8);
	}

	protected Bit eddy(Bit b, E2Color from, E2Color mid, E2Color to, float curl) {
		b.sprite = swirl;
		b.anim = Anim.LOOP;
		b.fps = 14;
		b.frame = random.nextInt(4);
		b.additive = true;
		return b.tint(from, mid, to).drifting(1.2f, 0).curling(curl).opacity(0.9f);
	}

	protected static float airTime(float z, float vz, float gravity) {
		return (vz + (float) Math.sqrt(vz * vz + 2 * gravity * z)) / gravity;
	}

	// ---- simulation ----

	@Override
	public void updateSystem(float dt) {
		int liveNow = 0, brightNow = 0;
		for (Particle particle : particles) {
			if (!particle.active) continue;
			Bit b = (Bit) particle;
			liveNow++;
			if (b.glow > 0) brightNow++;
			step(b, dt);
		}
		live = liveNow;
		bright = brightNow;
	}

	private void step(Bit b, float dt) {
		Vector3f v = b.velocity;
		if (b.drag > 0) {
			float keep = Math.max(0, 1 - b.drag * dt);
			v.x *= keep;
			v.y *= keep;
		}
		v.y += b.lift * dt;
		if (b.curl != 0) turn(v, b.curl * dt);
		if (b.pull != 0) pull(b, dt);
		steer(b, dt);
		b.rotation += b.angularVelocity * dt;
		if (b.gravity > 0) {
			v.z -= b.gravity * dt;
			if (b.position.z <= 0 && v.z < 0) {
				b.position.z = 0;
				land(b);
			}
		}
	}

	// The per-system part of the motion, applied every step after the shared forces.
	protected void steer(Bit b, float dt) {}

	// Called when a lofted particle reaches the floor.
	protected void land(Bit b) {
		settle(b);
	}

	protected static void settle(Bit b) {
		b.velocity.set(0, 0, 0);
		b.gravity = b.angularVelocity = b.drag = b.lift = b.wobble = b.curl = b.pull = 0;
	}

	protected static void turn(Vector3f v, float radians) {
		float c = cos(radians), s = sin(radians);
		v.set(v.x * c - v.y * s, v.x * s + v.y * c, v.z);
	}

	private static void pull(Bit b, float dt) {
		float dx = b.anchorX - b.position.x, dy = b.anchorY - b.position.y;
		float distance = (float) Math.sqrt(dx * dx + dy * dy);
		if (distance < 1) return;
		float k = b.pull * dt / distance;
		b.velocity.x += dx * k;
		b.velocity.y += dy * k;
	}

	// ---- rendering ----

	@Override
	public void renderParticle(Particle particle, float t) {
		Bit b = (Bit) particle;
		t = Math.max(0, Math.min(1, t));
		float age = 1 - t;
		float a = b.alpha * Math.min(1, t * FADE_OUT);
		if (b.fadeIn) a *= Math.min(1, age * FADE_IN);
		if (b.flicker) a *= 0.75f + 0.25f * sin(time * FLICKER_RATE + b.seed * 5);
		if (a <= 0.01f) return;
		float x = b.position.x, y = b.position.y - b.position.z;
		if (b.shadow && b.position.z > 0.5f) shadow(b, a);
		blend(b, age, a);
		Atlas.Sprite sprite = b.tail != null && t < TAIL_AT ? b.tail : b.sprite;
		float scale = Palette.lerp(b.endSize, b.size, t);
		float w = sprite.width * scale, h = sprite.height * scale;
		sprite.drawSized(b.additive ? additive : normal, frameOf(b, sprite, age), x, y, w, h, degrees(b), scratch);
		if (b.glow > 0 && haloCount++ % haloStride == 0) halo(b.glow * scale, x, y, a);
	}

	private void blend(Bit b, float age, float alpha) {
		if (age < 0.5f) mix(b.from, b.mid, age * 2);
		else mix(b.mid, b.to, age * 2 - 1);
		scratch.a = alpha;
	}

	private void mix(E2Color p, E2Color q, float k) {
		scratch.r = Palette.lerp(p.r, q.r, k);
		scratch.g = Palette.lerp(p.g, q.g, k);
		scratch.b = Palette.lerp(p.b, q.b, k);
	}

	private int frameOf(Bit b, Atlas.Sprite sprite, float age) {
		return switch (b.anim) {
			case FIXED -> b.frame;
			case LOOP -> b.frame + (int) (time * b.fps + b.seed);
			case LIFE -> {
				int count = sprite.frameCount();
				int frame = b.frame + (int) (age * (count - b.frame));
				if (b.flicker && sin(time * 23 + b.seed * 3) > 0.6f) frame++;
				yield Math.min(count - 1, frame);
			}
		};
	}

	private static float degrees(Bit b) {
		Vector3f v = b.velocity;
		if (b.orient && v.x * v.x + v.y * v.y > 1) b.rotation = (float) Math.toDegrees(Math.atan2(v.y, v.x));
		return b.snap ? Math.round(b.rotation / 90) * 90f : b.rotation;
	}

	private void shadow(Bit b, float alpha) {
		shade.a = SHADOW_ALPHA * alpha / (1 + b.position.z * 0.05f);
		dot.draw(normal, 0, b.position.x, b.position.y + 1, shade);
	}

	private void halo(float diameter, float x, float y, float alpha) {
		scratch.a = alpha * HALO_ALPHA;
		Atlas.Sprite sprite = diameter > SMALL_HALO ? glowM : glowS;
		sprite.drawSized(additive, 0, x, y, diameter, diameter, 0, scratch);
	}

	protected static float cos(float radians) {
		return (float) Math.cos(radians);
	}

	protected static float sin(float radians) {
		return (float) Math.sin(radians);
	}
}
