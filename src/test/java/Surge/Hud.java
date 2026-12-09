package Surge;

import nl.klimdanick.E2.Core.Rendering.ShapeBatch;
import nl.klimdanick.E2.Core.Rendering.SpriteBatch;
import nl.klimdanick.E2.Utils.E2Color;

final class Hud {
	private static final float W = ElementalSurge.WIDTH, H = ElementalSurge.HEIGHT;
	private static final float ADVANCE = PixelFont.GLYPH_W + 1;
	private static final float TOP_BAR = 24, BOTTOM_BAR = Arena.BOTTOM + 2;
	private static final float SLOT_W = 66, SLOT_GAP = 4;

	private final Sprites sprites;
	private final Layers layers;

	Hud(Sprites sprites, Layers layers) {
		this.sprites = sprites;
		this.layers = layers;
	}

	void draw(World world, GameState state, int best, boolean newBest, float time) {
		ShapeBatch b = layers.hud;
		switch (state) {
			case TITLE -> title(b, best, time);
			case PLAYING -> playing(b, world, best, time);
			case PAUSED -> {
				playing(b, world, best, time);
				paused(b);
			}
			case GAME_OVER -> {
				playing(b, world, best, time);
				gameOver(b, world, best, newBest, time);
			}
		}
	}

	private void playing(ShapeBatch b, World world, int best, float time) {
		world.drawPopups(b);
		effects(b, world);
		topBar(b, world, best);
		if (world.boss != null) bossBar(b, world.boss, time);
		bottomBar(b, world, time);
		banner(b, world.director);
	}

	private void effects(ShapeBatch b, World world) {
		if (world.flash > 0) b.rect(0, 0, W, H, Palette.alpha(Palette.WHITE, world.flash * 0.12f));
		Player player = world.player;
		boolean lowHp = player.hp == 1 && !player.dead;
		float red = Math.max(world.hurtFlash, lowHp ? 0.35f + 0.15f * (float) Math.sin(world.time * 5) : 0);
		if (red <= 0) return;
		E2Color edge = Palette.alpha(Palette.DANGER, red * 0.6f);
		float t = 6;
		b.rect(0, 0, W, t, edge);
		b.rect(0, H - t, W, t, edge);
		b.rect(0, t, t, H - t * 2, edge);
		b.rect(W - t, t, t, H - t * 2, edge);
	}

	private void topBar(ShapeBatch b, World world, int best) {
		b.rect(0, 0, W, TOP_BAR, Palette.BAR);
		b.rect(0, TOP_BAR, W, 1, Palette.alpha(Palette.BORDER, 0.6f));
		PixelFont.draw(b, "SCORE " + world.score, 8, 4, 1, Palette.TEXT);
		PixelFont.drawCentered(b, world.director.title(), W / 2, 4, 1, world.director.bossWave ? Palette.DANGER : Palette.TEXT);
		PixelFont.drawRight(b, "BEST " + Math.max(best, world.score), W - 8, 4, 1, Palette.DIM);
		Element e = world.player.element;
		if (world.combo >= 2) PixelFont.draw(b, "COMBO X" + world.multiplier(), 8, 14, 1, e.accent);
		PixelFont.drawRight(b, "KILLS " + world.kills, W - 8, 14, 1, Palette.DIM);
		Element prey = e.beats(), threat = e.weakTo();
		String[] texts = { e.label, " BEATS ", prey.label, "   WEAK TO ", threat.label };
		E2Color[] colors = { e.color, Palette.DIM, prey.color, Palette.DIM, threat.color };
		segments(b, W / 2, 14, texts, colors);
	}

	private void bossBar(ShapeBatch b, Boss boss, float time) {
		float width = 200, x = W / 2 - width / 2, y = TOP_BAR + 5;
		Element e = boss.element;
		b.rect(x - 1, y - 1, width + 2, 7, Palette.INK);
		b.rect(x, y, width, 5, Palette.alpha(e.color, 0.2f));
		b.rect(x, y, width * Math.max(0, (float) boss.hp / boss.maxHp), 5, e.color);
		b.rect(x, y, width * Math.max(0, (float) boss.hp / boss.maxHp), 1, e.accent);
		boolean blink = boss.shiftWarning() && ((int) (time * 8)) % 2 == 0;
		String label = "ELEMENTAL HEART - " + e.weakTo().label + " HURTS IT";
		PixelFont.drawCentered(b, label, W / 2, y + 8, 1, blink ? Palette.WHITE : e.weakTo().accent);
	}

