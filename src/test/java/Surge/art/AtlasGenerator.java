package Surge.art;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.imageio.ImageIO;

/**
 * Procedurally paints every Elemental Surge sprite into one atlas image plus its manifest.
 * Run from the repository root: {@code java -Djava.awt.headless=true -cp <classes> Surge.art.AtlasGenerator}.
 */
public final class AtlasGenerator {
	private static final Path IMAGE = Path.of("src/test/resources/surge/atlas.png");
	private static final Path MANIFEST = Path.of("src/test/resources/surge/atlas.txt");
	private static final int PADDING = 1;
	private static final int[][] ATLAS_SIZES = {{256, 256}, {512, 256}, {512, 512}, {1024, 1024}};

	private static final int OUTLINE = rgb(11, 10, 20);
	private static final int WHITE = rgb(255, 255, 255);
	private static final int[] FIRE = {rgb(74, 16, 24), rgb(150, 34, 24), rgb(220, 66, 20), rgb(255, 107, 26),
		rgb(255, 165, 48), rgb(255, 219, 82), rgb(255, 248, 214)};
	private static final int[] WATER = {rgb(14, 26, 74), rgb(24, 62, 160), rgb(46, 133, 255), rgb(92, 178, 255),
		rgb(158, 224, 255), rgb(232, 250, 255)};
	private static final int[] ROCK = {rgb(44, 28, 24), rgb(86, 56, 36), rgb(136, 96, 52), rgb(184, 133, 66),
		rgb(222, 180, 112)};
	private static final int[] MOSS = {rgb(30, 70, 40), rgb(64, 130, 52), rgb(133, 209, 77), rgb(206, 247, 150)};
	private static final int[] AIR = {rgb(58, 76, 112), rgb(104, 132, 170), rgb(156, 186, 214), rgb(204, 230, 245),
		rgb(246, 252, 255)};
	private static final int[] TEAL = {rgb(34, 120, 120), rgb(70, 196, 170), rgb(140, 255, 217), rgb(220, 255, 245)};
	private static final int[] STORM = {rgb(34, 38, 60), rgb(54, 62, 92), rgb(82, 94, 130), rgb(122, 138, 176),
		rgb(170, 186, 216)};
	private static final int[] BASALT = {rgb(30, 22, 30), rgb(54, 36, 42), rgb(84, 54, 52), rgb(118, 76, 62)};
	private static final int[] STONE = {rgb(26, 26, 42), rgb(38, 38, 58), rgb(52, 52, 76), rgb(68, 68, 96),
		rgb(90, 90, 122), rgb(128, 130, 166)};
	private static final int[] GREY = {grey(70), grey(110), grey(150), grey(190), grey(225), grey(255)};
	private static final int[] RED = {rgb(110, 20, 42), rgb(170, 34, 54), rgb(242, 64, 77), rgb(255, 128, 132),
		rgb(255, 214, 214)};
	private static final int[] BOB = {0, -1, -1, 0};
	private static final double TAU = Math.PI * 2;

	private enum El {
		FIRE, WATER, EARTH, AIR;

		String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	private interface Painter {
		void paint(Img img, int frame);
	}

	private record Sprite(String name, int w, int h, int frames, Painter painter) {
		int width() {
			return w * frames;
		}
	}

	private record Placed(Sprite sprite, int x, int y) {}

	private final List<Sprite> sprites = new ArrayList<>();

	public static void main(String[] args) throws IOException {
		AtlasGenerator generator = new AtlasGenerator();
		generator.defineSprites();
		generator.write();
	}

	private void add(String name, int w, int h, int frames, Painter painter) {
		sprites.add(new Sprite(name, w, h, frames, painter));
	}

	private void defineSprites() {
		for (El e : El.values()) {
			add("player_" + e.id(), 16, 16, 4, (g, f) -> player(g, e, f));
			add("wisp_" + e.id(), 12, 12, 4, (g, f) -> wisp(g, e, f));
			add("caster_" + e.id(), 14, 14, 4, (g, f) -> caster(g, e, f));
			add("brute_" + e.id(), 22, 22, 4, (g, f) -> brute(g, e, f));
			add("charger_" + e.id(), 14, 14, 4, (g, f) -> charger(g, e, f));
			add("bolt_" + e.id(), 8, 8, 4, (g, f) -> bolt(g, e, f));
		}
		add("shifter", 14, 14, 4, AtlasGenerator::shifter);
		add("boss", 40, 40, 4, AtlasGenerator::boss);
		add("shadow", 16, 6, 1, (g, f) -> shadow(g));
		add("essence", 7, 7, 4, AtlasGenerator::essence);
		add("heart", 9, 9, 2, AtlasGenerator::heartPickup);
		add("telegraph", 24, 24, 4, AtlasGenerator::telegraph);
		add("dot", 2, 2, 1, (g, f) -> g.fill(rect(0, 0, 2, 2), WHITE));

		add("floor", 16, 16, 4, AtlasGenerator::floor);
		add("floor_detail", 16, 16, 6, AtlasGenerator::floorDetail);
		add("wall", 16, 16, 3, AtlasGenerator::wall);
		add("pillar", 16, 24, 1, (g, f) -> pillar(g));
		for (El e : El.values()) add("hazard_" + e.id(), 32, 32, 4, (g, f) -> hazard(g, e, f));
		add("scorch", 16, 16, 1, (g, f) -> scorch(g));

		add("px", 1, 1, 1, (g, f) -> g.set(0, 0, WHITE));
		add("spark", 3, 3, 1, (g, f) -> spark(g));
		add("ember", 5, 5, 4, AtlasGenerator::ember);
		add("drop", 3, 4, 1, (g, f) -> drop(g));
		add("pebble", 3, 3, 3, AtlasGenerator::pebble);
		add("swirl", 7, 7, 4, AtlasGenerator::swirl);
		add("smoke", 8, 8, 4, AtlasGenerator::smoke);
		add("streak", 8, 2, 1, (g, f) -> streak(g));
		add("star", 5, 5, 2, AtlasGenerator::star);
		add("shard", 4, 4, 2, AtlasGenerator::shardParticle);
		add("glow_s", 8, 8, 1, (g, f) -> glow(g));
		add("glow_m", 16, 16, 1, (g, f) -> glow(g));
		add("glow_l", 32, 32, 1, (g, f) -> glow(g));
		add("ring", 32, 32, 1, (g, f) -> ring(g));
		add("ring_thin", 64, 64, 1, (g, f) -> thinRing(g, 31.5, WHITE));

		for (El e : El.values()) {
			add("icon_" + e.id(), 9, 9, 1, (g, f) -> icon(g, e));
			add("ability_" + e.id(), 12, 12, 1, (g, f) -> ability(g, e));
		}
		add("heart_full", 9, 8, 1, (g, f) -> heartIcon(g, true));
		add("heart_empty", 9, 8, 1, (g, f) -> heartIcon(g, false));
	}


	private void write() throws IOException {
		List<Placed> placed = null;
		int[] size = null;
		for (int[] candidate : ATLAS_SIZES) {
			placed = pack(candidate[0], candidate[1]);
			if (placed != null) {
				size = candidate;
				break;
			}
		}
		if (placed == null) throw new IllegalStateException("Sprites do not fit in the largest atlas size");
		verify(placed, size[0], size[1]);

		BufferedImage atlas = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB);
		StringBuilder manifest = new StringBuilder();
		manifest.append("# Generated by Surge.art.AtlasGenerator; edit the generator, not this file.\n");
		manifest.append("# name x y frameWidth frameHeight frameCount\n");
		manifest.append("size ").append(size[0]).append(' ').append(size[1]).append('\n');
		for (Sprite sprite : sprites) {
			Placed p = placed.stream().filter(q -> q.sprite == sprite).findFirst().orElseThrow();
			for (int f = 0; f < sprite.frames; f++) {
				Img frame = new Img(sprite.w, sprite.h);
				sprite.painter.paint(frame, f);
				atlas.setRGB(p.x + f * sprite.w, p.y, sprite.w, sprite.h, frame.px, 0, sprite.w);
			}
			manifest.append(String.format(Locale.ROOT, "%s %d %d %d %d %d%n",
				sprite.name, p.x, p.y, sprite.w, sprite.h, sprite.frames));
		}
		Files.createDirectories(IMAGE.getParent());
		ImageIO.write(atlas, "png", IMAGE.toFile());
		Files.writeString(MANIFEST, manifest.toString());
		System.out.println("Wrote " + sprites.size() + " sprites to " + IMAGE + " (" + size[0] + "x" + size[1] + ")");
	}

	/** Shelf packing, tallest sprites first; returns null when the sprites do not fit. */
	private List<Placed> pack(int atlasW, int atlasH) {
		List<Sprite> order = new ArrayList<>(sprites);
		order.sort(Comparator.comparingInt((Sprite s) -> s.h).thenComparingInt(Sprite::width).reversed());
		List<Placed> placed = new ArrayList<>();
		int x = 0, y = 0, shelf = 0;
		for (Sprite s : order) {
			if (s.width() > atlasW) return null;
			if (x + s.width() > atlasW) {
				x = 0;
				y += shelf + PADDING;
				shelf = 0;
			}
			if (y + s.h > atlasH) return null;
			placed.add(new Placed(s, x, y));
			x += s.width() + PADDING;
			shelf = Math.max(shelf, s.h);
		}
		return placed;
	}

	private static void verify(List<Placed> placed, int atlasW, int atlasH) {
		Set<String> names = new HashSet<>();
		for (Placed a : placed) {
			if (!names.add(a.sprite.name)) throw new IllegalStateException("Duplicate sprite " + a.sprite.name);
			if (a.x < 0 || a.y < 0 || a.x + a.sprite.width() > atlasW || a.y + a.sprite.h > atlasH) {
				throw new IllegalStateException(a.sprite.name + " lies outside the atlas");
			}
			for (Placed b : placed) {
				if (a == b) continue;
				boolean apart = a.x + a.sprite.width() + PADDING <= b.x || b.x + b.sprite.width() + PADDING <= a.x
					|| a.y + a.sprite.h + PADDING <= b.y || b.y + b.sprite.h + PADDING <= a.y;
				if (!apart) throw new IllegalStateException(a.sprite.name + " overlaps " + b.sprite.name);
			}
		}
	}


	private static void player(Img g, El e, int f) {
		double cy = 10 + BOB[f];
		switch (e) {
			case FIRE -> heroFire(g, f, cy);
			case WATER -> heroWater(g, f, cy);
			case EARTH -> heroEarth(g, f, cy);
			case AIR -> heroAir(g, f, cy);
		}
	}

	private static void heroEyes(Img g, double cy) {
		int y = (int) Math.floor(cy) - 1;
		for (int x : new int[] {6, 9}) {
			g.set(x, y, OUTLINE);
			g.set(x, y + 1, OUTLINE);
		}
		g.set(5, y, OUTLINE);
		g.set(10, y, OUTLINE);
	}

	private static void heroFire(Img g, int f, double cy) {
		double[] sway = {0, 0.7, 0, -0.7};
		double[] lick = {0, 0.9, 0.4, -0.3};
		double top = BOB[f];
		Shape body = disc(8, cy + 0.4, 4.6)
			.or(tongue(8, cy - 1, 3.8, 8 + sway[f], 2.4 + top - lick[f]))
			.or(tongue(5, cy, 2.0, 3.6 - sway[(f + 1) % 4] * 0.6, 4.6 + top - lick[(f + 2) % 4]))
			.or(tongue(11, cy, 2.0, 12.4 + sway[(f + 3) % 4] * 0.6, 4.8 + top - lick[(f + 1) % 4]));
		fillByDepth(g, body, FIRE[2], FIRE[3], FIRE[4], FIRE[5]);
		g.fill(disc(8, cy + 0.6, 2.6), FIRE[6]);
		heroEyes(g, cy + 0.5);
		g.outline(OUTLINE);
	}

	private static void heroWater(Img g, int f, double cy) {
		Img ripple = new Img(g.w, g.h);
		double rx = 4.4 + f * 0.95, ry = 1.3 + f * 0.3;
		ripple.fill(ellipse(8, 13.8, rx, ry).minus(ellipse(8, 13.8, rx - 1.1, ry - 0.9)), withAlpha(WATER[4], 235 - f * 55));
		Shape drop = disc(8, cy + 0.5, 4.4).or(tongue(8, cy - 1, 3.4, 8, 2.2 + BOB[f]));
		shade(g, drop, new int[] {WATER[1], WATER[2], WATER[3], WATER[4]}, 8, cy, 5.5, 0.7);
		g.fill(disc(8, cy + 1.0, 2.3), WATER[5]);
		g.fill(disc(8, cy + 1.0, 1.2), WHITE);
		int hy = (int) Math.floor(cy) - 2;
		g.set(5, hy, WATER[5]);
		g.set(5, hy + 1, WATER[4]);
		g.set(6, hy - 1, WATER[4]);
		heroEyes(g, cy + 1);
		g.outline(OUTLINE);
		g.under(ripple);
	}

	private static void heroEarth(Img g, int f, double cy) {
		Shape shell = poly(8, cy - 4.4, 11.8, cy - 3.2, 13.4, cy + 0.8, 12.2, cy + 4.6, 8.2, cy + 5.6,
			3.8, cy + 4.6, 2.6, cy + 0.8, 4.0, cy - 3.2);
		facets(g, shell, 8, cy + 0.6, 7, 0.3, new int[] {ROCK[1], ROCK[2], ROCK[3], ROCK[4]});
		g.fill(ellipse(8, cy + 0.2, 3.0, 2.2), ROCK[3]);
		g.fill(ellipse(8, cy + 1.4, 4.3, 2.4), ROCK[0]);
		g.fill(ellipse(8, cy + 1.4, 3.4, 1.6), mix(WHITE, MOSS[3], 0.35));
		heroEyes(g, cy + 1.4);
		int y0 = (int) Math.floor(cy);
		g.set(3, y0 + 1, MOSS[2]);
		g.set(3, y0 + 2, MOSS[1]);
		g.set(12, y0 + 3, ROCK[1]);
		g.set(11, y0 + 4, ROCK[1]);
		g.outline(OUTLINE);
		Img gems = new Img(g.w, g.h);
		crystal(gems, 8, cy - 2.6, 2.6, 6.4, 0.12, f == 1 || f == 2);
		gems.outline(OUTLINE);
		g.draw(gems);
	}

	private static void crystal(Img g, double cx, double baseY, double halfWidth, double height, double tilt,
		boolean sparkle) {
		double cos = Math.cos(tilt), sin = Math.sin(tilt);
		double shoulder = height * 0.5;
		Shape upright = poly(cx, baseY - height, cx + halfWidth, baseY - shoulder, cx + halfWidth, baseY,
			cx - halfWidth, baseY, cx - halfWidth, baseY - shoulder);
		g.fill(rotate(upright, cx, baseY, tilt), (x, y) -> {
			double dx = x + 0.5 - cx, dy = y + 0.5 - baseY;
			double lx = cx + dx * cos + dy * sin, ly = baseY - dx * sin + dy * cos;
			double rel = (lx - cx) / halfWidth;
			if (ly < baseY - shoulder) return rel < 0 ? mix(MOSS[3], WHITE, 0.4) : MOSS[2];
			return rel < -0.3 ? MOSS[3] : rel < 0.35 ? MOSS[2] : MOSS[1];
		});
		if (sparkle) {
			double tx = cx + Math.sin(tilt) * height * 0.8, ty = baseY - Math.cos(tilt) * height * 0.8;
			g.set((int) Math.floor(tx), (int) Math.floor(ty), WHITE);
		}
	}

	private static void heroAir(Img g, int f, double cy) {
		double boil = 0.35 * Math.sin(f * TAU / 4);
		Shape cloud = disc(8, cy + 1.0, 4.0)
			.or(disc(4.6 - boil, cy + 1.6, 2.6))
			.or(disc(11.4 + boil, cy + 1.6, 2.6))
			.or(disc(6.4, cy - 1.8 + boil, 2.8))
			.or(disc(9.8, cy - 1.4 - boil, 2.6));
		shade(g, cloud, new int[] {AIR[1], AIR[2], AIR[3], AIR[4]}, 8, cy, 6.5, 0.7);
		g.fill(disc(8, cy + 1.1, 2.3), WHITE);
		heroEyes(g, cy + 1);
		g.outline(OUTLINE);
		for (int k = 0; k < 2; k++) {
			double a = f * TAU / 8 + k * Math.PI - 0.4;
			windCurl(g, 8, cy + 0.5, 6.9, a, 0.8, TEAL[2], TEAL[1]);
		}
	}

	private static void windCurl(Img g, double cx, double cy, double radius, double angle, double sweep, int head,
		int tail) {
		Set<Long> seen = new HashSet<>();
		for (int i = 0; i <= 20; i++) {
			double t = i / 20.0;
			double a = angle + t * sweep;
			double r = radius - Math.max(0, t - 0.75) * 8;
			int x = (int) Math.floor(cx + Math.cos(a) * r), y = (int) Math.floor(cy + Math.sin(a) * r);
			if (seen.add(((long) x << 32) | (y & 0xFFFFFFFFL))) g.set(x, y, t > 0.45 ? head : tail);
		}
	}


	private static void wisp(Img g, El e, int f) {
		double cy = 7.2 + BOB[f];
		double[] sway = {0, 0.8, 0, -0.8};
		switch (e) {
			case FIRE -> {
				Shape s = disc(6, cy, 3.3).or(tongue(6, cy - 1, 2.8, 6 + sway[f], 1.4 + BOB[f] + (f % 2) * 0.6));
				fillByDepth(g, s, FIRE[2], FIRE[3], FIRE[4], FIRE[5]);
			}
			case WATER -> {
				Shape s = disc(6, cy, 3.3).or(tongue(6, cy - 1, 2.6, 6 - sway[f] * 0.6, 1.6 + BOB[f]));
				shade(g, s, new int[] {WATER[1], WATER[2], WATER[3], WATER[4]}, 6, cy - 0.5, 4.2, 0.3);
				g.set(4, (int) Math.floor(cy) - 2, WATER[4]);
			}
			case EARTH -> {
				Shape s = poly(6, cy - 3.4, 8.8, cy - 2.4, 9.6, cy + 0.6, 8.6, cy + 3.0, 5.6, cy + 3.6, 3.0, cy + 2.6,
					2.4, cy - 0.4, 3.4, cy - 2.6);
				shade(g, s, new int[] {ROCK[1], ROCK[2], ROCK[3], ROCK[4]}, 6, cy, 4.2, 0.3);
				int top = (int) Math.floor(cy - 3.4);
				int lean = f == 1 ? 1 : f == 3 ? -1 : 0;
				g.set(6, top, MOSS[1]);
				g.set(6 + lean, top - 1, MOSS[2]);
				g.set(5 + lean, top - 2, MOSS[2]);
				g.set(7 + lean, top - 2, MOSS[3]);
			}
			case AIR -> {
				double boil = 0.3 * Math.sin(f * TAU / 4);
				Shape s = disc(6, cy + 0.5, 2.9).or(disc(4 - boil, cy - 0.6, 2.0)).or(disc(8 + boil, cy - 0.4, 2.0));
				shade(g, s, new int[] {AIR[1], AIR[2], AIR[3], AIR[4]}, 6, cy - 0.5, 4.5, 0.3);
			}
		}
		int ey = (int) Math.floor(cy) - 1;
		g.set(4, ey, OUTLINE);
		g.set(4, ey + 1, OUTLINE);
		g.set(7, ey, OUTLINE);
		g.set(7, ey + 1, OUTLINE);
		g.set(5, ey + 3, OUTLINE);
		g.set(6, ey + 3, OUTLINE);
		g.outline(OUTLINE);
		if (e == El.AIR) windCurl(g, 6, cy, 5.0, f * TAU / 4 + 2.0, 0.7, TEAL[2], TEAL[1]);
	}

	private static void caster(Img g, El e, int f) {
		double cy = 7 + BOB[f];
		boolean charging = f == 3;
		int[] frame = switch (e) {
			case FIRE -> new int[] {BASALT[1], BASALT[3], FIRE[2], FIRE[4]};
			case WATER -> new int[] {WATER[0], WATER[1], WATER[2], WATER[3]};
			case EARTH -> new int[] {ROCK[1], ROCK[2], ROCK[3], ROCK[4]};
			case AIR -> new int[] {AIR[0], AIR[1], AIR[2], AIR[3]};
		};
		int iris = switch (e) {
			case FIRE -> FIRE[2];
			case WATER -> WATER[2];
			case EARTH -> MOSS[1];
			case AIR -> TEAL[1];
		};
		int glare = switch (e) {
			case FIRE -> FIRE[5];
			case WATER -> WATER[4];
			case EARTH -> MOSS[3];
			case AIR -> TEAL[2];
		};
		Shape diamond = (x, y) -> Math.abs(x - 7) + Math.abs(y - cy) <= 5.9;
		shade(g, diamond, frame, 7, cy, 6.5, 0.6);
		Shape socket = (x, y) -> Math.abs(x - 7) + Math.abs(y - cy) * 1.3 <= 3.9;
		g.fill(socket, rgb(22, 18, 34));
		Shape eye = ellipse(7, cy, 3.0, 1.7);
		int sclera = charging ? glare : rgb(236, 232, 222);
		g.fill(eye, sclera);
		int look = f == 1 ? -1 : f == 2 ? 1 : 0;
		int ex = 6 + look, ey = (int) Math.floor(cy) - 1;
		g.fill(rect(ex, ey, 2, 2), charging ? WHITE : iris);
		if (!charging) g.set(ex + 1, ey + 1, OUTLINE);
		decorateCaster(g, e, f, cy);
		g.outline(OUTLINE);
		if (charging) {
			int glow = withAlpha(glare, 200);
			int y = (int) Math.floor(cy);
			g.overIfEmpty(0, y, glow);
			g.overIfEmpty(13, y, glow);
			g.overIfEmpty(7, 0, glow);
			g.overIfEmpty(6, 0, glow);
			g.overIfEmpty(1, y - 4, withAlpha(glare, 150));
			g.overIfEmpty(12, y + 4, withAlpha(glare, 150));
			g.overIfEmpty(12, y - 4, withAlpha(glare, 150));
			g.overIfEmpty(1, y + 4, withAlpha(glare, 150));
		}
	}