	private void bottomBar(ShapeBatch b, World world, float time) {
		b.rect(0, BOTTOM_BAR, W, H - BOTTOM_BAR, Palette.BAR);
		b.rect(0, BOTTOM_BAR, W, 1, Palette.alpha(Palette.BORDER, 0.6f));
		Player player = world.player;
		SpriteBatch ui = layers.ui;
		float middle = BOTTOM_BAR + (H - BOTTOM_BAR) / 2;
		for (int i = 0; i < Player.MAX_HP; i++) {
			Atlas.Sprite heart = i < player.hp ? sprites.heartFull : sprites.heartEmpty;
			heart.draw(ui, 0, 13 + i * 10, middle, sprites.white(1));
		}
		float slotsLeft = W / 2 - (4 * SLOT_W + 3 * SLOT_GAP) / 2;
		for (Element e : Element.values()) {
			float x = slotsLeft + e.ordinal() * (SLOT_W + SLOT_GAP);
			slot(b, ui, e, x, player, middle);
		}
		surgeMeter(b, world, middle, time);
	}

	private void slot(ShapeBatch b, SpriteBatch ui, Element e, float x, Player player, float middle) {
		boolean active = e == player.element;
		float charge = player.abilityCharge(e);
		float top = BOTTOM_BAR + 3;
		b.rect(x, top, SLOT_W, 14, Palette.alpha(e.color, active ? 0.35f : 0.08f));
		b.rect(x, top + 13, SLOT_W * charge, 1, charge >= 1 ? e.accent : Palette.alpha(e.color, 0.6f));
		if (active) b.rect(x, top - 1, SLOT_W, 1, e.accent);
		float iconAlpha = charge >= 1 ? 1 : 0.35f;
		sprites.ability[e.ordinal()].draw(ui, 0, x + 9, middle, sprites.white(iconAlpha));
		E2Color label = active ? Palette.WHITE : Palette.alpha(e.color, charge >= 1 ? 0.85f : 0.45f);
		PixelFont.draw(b, (e.ordinal() + 1) + " " + e.ability, x + 17, middle - 3, 1, label);
	}

	private void surgeMeter(ShapeBatch b, World world, float middle, float time) {
		float barX = 420, barW = W - 8 - barX, y = middle - 3;
		boolean ready = world.surgeCharge >= 1;
		boolean blink = ((int) (time * 4)) % 2 == 0;
		PixelFont.drawRight(b, ready ? "SHIFT!" : "SURGE", barX - 4, y, 1, ready && blink ? Palette.WHITE : Palette.DIM);
		b.rect(barX, y, barW, 7, Palette.alpha(Palette.WHITE, 0.08f));
		Element tint = Element.values()[((int) (time * 8)) % 4];
		E2Color fill = ready ? tint.accent : Palette.alpha(Palette.TEXT, 0.7f);
		b.rect(barX, y, barW * world.surgeCharge, 7, fill);
	}

	private void banner(ShapeBatch b, WaveDirector director) {
		if (director.banner <= 0) return;
		float alpha = Math.min(1, director.banner * 2);
		float y = Arena.CENTER_Y - 36;
		E2Color color = director.bossWave ? Palette.DANGER : Palette.TEXT;
		PixelFont.drawCentered(b, director.title(), W / 2, y, 3, Palette.alpha(color, alpha));
		String hint = director.hint();
		if (!hint.isEmpty()) PixelFont.drawCentered(b, hint, W / 2, y + 28, 1, Palette.alpha(Palette.TEXT, alpha * 0.85f));
	}