	private static void decorateCaster(Img g, El e, int f, double cy) {
		int top = (int) Math.floor(cy - 5.9);
		int bottom = (int) Math.floor(cy + 5.4);
		switch (e) {
			case FIRE -> {
				int lean = f == 1 ? 1 : f == 2 ? -1 : 0;
				g.set(7, top, FIRE[4]);
				g.set(6, top, FIRE[3]);
				g.set(7 + lean, top - 1, FIRE[3]);
			}
			case WATER -> {
				g.set(6, bottom + 1, WATER[3]);
				g.set(7, bottom + 1, WATER[2]);
				if (f % 2 == 0) g.set(7, bottom + 2, WATER[3]);
			}
			case EARTH -> {
				g.set(6, top, MOSS[2]);
				g.set(7, top, MOSS[1]);
				g.set(5, top + 1, MOSS[2]);
				g.set(8, top + 1, MOSS[1]);
			}
			case AIR -> {
				int flap = f % 2;
				int y = (int) Math.floor(cy);
				g.set(1, y - 1 - flap, AIR[3]);
				g.set(0, y - 2 - flap, AIR[4]);
				g.set(12, y - 1 - flap, AIR[3]);
				g.set(13, y - 2 - flap, AIR[4]);
			}
		}
	}

	private static void brute(Img g, El e, int f) {
		switch (e) {
			case FIRE -> golem(g, f, BASALT, true);
			case WATER -> slime(g, f);
			case EARTH -> golem(g, f, new int[] {ROCK[0], ROCK[1], ROCK[2], ROCK[3]}, false);
			case AIR -> stormCloud(g, f);
		}
	}

	private static void golem(Img g, int f, int[] ramp, boolean magma) {
		int[] step = {0, -1, 0, -1};
		double b = step[f];
		double swing = f == 0 ? 0.8 : f == 2 ? -0.8 : 0;
		Shape feet = ellipse(7, 19.4 + (f == 0 ? 0.6 : 0), 2.8, 1.8).or(ellipse(15, 19.4 + (f == 2 ? 0.6 : 0), 2.8, 1.8));
		Shape torso = ellipse(11, 12.2 + b, 6.6, 6.2).or(ellipse(11, 7.4 + b, 4.4, 3.6));
		Shape arms = disc(3.6, 13 + b + swing, 2.8).or(disc(18.4, 13 + b - swing, 2.8));
		shade(g, feet, ramp, 11, 16, 9, 0.3);
		g.outline(OUTLINE);
		Img limbs = new Img(g.w, g.h);
		shade(limbs, arms, ramp, 11, 10 + b, 10, 0.3);
		limbs.outline(OUTLINE);
		g.draw(limbs);
		Img body = new Img(g.w, g.h);
		shade(body, torso, ramp, 10, 9 + b, 9, 0.4);
		int crack = magma ? FIRE[3] : ramp[0];
		for (int y = 0; y < g.h; y++) {
			for (int x = 0; x < g.w; x++) {
				if (!torso.has(x + 0.5, y + 0.5) || y < 11 + b) continue;
				double n = noise(x * 0.4, (y - b) * 0.4, magma ? 11 : 23);
				if (Math.abs(n - 0.5) < (magma ? 0.05 : 0.035)) body.set(x, y, crack);
			}
		}
		int ey = (int) Math.floor(7 + b);
		body.fill(rect(7, ey - 1, 8, 1), ramp[0]);
		if (magma) {
			int hot = f % 2 == 0 ? FIRE[5] : FIRE[4];
			body.fill(ellipse(11, 14 + b, 2.6, 2.0), hot);
			body.fill(ellipse(11, 14 + b, 1.2, 0.9), FIRE[6]);
			for (int ex : new int[] {8, 12}) {
				body.fill(rect(ex, ey, 2, 2), FIRE[4]);
				body.set(ex + (ex < 11 ? 1 : 0), ey, FIRE[6]);
			}
			body.fill(rect(9, ey + 3, 4, 1), FIRE[3]);
		} else {
			for (int y = 0; y < g.h; y++) {
				for (int x = 0; x < g.w; x++) {
					boolean cap = torso.has(x + 0.5, y + 0.5) && !torso.has(x + 0.5, y + 0.5 - 2.2);
					if (cap || (torso.has(x + 0.5, y + 0.5) && y < ey - 1 && hash(x, y, 5) < 0.45)) {
						body.set(x, y, hash(x, y, 9) < 0.4 ? MOSS[2] : MOSS[1]);
					}
				}
			}
			for (int ex : new int[] {8, 12}) {
				body.fill(rect(ex, ey, 2, 2), MOSS[3]);
				body.set(ex + (ex < 11 ? 1 : 0), ey, WHITE);
			}
			body.set(9, ey + 3, ramp[0]);
			body.set(10, ey + 4, ramp[0]);
			body.set(11, ey + 4, ramp[0]);
			body.set(12, ey + 3, ramp[0]);
		}
		body.outline(OUTLINE);
		g.draw(body);
		if (!magma) {
			Img gems = new Img(g.w, g.h);
			crystal(gems, 15.6, 8.4 + b, 1.6, 5.2, 0.3, f == 1);
			crystal(gems, 17.8, 9.6 + b, 1.1, 3.4, 0.8, false);
			gems.outline(OUTLINE);
			g.draw(gems);
		}
	}

	private static void slime(Img g, int f) {
		double[] sx = {0, 0.9, 0, -0.7};
		double[] sy = {0, -0.8, 0, 0.7};
		double rx = 9.4 + sx[f], ry = 7.8 + sy[f];
		double cy = 19.6 - ry * 0.9;
		Shape blob = (x, y) -> {
			double dx = (x - 11) / rx, dy = (y - cy) / ry;
			return dy > 0 ? Math.pow(Math.abs(dx), 2.4) + Math.pow(dy / 0.9, 4) <= 1 : dx * dx + dy * dy <= 1;
		};
		Img puddle = new Img(g.w, g.h);
		puddle.fill(ellipse(11, 19.8, rx + 1.2, 1.5), withAlpha(WATER[1], 200));
		shade(g, blob, new int[] {WATER[0], WATER[1], WATER[2], WATER[3]}, 9.5, cy - 1, ry + 3, 0.4);
		int[][] bubbles = {{6, 15, 0}, {15, 14, 2}, {12, 17, 1}};
		for (int[] bub : bubbles) {
			int phase = (f + bub[2]) % 4;
			g.set(bub[0], bub[1] - phase, WATER[3]);
			if (phase > 1) g.set(bub[0] + 1, bub[1] - phase, WATER[4]);
		}
		int top = (int) Math.floor(cy - ry) + 1;
		g.fill(rect(6, top + 2, 2, 1), WATER[4]);
		g.set(5, top + 3, WATER[4]);
		g.set(8, top + 1, WATER[5]);
		int ey = (int) Math.floor(cy) - 1;
		for (int ex : new int[] {7, 13}) {
			g.fill(rect(ex, ey + 3, 2, 1), WATER[0]);
			g.fill(rect(ex, ey, 2, 3), WATER[5]);
			g.set(ex + (ex < 11 ? 1 : 0), ey + 1, OUTLINE);
			g.set(ex + (ex < 11 ? 1 : 0), ey + 2, OUTLINE);
		}
		int my = ey + 4;
		g.fill(rect(9, my, 4, 1), OUTLINE);
		g.set(10, my + 1, WATER[0]);
		g.set(11, my + 1, WATER[0]);
		g.outline(OUTLINE);
		g.under(puddle);
	}

	private static void stormCloud(Img g, int f) {
		double hover = BOB[f];
		double boil = 0.5 * Math.sin(f * TAU / 4);
		Shape cloud = disc(11, 10 + hover, 5.6)
			.or(disc(5.4, 11.6 + hover + boil * 0.5, 3.8))
			.or(disc(16.6, 11.6 + hover - boil * 0.5, 3.8))
			.or(disc(8, 6.4 + hover - boil, 3.9))
			.or(disc(14, 6.8 + hover + boil, 3.5))
			.or(ellipse(11, 13.6 + hover, 8.6, 2.6));
		Img rain = new Img(g.w, g.h);
		for (int i = 0; i < 5; i++) {
			int x = 5 + i * 3;
			int y = 17 + ((f * 2 + i * 3) % 5);
			rain.set(x, y, withAlpha(AIR[2], 200));
			rain.set(x, y + 1, withAlpha(AIR[1], 140));
		}
		shade(g, cloud, new int[] {STORM[0], STORM[1], STORM[2], STORM[3], STORM[4]}, 10, 8 + hover, 10, 0.8);
		int ey = (int) Math.floor(9 + hover);
		g.set(7, ey, TEAL[3]);
		g.set(8, ey + 1, TEAL[3]);
		g.set(9, ey + 1, TEAL[2]);
		g.set(15, ey, TEAL[3]);
		g.set(14, ey + 1, TEAL[3]);
		g.set(13, ey + 1, TEAL[2]);
		int my = ey + 4;
		g.set(9, my, OUTLINE);
		g.set(10, my - 1, OUTLINE);
		g.set(11, my, OUTLINE);
		g.set(12, my - 1, OUTLINE);
		g.set(13, my, OUTLINE);
		g.outline(OUTLINE);
		g.under(rain);
		if (f == 1 || f == 3) {
			int[] path = f == 1 ? new int[] {7, 16, 6, 17, 7, 18, 5, 19, 6, 20, 4, 21}
				: new int[] {15, 16, 16, 17, 15, 18, 17, 19, 16, 20, 17, 21};
			for (int i = 0; i < path.length; i += 2) {
				g.set(path[i], path[i + 1], i < 4 ? TEAL[2] : WHITE);
				g.overIfEmpty(path[i] + 1, path[i + 1], withAlpha(TEAL[2], 160));
				g.overIfEmpty(path[i] - 1, path[i + 1], withAlpha(TEAL[2], 110));
			}
		}
	}

	private static void charger(Img g, El e, int f) {
		switch (e) {
			case FIRE -> chargerFire(g, f);
			case WATER -> chargerWater(g, f);
			case EARTH -> chargerEarth(g, f);
			case AIR -> chargerAir(g, f);
		}
	}

	private static Shape horns(double flex) {
		return poly(7.5, 4.6, 9.8, 2.2 + flex, 13.4, 1.8 + flex, 10.2, 3.6, 9.6, 5.0)
			.or(poly(7.5, 9.4, 9.8, 11.8 - flex, 13.4, 12.2 - flex, 10.2, 10.4, 9.6, 9.0));
	}

	private static void chargerFire(Img g, int f) {
		double[] flick = {0, 0.8, 0.3, -0.5};
		Shape trail = rotate(tongue(7, 7, 2.6, 7 + flick[f] * 0.5, 0.6 + flick[f]), 7, 7, -Math.PI / 2)
			.or(rotate(tongue(7, 4.8, 1.5, 4.8, 2.6 + flick[(f + 1) % 4]), 7, 4.8, -Math.PI / 2))
			.or(rotate(tongue(7, 9.2, 1.5, 9.2, 2.6 + flick[(f + 2) % 4]), 7, 9.2, -Math.PI / 2));
		Shape head = disc(8.6, 7, 3.6);
		fillByDepth(g, trail.or(head), FIRE[1], FIRE[2], FIRE[3], FIRE[4]);
		g.fill(disc(8.2, 7, 1.6), FIRE[5]);
		g.fill(horns(0), (x, y) -> y < 7 ? FIRE[5] : FIRE[4]);
		g.set(10, 5, OUTLINE);
		g.set(10, 8, OUTLINE);
		g.outline(OUTLINE);
	}

	private static void chargerWater(Img g, int f) {
		double wag = Math.sin(f * TAU / 4) * 1.2;
		Shape body = ellipse(6.6, 7, 5.0, 3.0).or(poly(9, 4.6, 13.6, 7, 9, 9.4));
		Shape fins = poly(5.4, 4.6, 3.2, 1.2, 7.8, 4.4).or(poly(5.4, 9.4, 3.2, 12.8, 7.8, 9.6));
		Shape tail = poly(2.4, 6.0, 0.2, 3.0 + wag, 1.0, 7, 0.2, 11.0 + wag, 2.4, 8.0);
		Shape all = body.or(fins).or(tail);
		shade(g, all, new int[] {WATER[0], WATER[1], WATER[2], WATER[3]}, 7, 6, 6, 0.6);
		g.fill(rect(4, 6, 7, 1), WATER[3]);
		g.set(10, 6, WATER[4]);
		g.set(10, 5, OUTLINE);
		g.set(10, 8, OUTLINE);
		g.outline(OUTLINE);
	}

	private static void chargerEarth(Img g, int f) {
		int legShift = f % 2 == 0 ? 0 : 1;
		for (int i = 0; i < 3; i++) {
			int x = 3 + i * 3 + (i % 2 == 0 ? legShift : 1 - legShift);
			g.set(x, 1, ROCK[0]);
			g.set(x, 2, ROCK[0]);
			g.set(x, 11, ROCK[0]);
			g.set(x, 12, ROCK[0]);
		}
		Shape shell = ellipse(6.2, 7, 4.9, 4.5);
		shade(g, shell, new int[] {ROCK[1], ROCK[2], ROCK[3], ROCK[4]}, 6, 6, 6, 0.7);
		g.fill(rect(2, 7, 7, 1), ROCK[0]);
		g.set(3, 4, MOSS[2]);
		g.set(4, 3, MOSS[2]);
		g.set(5, 3, MOSS[1]);
		g.set(3, 5, MOSS[1]);
		g.set(6, 9, MOSS[1]);
		Shape head = ellipse(10.6, 7, 2.2, 2.6);
		shade(g, head, new int[] {ROCK[0], ROCK[1], ROCK[2]}, 10, 6, 3, 0.4);
		Shape horn = poly(10.4, 5.4, 13.8, 4.0 - (f == 2 ? 0.6 : 0), 12.0, 7.6, 10.4, 8.2);
		g.fill(horn, (x, y) -> y < 6 ? MOSS[3] : MOSS[2]);
		g.set(11, 5, OUTLINE);
		g.set(11, 8, MOSS[2]);
		g.outline(OUTLINE);
	}

	private static void chargerAir(Img g, int f) {
		double flap = f % 2 == 0 ? 0 : 0.8;
		Shape dart = poly(13.6, 7, 5.6, 0.8 + flap, 3.6, 1.2 + flap, 6.6, 7, 3.6, 12.8 - flap, 5.6, 13.2 - flap);
		shade(g, dart, new int[] {AIR[1], AIR[2], AIR[3], AIR[4]}, 8, 5, 7, 0.6);
		g.fill(poly(13.6, 7, 9, 5.4, 8, 7, 9, 8.6), TEAL[2]);
		g.set(10, 6, OUTLINE);
		g.set(10, 7, OUTLINE);
		g.outline(OUTLINE);
		for (int i = 0; i < 3; i++) {
			int y = 4 + i * 3;
			int len = 2 + (f + i) % 3;
			for (int x = 0; x < len; x++) g.overIfEmpty(x + (i == 1 ? 1 : 0), y, withAlpha(TEAL[2], 90 + x * 50));
		}
	}

	private static void shifter(Img g, int f) {
		double cy = 7 + BOB[f];
		double edge = 7 + 2.6 * Math.sin(f * TAU / 4);
		Shape prism = poly(7, cy - 6.6, 12.4, cy - 0.6, 7, cy + 6.6, 1.6, cy - 0.6);
		g.fill(prism, (x, y) -> {
			boolean left = x + 0.5 < edge;
			boolean upper = y + 0.5 < cy - 0.6;
			if (upper) return left ? GREY[5] : GREY[3];
			return left ? GREY[3] : GREY[1];
		});
		int top = (int) Math.floor(cy - 6.6);
		g.set(6, top + 2, WHITE);
		g.set(5, top + 3, WHITE);
		int ey = (int) Math.floor(cy) + 1;
		g.set(5, ey, OUTLINE);
		g.set(5, ey + 1, OUTLINE);
		g.set(8, ey, OUTLINE);
		g.set(8, ey + 1, OUTLINE);
		g.outline(OUTLINE);
		int orbit = f % 2 == 0 ? 0 : 1;
		g.overIfEmpty(1, 2 + orbit, GREY[4]);
		g.overIfEmpty(12, 11 - orbit, GREY[3]);
	}

	private static void boss(Img g, int f) {
		double[] pulses = {0, 0.5, 1, 0.5};
		double pulse = pulses[f];
		Img back = new Img(g.w, g.h);
		thinRing(back, 14.5, withAlpha(GREY[3], 150));
		thinRing(back, 12.5, withAlpha(GREY[2], 90));
		Img shards = new Img(g.w, g.h);
		for (int k = 0; k < 4; k++) {
			double a = k * TAU / 4 + f * TAU / 16;
			double sx = 20 + Math.cos(a) * 14.4, sy = 20 + Math.sin(a) * 14.4;
			double rx = Math.cos(a), ry = Math.sin(a);
			Shape shard = poly(sx + rx * 4.4, sy + ry * 4.4, sx - ry * 2.2, sy + rx * 2.2,
				sx - rx * 3.4, sy - ry * 3.4, sx + ry * 2.2, sy - rx * 2.2);
			facets(shards, shard, sx, sy, 4, a + Math.PI / 4, new int[] {GREY[1], GREY[2], GREY[4], GREY[5]});
		}
		shards.outline(OUTLINE);
		double scale = 9.0 + pulse * 0.5;
		Shape heart = (x, y) -> {
			double hx = (x - 20) / scale, hy = -(y - 21.5) / scale;
			double q = hx * hx + hy * hy - 1;
			return q * q * q - hx * hx * hy * hy * hy <= 0;
		};
		double fx = 19.5, fy = 18.5;
		g.fill(heart, (x, y) -> {
			double a = Math.atan2(y + 0.5 - fy, x + 0.5 - fx);
			int sector = (int) Math.floor((a + Math.PI) / TAU * 8) % 8;
			double mid = (sector + 0.5) / 8 * TAU - Math.PI;
			double facing = -0.6 * Math.cos(mid) - 0.8 * Math.sin(mid);
			int idx = (int) Math.round(1.5 + facing * 1.6);
			return GREY[Math.max(0, Math.min(4, idx))];
		});
		for (int y = 0; y < g.h; y++) {
			for (int x = 0; x < g.w; x++) {
				if (!g.on(x, y)) continue;
				boolean topLeftEdge = !heart.has(x - 0.5, y + 0.5) || !heart.has(x + 0.5, y - 0.5);
				if (topLeftEdge && x + y < 40) g.set(x, y, GREY[5]);
			}
		}
		double core = 3.2 + pulse * 1.2;
		Shape halo = disc(19.5, 20, core + 2.2);
		g.fill(halo.and(heart), (x, y) -> mix(g.get(x, y), WHITE, 0.55));
		g.fill(disc(19.5, 20, core), WHITE);
		double notch = 21.5 - scale;
		g.fill(poly(20, notch - 2.6, 22, notch, 20, notch + 2.4, 18, notch), (x, y) -> x < 20 ? GREY[5] : GREY[3]);
		g.outline(OUTLINE);
		g.set(18, 18, WHITE);
		g.under(back);
		g.draw(shards);
	}