	private void title(ShapeBatch b, int best, float time) {
		PixelFont.drawCentered(b, "ELEMENTAL", W / 2, 22, 4, Palette.TEXT);
		String surge = "SURGE";
		float scale = 4;
		float x = W / 2 - Math.round(PixelFont.width(surge, scale) / 2);
		for (int i = 0; i < surge.length(); i++) {
			Element e = Element.values()[(i + (int) (time * 3)) % 4];
			PixelFont.draw(b, String.valueOf(surge.charAt(i)), x + i * ADVANCE * scale, 56, scale, e.color);
		}
		String[] cycle = { "WATER", " > ", "FIRE", " > ", "EARTH", " > ", "AIR", " > ", "WATER" };
		E2Color[] colors = {
			Element.WATER.color, Palette.DIM, Element.FIRE.color, Palette.DIM, Element.EARTH.color,
			Palette.DIM, Element.AIR.color, Palette.DIM, Element.WATER.color,
		};
		segments(b, W / 2, 190, cycle, colors);
		PixelFont.drawCentered(b, "RAM WHAT YOU BEAT - DODGE WHAT BEATS YOU - CHAIN THE BURSTS", W / 2, 202, 1, Palette.DIM);
		PixelFont.drawCentered(b, "WASD MOVE  1-4 Q/E ELEMENT  SPACE POWER  SHIFT SURGE", W / 2, 213, 1, Palette.DIM);
		if (((int) (time * 2)) % 2 == 0) PixelFont.drawCentered(b, "PRESS ENTER", W / 2, 234, 2, Palette.WHITE);
		PixelFont.draw(b, "ESC QUIT", 6, H - 10, 1, Palette.alpha(Palette.DIM, 0.6f));
		if (best > 0) PixelFont.drawRight(b, "BEST " + best, W - 6, H - 10, 1, Palette.alpha(Palette.DIM, 0.8f));
	}

	private void paused(ShapeBatch b) {
		b.rect(0, 0, W, H, Palette.alpha(Palette.INK, 0.65f));
		PixelFont.drawCentered(b, "PAUSED", W / 2, 92, 3, Palette.TEXT);
		PixelFont.drawCentered(b, "ESC OR P RESUME    M MENU", W / 2, 126, 1, Palette.DIM);
		int line = 0;
		for (Element e : Element.values()) {
			String text = e.label + " - " + e.ability + ": " + abilityHelp(e);
			PixelFont.drawCentered(b, text, W / 2, 150 + 11 * line++, 1, Palette.alpha(e.color, 0.9f));
		}
	}

	static String abilityHelp(Element e) {
		return switch (e) {
			case FIRE -> "DASH, LEAVES FLAMES THAT BURN EARTH";
			case WATER -> "WAVE PUSHES, SLOWS, DEFLECTS BOLTS";
			case EARTH -> "QUAKE STUNS, SHATTERS AIR";
			case AIR -> "BLINK THROUGH, CUTS WATER";
		};
	}

	private void gameOver(ShapeBatch b, World world, int best, boolean newBest, float time) {
		b.rect(0, 0, W, H, Palette.alpha(Palette.INK, 0.6f));
		PixelFont.drawCentered(b, "GAME OVER", W / 2, 58, 4, Palette.DANGER);
		PixelFont.drawCentered(b, "SCORE " + world.score, W / 2, 102, 2, Palette.TEXT);
		String stats = "WAVE " + world.wave() + "    KILLS " + world.kills + "    BEST COMBO " + world.bestCombo;
		PixelFont.drawCentered(b, stats, W / 2, 126, 1, Palette.DIM);
		if (newBest) {
			Element e = Element.values()[((int) (time * 6)) % 4];
			PixelFont.drawCentered(b, "NEW BEST!", W / 2, 142, 2, e.accent);
		} else {
			PixelFont.drawCentered(b, "BEST " + best, W / 2, 144, 1, Palette.DIM);
		}
		PixelFont.drawCentered(b, "ENTER RETRY    ESC MENU", W / 2, 184, 1, Palette.TEXT);
	}

	private static void segments(ShapeBatch b, float centerX, float y, String[] texts, E2Color[] colors) {
		float x = centerX - Math.round(PixelFont.width(String.join("", texts), 1) / 2);
		for (int i = 0; i < texts.length; i++) {
			PixelFont.draw(b, texts[i], x, y, 1, colors[i]);
			x += texts[i].length() * ADVANCE;
		}
	}
}