	private static void bolt(Img g, El e, int f) {
		switch (e) {
			case FIRE -> {
				Shape head = disc(5.6, 4, 2.4);
				g.fill(head, (x, y) -> {
					double d = Math.hypot(x + 0.5 - 5.9, y + 0.5 - 3.8);
					return d < 1.1 ? FIRE[6] : d < 1.9 ? FIRE[5] : FIRE[4];
				});
				int[][] tails = {{2, 3, 2, 1}, {4, 3, 5, 4}, {3, 5, 4, 4}, {2, 1, 2, 3}};
				int[] flame = {FIRE[3], FIRE[2], FIRE[2], FIRE[1], FIRE[1]};
				for (int row = 0; row < 4; row++) {
					int y = 2 + row, start = 0;
					while (!g.on(start, y)) start++;
					int len = tails[row][f];
					for (int i = 0; i < len; i++) g.set(start - 1 - i, y, flame[i == len - 1 ? 4 : i]);
				}
			}
			case WATER -> {
				Shape orb = disc(5, 4, 2.7);
				shade(g, orb, new int[] {WATER[1], WATER[2], WATER[3], WATER[4]}, 5, 4, 3, 0.4);
				g.set(4, 2, WATER[5]);
				g.set(4, 3, WHITE);
				int t = f % 4;
				g.set(1 - (t % 2), 3 + (t / 2), WATER[3]);
				g.set(2, 5 - (t % 2), WATER[4]);
				g.set(0, 4 + (t % 2), withAlpha(WATER[3], 140));
			}
			case EARTH -> {
				Shape shard = poly(7.4, 4, 2.2, 1.2, 1.0, 4.4, 2.4, 6.8);
				Shape upper = poly(7.4, 4, 2.2, 1.2, 1.0, 4.4);
				g.fill(shard, (x, y) -> upper.has(x + 0.5, y + 0.5) ? (y < 2 ? ROCK[4] : ROCK[3]) : ROCK[1]);
				g.set(6, 3, MOSS[3]);
				g.set(6, 4, MOSS[2]);
				g.set(2 + f, 2, f == 0 ? WHITE : ROCK[4]);
				g.outline(OUTLINE);
			}
			case AIR -> {
				double wob = f % 2 == 0 ? 0 : 0.3;
				Shape crescent = disc(3.4, 4, 3.9 + wob).minus(disc(1.4, 4, 3.6 + wob));
				g.fill(crescent, (x, y) -> y < 3 ? WHITE : y < 5 ? AIR[3] : TEAL[2]);
				for (int i = 0; i < 2; i++) g.overIfEmpty(1 + ((f + i) % 3), 2 + i * 4, withAlpha(TEAL[2], 120));
			}
		}
	}


	private static void shadow(Img g) {
		g.fill(ellipse(8, 3, 8, 3), argb(70, 0, 0, 0));
		g.fill(ellipse(8, 3, 6, 2), argb(95, 0, 0, 0));
	}

	private static void essence(Img g, int f) {
		int[] widths = {3, 2, 1, 2};
		int half = widths[f];
		for (int y = 0; y < 7; y++) {
			int dy = Math.abs(y - 3);
			int span = Math.max(0, half - Math.max(0, dy - (3 - half)));
			if (dy == 3) span = 0;
			for (int x = 3 - span; x <= 3 + span; x++) {
				boolean leftFacet = f == 3 ? x > 3 : x < 3;
				int v = y < 3 ? (leftFacet || x == 3 ? 255 : 205) : (leftFacet ? 190 : 140);
				if (x == 3 && y >= 3) v = 175;
				g.set(x, y, grey(v));
			}
		}
		g.set(3, 0, grey(230));
		g.set(3, 6, grey(140));
		if (f == 0) g.set(2, 2, WHITE);
	}

	private static final String[] HEART_BIG = {
		".OO...OO.",
		"OhRO.ORrO",
		"ORrrOrrdO",
		"ORrrrrrdO",
		".OrrrrdO.",
		"..OrrdO..",
		"...OdO...",
		"....O....",
	};

	private static final String[] HEART_SMALL = {
		".OO.OO.",
		"OhRORrO",
		"ORrrrdO",
		".OrrdO.",
		"..OdO..",
		"...O...",
	};

	private static void heartPickup(Img g, int f) {
		int[] colors = {OUTLINE, RED[4], RED[3], RED[2], RED[1]};
		if (f == 0) g.art(1, 2, "OhRrd", colors, HEART_SMALL);
		else g.art(0, 1, "OhRrd", colors, HEART_BIG);
	}

	private static void heartIcon(Img g, boolean full) {
		int[] colors = full ? new int[] {OUTLINE, RED[4], RED[3], RED[2], RED[1]}
			: new int[] {rgb(96, 88, 118), rgb(58, 52, 74), rgb(44, 40, 60), rgb(34, 30, 48), rgb(28, 25, 40)};
		g.art(0, 0, "OhRrd", colors, HEART_BIG);
	}

	private static final String[][] RUNES = {
		{"#.#", ".#.", "#.#"},
		{"###", ".#.", ".#."},
		{".#.", "#.#", ".#."},
		{"#..", "###", "..#"},
		{".#.", ".#.", "###"},
		{"#.#", "#.#", ".#."},
	};

	private static void telegraph(Img g, int f) {
		thinRing(g, 11.5, withAlpha(WHITE, 235));
		thinRing(g, 4.5, withAlpha(WHITE, 130));
		for (int k = 0; k < 6; k++) {
			double a = k * TAU / 6 + f * TAU / 24;
			int cx = (int) Math.round(12 + Math.cos(a) * 8) - 1, cy = (int) Math.round(12 + Math.sin(a) * 8) - 1;
			String[] rune = RUNES[k];
			for (int y = 0; y < 3; y++) {
				for (int x = 0; x < 3; x++) {
					if (rune[y].charAt(x) == '#') g.set(cx + x, cy + y, withAlpha(WHITE, 190));
				}
			}
		}
	}


	private static final int GROUT = rgb(10, 11, 19);
	private static final int[] SLATE = {rgb(15, 16, 27), rgb(18, 19, 32), rgb(22, 24, 39), rgb(27, 29, 46)};

	private static void floor(Img g, int v) {
		g.fill(rect(0, 0, 16, 16), GROUT);
		int[][] slabs = switch (v) {
			case 0 -> new int[][] {{0, 0, 15, 15}};
			case 1 -> new int[][] {{0, 0, 15, 7}, {0, 8, 15, 7}};
			case 2 -> new int[][] {{0, 0, 7, 7}, {8, 0, 7, 7}, {0, 8, 7, 7}, {8, 8, 7, 7}};
			default -> new int[][] {{0, 0, 7, 15}, {8, 0, 7, 7}, {8, 8, 7, 7}};
		};
		for (int[] s : slabs) slab(g, s[0], s[1], s[2], s[3], v * 7 + s[0] + s[1]);
		if (v == 3) {
			int[] crack = {2, 3, 3, 4, 3, 5, 4, 6, 4, 7, 3, 8, 4, 9};
			for (int i = 0; i < crack.length; i += 2) g.set(crack[i], crack[i + 1], GROUT);
		}
	}

	private static void slab(Img g, int x0, int y0, int w, int h, int seed) {
		for (int y = y0; y < y0 + h; y++) {
			for (int x = x0; x < x0 + w; x++) {
				double n = hash(x, y, seed);
				int c = n < 0.07 ? SLATE[0] : n > 0.95 ? SLATE[2] : SLATE[1];
				if (y == y0 || x == x0) c = SLATE[2];
				if (y == y0 && x == x0) c = SLATE[3];
				if (y == y0 + h - 1 || x == x0 + w - 1) c = SLATE[0];
				g.set(x, y, c);
			}
		}
	}

	private static void floorDetail(Img g, int v) {
		switch (v) {
			case 0 -> {
				int[] crack = {3, 4, 4, 5, 5, 5, 6, 6, 7, 7, 8, 7, 9, 8, 10, 9, 10, 10, 11, 11, 6, 7, 6, 8, 5, 9, 9, 6, 10, 5};
				for (int i = 0; i < crack.length; i += 2) {
					g.set(crack[i], crack[i + 1], rgb(8, 8, 15));
					g.overIfEmpty(crack[i], crack[i + 1] + 1, rgb(28, 30, 46));
				}
			}
			case 1 -> {
				pebbleAt(g, 4, 5, 2, 2);
				pebbleAt(g, 9, 8, 3, 2);
				pebbleAt(g, 6, 11, 2, 1);
				pebbleAt(g, 12, 4, 1, 1);
			}
			case 2 -> {
				int dark = rgb(36, 64, 40), mid = rgb(58, 100, 50), tip = rgb(96, 146, 66);
				int[][] blades = {{5, 10, -1, 2}, {7, 10, 0, 4}, {8, 10, 1, 3}, {10, 10, 1, 2}, {9, 10, 0, 2}, {6, 10, -1, 3}};
				for (int[] b : blades) {
					for (int i = 0; i < b[3]; i++) {
						int x = b[0] + (i >= b[3] / 2 + 1 ? b[2] : 0), y = b[1] - i;
						g.set(x, y, i == b[3] - 1 ? tip : i == 0 ? dark : mid);
					}
				}
				g.fill(rect(5, 11, 6, 1), rgb(24, 40, 30));
			}
			case 3 -> {
				int carved = rgb(38, 42, 70), lit = rgb(64, 76, 120);
				int[] rune = {5, 4, 5, 5, 5, 6, 5, 7, 5, 8, 5, 9, 6, 5, 7, 6, 8, 7, 9, 8, 10, 9, 10, 10, 10, 11, 9, 11, 8, 11};
				for (int i = 0; i < rune.length; i += 2) g.set(rune[i], rune[i + 1], i % 6 == 0 ? lit : carved);
			}
			case 4 -> {
				int bone = rgb(150, 144, 132), boneDark = rgb(100, 96, 92), eye = rgb(20, 18, 26);
				g.fill(rect(5, 5, 4, 3), bone);
				g.fill(rect(6, 8, 2, 1), boneDark);
				g.set(5, 7, boneDark);
				g.set(8, 7, boneDark);
				g.set(6, 6, eye);
				g.set(8, 6, eye);
				g.set(5, 5, rgb(180, 174, 160));
				for (int x = 9; x < 13; x++) g.set(x, 11, x % 3 == 0 ? boneDark : bone);
				g.set(9, 10, bone);
				g.set(12, 12, bone);
			}
			default -> {
				Shape puddle = ellipse(8, 9, 4.6, 2.6).or(ellipse(5.5, 8, 2.2, 1.6)).or(ellipse(11, 10, 2.2, 1.6));
				g.fill(puddle, argb(220, 12, 16, 32));
				g.set(5, 7, rgb(40, 56, 92));
				g.set(6, 7, rgb(30, 42, 72));
				g.set(9, 8, rgb(30, 42, 72));
			}
		}
	}

	private static void pebbleAt(Img g, int x, int y, int w, int h) {
		g.fill(rect(x, y, w, h), rgb(66, 66, 84));
		g.set(x, y, rgb(98, 98, 120));
		g.fill(rect(x, y + h, w, 1), rgb(9, 9, 16));
		g.set(x + w - 1, y + h - 1, rgb(40, 40, 54));
	}

	private static void wall(Img g, int v) {
		int mortar = rgb(20, 20, 33);
		g.fill(rect(0, 0, 16, 16), mortar);
		int[][] courses = {{1, 5, 0}, {7, 5, 4}, {13, 2, 0}};
		for (int[] c : courses) {
			for (int bx = c[2] - 8; bx < 16; bx += 8) brick(g, bx, c[0], 7, c[1], v * 31 + bx + c[0]);
		}
		for (int x = 0; x < 16; x++) {
			g.set(x, 0, STONE[5]);
			g.set(x, 1, STONE[4]);
			g.set(x, 15, rgb(12, 12, 22));
		}
		if (v == 1) {
			int[] crack = {9, 2, 10, 3, 10, 4, 11, 5, 3, 8, 4, 9, 4, 10};
			for (int i = 0; i < crack.length; i += 2) g.set(crack[i], crack[i + 1], mortar);
		} else if (v == 2) {
			int[] moss = {1, 6, 2, 6, 3, 6, 2, 7, 12, 12, 13, 12, 13, 13, 6, 2, 7, 2};
			int lit = rgb(70, 112, 58), shade = rgb(46, 80, 46);
			for (int i = 0; i < moss.length; i += 2) g.set(moss[i], moss[i + 1], i % 4 == 0 ? lit : shade);
		}
	}

	private static void brick(Img g, int x0, int y0, int w, int h, int seed) {
		int base = STONE[1 + (int) (hash(seed, 3, 77) * 2.99)];
		for (int y = y0; y < y0 + h; y++) {
			for (int x = x0; x < x0 + w; x++) {
				if (x < 0 || x > 15) continue;
				int c = base;
				if (y == y0 || x == x0) c = mix(base, STONE[4], 0.45);
				if (y == y0 + h - 1 || x == x0 + w - 1) c = STONE[0];
				if (hash(x, y, seed) < 0.08) c = STONE[0];
				g.set(x, y, c);
			}
		}
	}

	private static void pillar(Img g) {
		Shape base = rect(0.5, 19, 15, 4.6);
		Shape shaft = rect(2, 6, 12, 14);
		Shape cap = rect(1, 0.6, 14, 6.4);
		g.fill(base, (x, y) -> y == 19 ? STONE[3] : x < 4 ? STONE[2] : x > 12 ? STONE[0] : STONE[1]);
		g.fill(shaft, (x, y) -> {
			double t = (x + 0.5 - 2) / 12.0;
			double light = 1 - Math.abs(t - 0.3) * 1.6;
			int c = pick(new int[] {STONE[0], STONE[1], STONE[2], STONE[3]}, light, x, y, 0.5);
			if ((y - 8) % 4 == 0 && y > 8) c = STONE[0];
			return c;
		});
		g.fill(cap, (x, y) -> {
			if (y == 0 || x == 1) return STONE[5];
			if (y >= 6) return STONE[2];
			if (x == 14) return STONE[3];
			return STONE[4];
		});
		g.fill(rect(4, 2, 8, 3), STONE[3]);
		g.fill(rect(4, 2, 8, 1), mix(STONE[3], STONE[4], 0.5));
		g.fill(rect(1, 7, 14, 1), STONE[0]);
		int rune = rgb(96, 120, 230), runeHot = rgb(190, 215, 255), halo = rgb(58, 64, 112);
		int[] glyph = {7, 10, 7, 11, 7, 12, 7, 13, 7, 14, 7, 15, 6, 11, 5, 10, 8, 11, 9, 10, 6, 14, 8, 14};
		for (int i = 0; i < glyph.length; i += 2) {
			for (int[] n : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
				int hx = glyph[i] + n[0], hy = glyph[i + 1] + n[1];
				if (g.get(hx, hy) != rune && g.get(hx, hy) != runeHot) g.set(hx, hy, mix(g.get(hx, hy), halo, 0.6));
			}
		}
		for (int i = 0; i < glyph.length; i += 2) g.set(glyph[i], glyph[i + 1], i == 6 ? runeHot : rune);
		g.outline(OUTLINE);
	}

	private static Shape blob(double cx, double cy, double r, double wobble, int seed, int f) {
		double p1 = hash(1, 0, seed) * TAU, p2 = hash(2, 0, seed) * TAU, p3 = hash(3, 0, seed) * TAU;
		return (x, y) -> {
			double dx = x - cx, dy = y - cy, a = Math.atan2(dy, dx);
			double rr = r + 0.9 * Math.sin(3 * a + p1) + 0.6 * Math.sin(5 * a + p2) + 0.35 * Math.sin(8 * a + p3)
				+ wobble * Math.sin(2 * a + f * TAU / 4);
			return dx * dx + dy * dy <= rr * rr;
		};
	}

	private static void hazard(Img g, El e, int f) {
		switch (e) {
			case FIRE -> lava(g, f);
			case WATER -> pool(g, f);
			case EARTH -> mud(g, f);
			case AIR -> vortex(g, f);
		}
	}

	private static void lava(Img g, int f) {
		Shape pool = blob(16, 16, 13.4, 0.3, 3, f);
		double[] d = depth(g.w, g.h, pool);
		g.fill(pool, (x, y) -> {
			double depth = d[y * g.w + x];
			if (depth < 1.5) return rgb(52, 16, 18);
			double crust = noise(x * 0.2, y * 0.2, 5) * 0.75 + noise(x * 0.5, y * 0.5, 6) * 0.25;
			if (depth < 2.5) return crust < 0.5 ? FIRE[0] : FIRE[1];
			if (crust < 0.5) return crust < 0.4 && hash(x, y, 2) < 0.4 ? rgb(74, 24, 24) : rgb(54, 18, 22);
			double heat = loopNoise(x * 0.3, y * 0.3, f, 0.5, 7) * 0.6 + (crust - 0.5) * 1.6;
			return pick(new int[] {FIRE[1], FIRE[2], FIRE[3], FIRE[4], FIRE[5]}, heat, x, y, 0.5);
		});
		int[][] bubbles = {{10, 11, 0}, {21, 14, 1}, {14, 21, 2}, {19, 8, 3}};
		for (int[] b : bubbles) {
			int phase = (f + b[2]) % 4;
			int x = b[0], y = b[1];
			switch (phase) {
				case 0 -> g.fill(rect(x - 1, y - 1, 2, 2), FIRE[5]);
				case 1 -> g.fill(bubble(x, y), FIRE[5]);
				case 2 -> g.fill(disc(x, y, 2.2).minus(disc(x, y, 1.3)), FIRE[6]);
				default -> {
					g.set(x - 2, y - 1, FIRE[5]);
					g.set(x + 2, y - 2, FIRE[5]);
					g.set(x, y - 3, FIRE[6]);
				}
			}
		}
	}

	private static Shape bubble(int x, int y) {
		return disc(x, y, 1.6).minus(disc(x, y, 0.8));
	}

	private static void pool(Img g, int f) {
		Shape pool = blob(16, 16, 13.4, 0.35, 8, f);
		double[] d = depth(g.w, g.h, pool);
		int[] deep = {WATER[3], WATER[2], WATER[1], rgb(18, 40, 118), WATER[0]};
		g.fill(pool, (x, y) -> {
			double depth = d[y * g.w + x];
			if (depth < 1.5) return hash(x + f * 3, y, 4) < 0.35 ? WATER[5] : WATER[4];
			double r = Math.hypot(x + 0.5 - 16, y + 0.5 - 16);
			for (int k = 0; k < 2; k++) {
				double ring = 2.5 + ((f + 2 * k) % 4) * 2.6;
				if (Math.abs(r - ring) < 0.5 && hash(x, y, 9 + k) < 0.65) return pick(deep, depth / 9.0 - 0.3, x, y, 0);
			}
			return pick(deep, depth / 9.0, x, y, 0.9);
		});
		int[][] glints = {{8, 9}, {10, 7}, {21, 23}};
		for (int i = 0; i < glints.length; i++) {
			if ((f + i) % 2 == 0) g.set(glints[i][0], glints[i][1], WHITE);
		}
	}

	private static void mud(Img g, int f) {
		Shape pit = blob(16, 16, 13.2, 0.15, 13, 0);
		double[] d = depth(g.w, g.h, pit);
		int[] mudRamp = {rgb(46, 32, 26), rgb(66, 46, 32), rgb(88, 64, 42), rgb(112, 84, 54)};
		g.fill(pit, (x, y) -> {
			double depth = d[y * g.w + x];
			if (depth < 1.5) return rgb(36, 25, 22);
			double dx = x + 0.5 - 16, dy = y + 0.5 - 16, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
			double swirl = Math.sin(2 * a + 0.55 * r + f * TAU / 8);
			double n = noise(x * 0.35, y * 0.35, 21);
			double t = 0.45 + swirl * 0.32 + (n - 0.5) * 0.3 - (depth < 3 ? 0.25 : 0);
			return pick(mudRamp, t, x, y, 0.7);
		});
		int root = rgb(82, 58, 40), rootLit = rgb(128, 96, 62), rootShade = rgb(30, 21, 18);
		double[][] roots = {{-2.4, 9}, {0.6, 8}, {2.2, 10}};
		for (double[] rt : roots) {
			for (int i = 0; i < rt[1]; i++) {
				double r = 15 - i;
				double a = rt[0] + Math.sin(i * 0.9 + rt[0]) * 0.12;
				int x = (int) Math.floor(16 + Math.cos(a) * r), y = (int) Math.floor(16 + Math.sin(a) * r);
				g.set(x, y + 1, rootShade);
				g.set(x, y, root);
				g.set(x, y - 1, i % 3 == 0 ? root : rootLit);
			}
		}
		g.set(5, 25, MOSS[1]);
		g.set(4, 24, MOSS[2]);
		int[][] bubbles = {{12, 13, 0}, {20, 18, 2}};
		for (int[] b : bubbles) {
			int phase = (f + b[2]) % 4;
			if (phase == 1) g.set(b[0], b[1], mudRamp[3]);
			if (phase == 2) {
				g.fill(bubble(b[0], b[1]), mudRamp[3]);
				g.set(b[0] - 1, b[1] - 2, rgb(150, 120, 80));
			}
		}
	}

	private static void vortex(Img g, int f) {
		Shape area = blob(16, 16, 13.6, 0.2, 17, 0);
		g.fill(area, (x, y) -> {
			double dx = x + 0.5 - 16, dy = y + 0.5 - 16, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
			double arm = Math.sin(3 * a + 0.55 * r - f * TAU / 4);
			int baseAlpha = (int) (40 + 30 * (1 - r / 14));
			if (r < 1.6) return withAlpha(WHITE, 230);
			if (arm > 0.72) {
				int c = r < 5 ? TEAL[3] : r < 9 ? AIR[4] : AIR[3];
				return withAlpha(c, (int) (255 - r * 6));
			}
			if (arm > 0.35 && r < 11) return withAlpha(r < 5 ? TEAL[2] : AIR[2], 120);
			return withAlpha(AIR[2], baseAlpha);
		});
		for (int k = 0; k < 3; k++) {
			double a = k * TAU / 3 + f * TAU / 12;
			g.set((int) Math.floor(16 + Math.cos(a) * 12), (int) Math.floor(16 + Math.sin(a) * 12), k == 0 ? MOSS[2] : AIR[1]);
			g.set((int) Math.floor(16 + Math.cos(a + 1) * 7), (int) Math.floor(16 + Math.sin(a + 1) * 7), TEAL[2]);
		}
	}

	private static void scorch(Img g) {
		Shape splat = blob(8, 8, 5.4, 0, 29, 0);
		double[] d = depth(g.w, g.h, splat);
		g.fill(splat, (x, y) -> {
			double depth = d[y * g.w + x];
			int v = hash(x, y, 31) < 0.3 ? 22 : 8;
			return argb((int) Math.min(200, 100 + depth * 35), v, v, v);
		});
		int[][] dots = {{1, 4}, {14, 6}, {3, 13}, {12, 14}, {13, 2}, {2, 9}};
		for (int[] dot : dots) g.set(dot[0], dot[1], argb(110, 8, 8, 8));
	}


	private static final String PARTICLE_KEYS = "Wlgd";
	private static final int[] PARTICLE_GREYS = {WHITE, grey(220), grey(170), grey(120)};

	private static void spark(Img g) {
		g.art(0, 0, PARTICLE_KEYS, PARTICLE_GREYS, ".l.", "lWl", ".l.");
	}

	private static void ember(Img g, int f) {
		String[][] frames = {
			{"..g..", ".gl..", ".lWg.", "glWlg", ".lWl."},
			{".....", "..g..", ".glg.", ".lWl.", "..l.."},
			{".....", ".....", "..g..", ".gWg.", "..g.."},
			{".....", ".....", ".....", "..l..", "....."},
		};
		g.art(0, 0, PARTICLE_KEYS, PARTICLE_GREYS, frames[f]);
	}

	private static void drop(Img g) {
		g.art(0, 0, PARTICLE_KEYS, PARTICLE_GREYS, ".W.", "WWl", "Wlg", ".g.");
	}

	private static void pebble(Img g, int v) {
		String[][] variants = {{".Wl", "Wlg", "lg."}, {"Wl.", "llg", ".gd"}, {"WWl", "llg", "ggd"}};
		g.art(0, 0, PARTICLE_KEYS, new int[] {grey(240), grey(196), grey(150), grey(110)}, variants[v]);
	}

	private static void shardParticle(Img g, int v) {
		String[][] variants = {{"...W", "..Wl", ".Wlg", "Wlg."}, {".W..", "WWl.", ".llg", "..g."}};
		g.art(0, 0, PARTICLE_KEYS, PARTICLE_GREYS, variants[v]);
	}

	private static void star(Img g, int f) {
		String[][] frames = {
			{"..g..", "..l..", "glWlg", "..l..", "..g.."},
			{".....", "..g..", ".gWg.", "..g..", "....."},
		};
		g.art(0, 0, PARTICLE_KEYS, PARTICLE_GREYS, frames[f]);
	}

	private static void swirl(Img g, int f) {
		Img base = new Img(7, 7);
		for (int i = 0; i <= 40; i++) {
			double t = i / 40.0;
			double a = t * 1.6 * Math.PI;
			double r = 3.1 - 2.0 * t;
			int x = (int) Math.floor(3.5 + Math.cos(a) * r), y = (int) Math.floor(3.5 + Math.sin(a) * r);
			int c = t < 0.4 ? WHITE : t < 0.75 ? grey(215) : grey(165);
			if (!base.on(x, y)) base.set(x, y, c);
		}
		for (int y = 0; y < 7; y++) {
			for (int x = 0; x < 7; x++) {
				int sx = x, sy = y;
				for (int k = 0; k < f; k++) {
					int t = sx;
					sx = sy;
					sy = 6 - t;
				}
				g.set(x, y, base.get(sx, sy));
			}
		}
	}

	private static void smoke(Img g, int f) {
		double grow = 1 + f * 0.22;
		int alpha = new int[] {225, 190, 140, 85}[f];
		double holes = new double[] {0, 0.08, 0.25, 0.45}[f];
		Shape puff = disc(3.6, 4.6, 2.0 * grow).or(disc(4.8, 3.4, 1.7 * grow)).or(disc(5.0, 5.0, 1.8 * grow));
		g.fill(puff, (x, y) -> {
			if (hash(x, y, 50 + f) < holes) return 0;
			double l = lit(x, y, 4, 4, 3.2 * grow);
			int v = (int) (150 + l * 100);
			return argb(alpha, v, v, v);
		});
	}

	private static void streak(Img g) {
		for (int x = 0; x < 8; x++) {
			g.set(x, 0, withAlpha(WHITE, 25 + x * 32));
			if (x >= 3) g.set(x, 1, withAlpha(WHITE, (x - 2) * 30));
		}
	}

	private static void glow(Img g) {
		double r = g.w / 2.0;
		for (int y = 0; y < g.h; y++) {
			for (int x = 0; x < g.w; x++) {
				double t = Math.max(0, 1 - Math.hypot(x + 0.5 - r, y + 0.5 - r) / r);
				g.set(x, y, withAlpha(WHITE, (int) Math.round(255 * t * t)));
			}
		}
	}

	private static void ring(Img g) {
		double r = g.w / 2.0;
		for (int y = 0; y < g.h; y++) {
			for (int x = 0; x < g.w; x++) {
				double d = Math.hypot(x + 0.5 - r, y + 0.5 - r);
				if (d >= r - 1 && d < r) g.set(x, y, withAlpha(WHITE, 175));
				else if (d >= r - 2 && d < r - 1) g.set(x, y, WHITE);
			}
		}
	}

	private static void thinRing(Img g, double rho, int color) {
		double c = g.w / 2.0;
		for (int i = 0; i < g.w; i++) {
			double u = i + 0.5;
			if (u > rho) break;
			int j = (int) Math.round(Math.sqrt(rho * rho - u * u) - 0.5);
			if (j < i) break;
			int[][] pts = {{i, j}, {j, i}};
			for (int[] p : pts) {
				int a = p[0], b = p[1];
				g.set((int) (c + a), (int) (c + b), color);
				g.set((int) (c - 1 - a), (int) (c + b), color);
				g.set((int) (c + a), (int) (c - 1 - b), color);
				g.set((int) (c - 1 - a), (int) (c - 1 - b), color);
			}
		}
	}


	private static void icon(Img g, El e) {
		switch (e) {
			case FIRE -> {
				g.art(0, 0, "12345", new int[] {FIRE[2], FIRE[3], FIRE[4], FIRE[5], FIRE[6]},
					".........",
					"....1....",
					"...12....",
					"..1231.1.",
					"..12341..",
					".1234421.",
					".1234521.",
					"..12221..",
					".........");
			}
			case WATER -> {
				Shape drop = disc(4.5, 5.4, 2.6).or(tongue(4.5, 4.6, 2.2, 4.5, 0.8));
				shade(g, drop, new int[] {WATER[1], WATER[2], WATER[3]}, 4.5, 5, 3, 0.4);
				g.set(3, 4, WATER[5]);
				g.set(3, 5, WATER[4]);
			}
			case EARTH -> {
				Shape mountain = poly(0.6, 7.9, 4.5, 1.6, 8.4, 7.9);
				g.fill(mountain, (x, y) -> x + 0.5 < 4.5 + (y - 1.6) * 0.15 ? ROCK[3] : ROCK[1]);
				g.fill(poly(3.2, 3.8, 4.5, 1.6, 5.8, 3.8), MOSS[2]);
				g.set(4, 2, MOSS[3]);
			}
			case AIR -> {
				int[] lines = {1, 2, 2, 2, 3, 2, 4, 2, 5, 2, 6, 1, 6, 0,
					1, 4, 2, 4, 3, 4, 4, 4, 5, 4, 6, 4, 7, 5, 7, 6, 6, 7,
					2, 6, 3, 6, 4, 6};
				for (int i = 0; i < lines.length; i += 2) {
					g.set(lines[i], lines[i + 1], i < 14 ? AIR[4] : i < 34 ? AIR[3] : TEAL[2]);
				}
			}
		}
		g.outline(OUTLINE);
	}

	private static void ability(Img g, El e) {
		switch (e) {
			case FIRE -> {
				Shape flame = disc(7.8, 6, 2.9)
					.or(rotate(tongue(7.4, 6, 2.8, 6.6, 1.2), 7.4, 6, -Math.PI / 2))
					.or(rotate(tongue(7.4, 4.2, 1.4, 4.2, 3.4), 7.4, 4.2, -Math.PI / 2))
					.or(rotate(tongue(7.4, 7.8, 1.4, 7.8, 3.0), 7.4, 7.8, -Math.PI / 2));
				fillByDepth(g, flame, FIRE[2], FIRE[3], FIRE[4], FIRE[5]);
				g.fill(disc(8.2, 6, 1.3), FIRE[6]);
				g.outline(OUTLINE);
				g.fill(rect(0, 2, 2, 1), FIRE[4]);
				g.fill(rect(0, 9, 2, 1), FIRE[4]);
				g.set(0, 6, FIRE[5]);
			}
			case WATER -> {
				Shape wave = poly(0.6, 11, 0.6, 7, 2.6, 4.4, 5.4, 2.6, 8.6, 2.6, 10.6, 4.0, 11.2, 6.2, 9.6, 5.4, 8.0, 5.8,
					7.6, 7.6, 9.2, 9.0, 11.4, 9.4, 11.4, 11);
				shade(g, wave, new int[] {WATER[1], WATER[2], WATER[3]}, 6, 4, 8, 0.5);
				for (int y = 0; y < 12; y++) {
					for (int x = 0; x < 12; x++) {
						if (g.on(x, y) && !g.on(x, y - 1) && y < 6) g.set(x, y, WATER[5]);
					}
				}
				g.outline(OUTLINE);
			}
			case EARTH -> {
				g.fill(rect(0.5, 8, 11, 3.5), (x, y) -> y == 8 ? ROCK[3] : ROCK[1]);
				g.fill(poly(2, 8.4, 3.6, 3.4, 5.2, 8.4), (x, y) -> x < 4 ? ROCK[4] : ROCK[2]);
				g.fill(poly(5.4, 8.4, 7.6, 1.0, 9.8, 8.4), (x, y) -> x < 7 ? ROCK[4] : x < 8 ? ROCK[3] : ROCK[2]);
				g.set(7, 1, MOSS[3]);
				g.set(7, 2, MOSS[2]);
				g.set(3, 4, MOSS[2]);
				int[] crack = {4, 9, 5, 10, 6, 9, 7, 10, 8, 10};
				for (int i = 0; i < crack.length; i += 2) g.set(crack[i], crack[i + 1], OUTLINE);
				g.outline(OUTLINE);
			}
			case AIR -> {
				Shape back = poly(2, 2, 5, 2, 9, 6, 5, 10, 2, 10, 6, 6);
				Shape front = poly(6.5, 3, 8.5, 3, 11.5, 6, 8.5, 9, 6.5, 9, 9.5, 6);
				Shape chevrons = back.or(front);
				g.fill(chevrons, (x, y) -> y < 6 ? AIR[4] : AIR[2]);
				g.outline(OUTLINE);
				g.set(0, 6, TEAL[2]);
				g.set(1, 6, TEAL[1]);
			}
		}
	}


	private static void shade(Img g, Shape s, int[] ramp, double cx, double cy, double r, double dither) {
		g.fill(s, (x, y) -> pick(ramp, lit(x, y, cx, cy, r), x, y, dither));
	}

	/** Cut-gem look: each wedge around (cx, cy) gets one flat tone instead of a smooth gradient. */
	private static void facets(Img g, Shape s, double cx, double cy, int sectors, double turn, int[] ramp) {
		g.fill(s, (x, y) -> {
			double a = Math.atan2(y + 0.5 - cy, x + 0.5 - cx) + turn;
			int sector = Math.floorMod((int) Math.floor((a + Math.PI) / TAU * sectors), sectors);
			double mid = (sector + 0.5) / sectors * TAU - Math.PI - turn;
			double facing = -0.6 * Math.cos(mid) - 0.8 * Math.sin(mid);
			int idx = (int) Math.round((facing + 1) / 2 * (ramp.length - 1));
			return ramp[Math.max(0, Math.min(ramp.length - 1, idx))];
		});
	}

	/** Emissive things (flames) brighten towards their middle rather than towards the light. */
	private static void fillByDepth(Img g, Shape s, int... ramp) {
		double[] d = depth(g.w, g.h, s);
		g.fill(s, (x, y) -> ramp[Math.min(ramp.length - 1, (int) d[y * g.w + x] - 1)]);
	}

	private static double lit(int x, int y, double cx, double cy, double r) {
		double nx = (x + 0.5 - cx) / r, ny = (y + 0.5 - cy) / r, d2 = nx * nx + ny * ny;
		if (d2 > 1) {
			double d = Math.sqrt(d2);
			nx /= d;
			ny /= d;
			d2 = 1;
		}
		double l = -0.48 * nx - 0.58 * ny + 0.66 * Math.sqrt(1 - d2);
		return Math.pow(clamp01((l + 1) / 2), 1.5);
	}

	private static int pick(int[] ramp, double t, int x, int y, double dither) {
		double v = clamp01(t) * ramp.length + (bayer(x, y) - 0.5) * dither;
		return ramp[Math.max(0, Math.min(ramp.length - 1, (int) Math.floor(v)))];
	}

	private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};

	private static double bayer(int x, int y) {
		return (BAYER[(y & 3) * 4 + (x & 3)] + 0.5) / 16.0;
	}

	private static double[] depth(int w, int h, Shape s) {
		double[] d = new double[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) d[y * w + x] = s.has(x + 0.5, y + 0.5) ? 1e9 : 0;
		}
		double diag = Math.sqrt(2);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int i = y * w + x;
				if (d[i] == 0) continue;
				d[i] = Math.min(d[i], Math.min(at(d, w, h, x - 1, y) + 1, at(d, w, h, x, y - 1) + 1));
				d[i] = Math.min(d[i], Math.min(at(d, w, h, x - 1, y - 1), at(d, w, h, x + 1, y - 1)) + diag);
			}
		}
		for (int y = h - 1; y >= 0; y--) {
			for (int x = w - 1; x >= 0; x--) {
				int i = y * w + x;
				if (d[i] == 0) continue;
				d[i] = Math.min(d[i], Math.min(at(d, w, h, x + 1, y) + 1, at(d, w, h, x, y + 1) + 1));
				d[i] = Math.min(d[i], Math.min(at(d, w, h, x + 1, y + 1), at(d, w, h, x - 1, y + 1)) + diag);
			}
		}
		return d;
	}

	private static double at(double[] d, int w, int h, int x, int y) {
		return x < 0 || y < 0 || x >= w || y >= h ? 0 : d[y * w + x];
	}


	private static double hash(int x, int y, int seed) {
		int h = seed * 0x27D4EB2D + x * 0x165667B1 + y * 0x61C88647;
		h = (h ^ (h >>> 15)) * 0x2C1B3C6D;
		h = (h ^ (h >>> 12)) * 0x297A2D39;
		h ^= h >>> 15;
		return (h & 0xFFFFFF) / (double) 0x1000000;
	}

	private static double noise(double x, double y, int seed) {
		int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
		double tx = smooth(x - x0), ty = smooth(y - y0);
		double top = lerp(hash(x0, y0, seed), hash(x0 + 1, y0, seed), tx);
		double bottom = lerp(hash(x0, y0 + 1, seed), hash(x0 + 1, y0 + 1, seed), tx);
		return lerp(top, bottom, ty);
	}

	/** Noise sampled along a small circle in noise space, so frame 0 follows the last frame seamlessly. */
	private static double loopNoise(double x, double y, int frame, double radius, int seed) {
		double a = frame * TAU / 4;
		return noise(x + Math.cos(a) * radius, y + Math.sin(a) * radius, seed);
	}

	private static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	private static double clamp01(double v) {
		return Math.max(0, Math.min(1, v));
	}


	private static int rgb(int r, int g, int b) {
		return argb(255, r, g, b);
	}

	private static int argb(int a, int r, int g, int b) {
		return a << 24 | r << 16 | g << 8 | b;
	}

	private static int grey(int v) {
		return rgb(v, v, v);
	}

	private static int alpha(int c) {
		return c >>> 24;
	}

	private static int withAlpha(int c, int a) {
		return (c & 0xFFFFFF) | Math.max(0, Math.min(255, a)) << 24;
	}

	private static int mix(int a, int b, double t) {
		int out = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int ca = a >>> shift & 0xFF, cb = b >>> shift & 0xFF;
			out |= (int) Math.round(ca + (cb - ca) * t) << shift;
		}
		return out;
	}


	/** A region tested at pixel centres (x + 0.5, y + 0.5). */
	private interface Shape {
		boolean has(double x, double y);

		default Shape or(Shape o) {
			return (x, y) -> has(x, y) || o.has(x, y);
		}

		default Shape and(Shape o) {
			return (x, y) -> has(x, y) && o.has(x, y);
		}

		default Shape minus(Shape o) {
			return (x, y) -> has(x, y) && !o.has(x, y);
		}
	}

	private static Shape disc(double cx, double cy, double r) {
		return (x, y) -> (x - cx) * (x - cx) + (y - cy) * (y - cy) <= r * r;
	}

	private static Shape ellipse(double cx, double cy, double rx, double ry) {
		return (x, y) -> {
			double dx = (x - cx) / rx, dy = (y - cy) / ry;
			return dx * dx + dy * dy <= 1;
		};
	}

	private static Shape rect(double x0, double y0, double w, double h) {
		return (x, y) -> x >= x0 && x < x0 + w && y >= y0 && y < y0 + h;
	}

	private static Shape poly(double... xy) {
		return (x, y) -> {
			boolean inside = false;
			for (int i = 0, j = xy.length - 2; i < xy.length; j = i, i += 2) {
				double xi = xy[i], yi = xy[i + 1], xj = xy[j], yj = xy[j + 1];
				if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside;
			}
			return inside;
		};
	}

	/** Flame/droplet tongue rising from a base of half-width {@code bw} at (bx, by) to a tip at (tx, ty). */
	private static Shape tongue(double bx, double by, double bw, double tx, double ty) {
		return (x, y) -> {
			if (y > by || y < ty) return false;
			double t = (by - y) / (by - ty);
			double centre = bx + (tx - bx) * t * t;
			return Math.abs(x - centre) <= bw * Math.pow(1 - t, 0.85);
		};
	}

	private static Shape rotate(Shape s, double cx, double cy, double angle) {
		double cos = Math.cos(-angle), sin = Math.sin(-angle);
		return (x, y) -> {
			double dx = x - cx, dy = y - cy;
			return s.has(cx + dx * cos - dy * sin, cy + dx * sin + dy * cos);
		};
	}


	private interface Shader {
		int at(int x, int y);
	}

	private static final class Img {
		final int w, h;
		final int[] px;

		Img(int w, int h) {
			this.w = w;
			this.h = h;
			this.px = new int[w * h];
		}

		boolean inside(int x, int y) {
			return x >= 0 && y >= 0 && x < w && y < h;
		}

		int get(int x, int y) {
			return inside(x, y) ? px[y * w + x] : 0;
		}

		boolean on(int x, int y) {
			return alpha(get(x, y)) > 0;
		}

		void set(int x, int y, int c) {
			if (inside(x, y)) px[y * w + x] = c;
		}

		void over(int x, int y, int c) {
			if (!inside(x, y)) return;
			int sa = alpha(c);
			if (sa == 255 || !on(x, y)) {
				if (sa > 0) set(x, y, c);
				return;
			}
			if (sa == 0) return;
			int d = get(x, y);
			double a = sa / 255.0, b = alpha(d) / 255.0 * (1 - a), out = a + b;
			int r = (int) Math.round(((c >> 16 & 0xFF) * a + (d >> 16 & 0xFF) * b) / out);
			int gr = (int) Math.round(((c >> 8 & 0xFF) * a + (d >> 8 & 0xFF) * b) / out);
			int bl = (int) Math.round(((c & 0xFF) * a + (d & 0xFF) * b) / out);
			set(x, y, argb((int) Math.round(out * 255), r, gr, bl));
		}

		void overIfEmpty(int x, int y, int c) {
			if (!on(x, y)) set(x, y, c);
		}

		void fill(Shape s, int c) {
			fill(s, (x, y) -> c);
		}

		void fill(Shape s, Shader shader) {
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					if (s.has(x + 0.5, y + 0.5)) set(x, y, shader.at(x, y));
				}
			}
		}

		void outline(int c) {
			boolean[] edge = new boolean[w * h];
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					if (on(x, y)) continue;
					edge[y * w + x] = on(x - 1, y) || on(x + 1, y) || on(x, y - 1) || on(x, y + 1);
				}
			}
			for (int i = 0; i < edge.length; i++) {
				if (edge[i]) px[i] = c;
			}
		}

		void draw(Img top) {
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) over(x, y, top.get(x, y));
			}
		}

		void under(Img bottom) {
			Img merged = new Img(w, h);
			merged.draw(bottom);
			merged.draw(this);
			System.arraycopy(merged.px, 0, px, 0, px.length);
		}

		void art(int x0, int y0, String keys, int[] colors, String... rows) {
			for (int y = 0; y < rows.length; y++) {
				for (int x = 0; x < rows[y].length(); x++) {
					int k = keys.indexOf(rows[y].charAt(x));
					if (k >= 0) set(x0 + x, y0 + y, colors[k]);
				}
			}
		}
	}
}
