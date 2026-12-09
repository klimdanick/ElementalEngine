package Surge;

import nl.klimdanick.E2.Core.Rendering.ShapeBatch;
import nl.klimdanick.E2.Utils.E2Color;

final class Hud {
	private static final float W = ElementalSurge.WIDTH, H = ElementalSurge.HEIGHT;
	private static final float ADVANCE = PixelFont.GLYPH_W + 1;
	private static final float SLOT_W = 56, SLOT_GAP = 4;

	void draw(ShapeBatch b, World world, GameState state, int best, boolean newBest, float time) {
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
		effects(b, world);
		topBar(b, world, best);
		bottomBar(b, world, time);
		banner(b, world.director);
	}

	private void effects(ShapeBatch b, World world) {
		if (world.flash > 0) b.rect(0, 0, W, H, Palette.alpha(Palette.WHITE, world.flash * 0.45f));
		if (world.hurtFlash > 0) {
			E2Color red = Palette.alpha(Palette.DANGER, world.hurtFlash * 0.6f);
			float edge = 6;
			b.rect(0, 0, W, edge, red);
			b.rect(0, H - edge, W, edge, red);
			b.rect(0, edge, edge, H - edge * 2, red);
			b.rect(W - edge, edge, edge, H - edge * 2, red);
		}
	}

	private void topBar(ShapeBatch b, World world, int best) {
		b.rect(0, 0, W, World.TOP - 2, Palette.BAR);
		PixelFont.draw(b, "SCORE " + world.score, 8, 3, 1, Palette.TEXT);
		PixelFont.drawCentered(b, "WAVE " + world.director.wave, W / 2, 3, 1, Palette.TEXT);
		PixelFont.drawRight(b, "BEST " + Math.max(best, world.score), W - 8, 3, 1, Palette.DIM);
		Player player = world.player;
		if (world.combo >= 2) PixelFont.draw(b, "COMBO X" + world.multiplier(), 8, 12, 1, player.element.accent);
		Element e = player.element;
		Element prey = e.beats(), threat = e.weakTo();
		String[] texts = { e.label, " BEATS ", prey.label, "   WEAK TO ", threat.label };
		E2Color[] colors = { e.color, Palette.DIM, prey.color, Palette.DIM, threat.color };
		segments(b, W / 2, 12, texts, colors);
	}

	private void bottomBar(ShapeBatch b, World world, float time) {
		float top = World.BOTTOM + 2;
		b.rect(0, top, W, H - top, Palette.BAR);
		Player player = world.player;
		float textY = top + 6;
		PixelFont.draw(b, "HP", 8, textY, 1, Palette.DIM);
		for (int i = 0; i < Player.MAX_HP; i++) {
			E2Color pip = i < player.hp ? Palette.DANGER : Palette.alpha(Palette.DANGER, 0.18f);
			b.rect(24 + i * 10, textY, 8, 7, pip);
		}
		float slotsLeft = W / 2 - (4 * SLOT_W + 3 * SLOT_GAP) / 2;
		for (Element e : Element.values()) {
			float x = slotsLeft + e.ordinal() * (SLOT_W + SLOT_GAP);
			boolean active = e == player.element;
			b.rect(x, top + 3, SLOT_W, 14, Palette.alpha(e.color, active ? 0.4f : 0.08f));
			if (active) b.rect(x, top + 16, SLOT_W, 1, e.accent);
			E2Color label = active ? Palette.WHITE : Palette.alpha(e.color, 0.75f);
			PixelFont.drawCentered(b, (e.ordinal() + 1) + " " + e.label, x + SLOT_W / 2, textY, 1, label);
		}
		surgeMeter(b, world, textY, time);
	}

	private void surgeMeter(ShapeBatch b, World world, float y, float time) {
		float barX = 404, barW = W - 8 - barX;
		boolean ready = world.surgeCharge >= 1;
		boolean blink = ((int) (time * 4)) % 2 == 0;
		E2Color label = ready && blink ? Palette.WHITE : Palette.DIM;
		PixelFont.drawRight(b, ready ? "SHIFT!" : "SURGE", barX - 5, y, 1, label);
		b.rect(barX, y, barW, 7, Palette.alpha(Palette.WHITE, 0.08f));
		Element tint = Element.values()[((int) (time * 8)) % 4];
		E2Color fill = ready ? tint.accent : Palette.alpha(Palette.TEXT, 0.7f);
		b.rect(barX, y, barW * world.surgeCharge, 7, fill);
	}

	private void banner(ShapeBatch b, WaveDirector director) {
		if (director.banner <= 0) return;
		float alpha = Math.min(1, director.banner * 2);
		float y = World.CENTER_Y - 34;
		PixelFont.drawCentered(b, "WAVE " + director.wave, W / 2, y, 3, Palette.alpha(Palette.TEXT, alpha));
		String hint = director.hint();
		if (!hint.isEmpty()) PixelFont.drawCentered(b, hint, W / 2, y + 28, 1, Palette.alpha(Palette.DIM, alpha));
	}

	private void title(ShapeBatch b, int best, float time) {
		PixelFont.drawCentered(b, "ELEMENTAL", W / 2, 26, 4, Palette.TEXT);
		String surge = "SURGE";
		float scale = 4;
		float x = W / 2 - Math.round(PixelFont.width(surge, scale) / 2);
		for (int i = 0; i < surge.length(); i++) {
			Element e = Element.values()[(i + (int) (time * 3)) % 4];
			PixelFont.draw(b, String.valueOf(surge.charAt(i)), x + i * ADVANCE * scale, 60, scale, e.color);
		}
		String[] cycle = { "WATER", " > ", "FIRE", " > ", "EARTH", " > ", "AIR", " > ", "WATER" };
		E2Color[] colors = {
			Element.WATER.color, Palette.DIM, Element.FIRE.color, Palette.DIM, Element.EARTH.color,
			Palette.DIM, Element.AIR.color, Palette.DIM, Element.WATER.color,
		};
		segments(b, W / 2, 192, cycle, colors);
		PixelFont.drawCentered(b, "RAM A WISP WITH THE ELEMENT THAT BEATS IT", W / 2, 204, 1, Palette.DIM);
		PixelFont.drawCentered(b, "WASD MOVE  1-4 OR Q/E ELEMENT  SPACE DASH  SHIFT SURGE", W / 2, 216, 1, Palette.DIM);
		if (((int) (time * 2)) % 2 == 0) PixelFont.drawCentered(b, "PRESS ENTER", W / 2, 234, 2, Palette.WHITE);
		PixelFont.draw(b, "ESC QUIT", 6, H - 10, 1, Palette.alpha(Palette.DIM, 0.6f));
		if (best > 0) PixelFont.drawRight(b, "BEST " + best, W - 6, H - 10, 1, Palette.alpha(Palette.DIM, 0.8f));
	}

	private void paused(ShapeBatch b) {
		b.rect(0, 0, W, H, Palette.alpha(Palette.INK, 0.65f));
		PixelFont.drawCentered(b, "PAUSED", W / 2, 100, 3, Palette.TEXT);
		PixelFont.drawCentered(b, "ESC OR P RESUME    M MENU", W / 2, 134, 1, Palette.DIM);
	}

	private void gameOver(ShapeBatch b, World world, int best, boolean newBest, float time) {
		b.rect(0, 0, W, H, Palette.alpha(Palette.INK, 0.6f));
		PixelFont.drawCentered(b, "GAME OVER", W / 2, 62, 4, Palette.DANGER);
		PixelFont.drawCentered(b, "SCORE " + world.score, W / 2, 106, 2, Palette.TEXT);
		String stats = "WAVE " + world.director.wave + "    ABSORBED " + world.absorbed;
		PixelFont.drawCentered(b, stats, W / 2, 130, 1, Palette.DIM);
		if (newBest) {
			Element e = Element.values()[((int) (time * 6)) % 4];
			PixelFont.drawCentered(b, "NEW BEST!", W / 2, 146, 2, e.accent);
		} else {
			PixelFont.drawCentered(b, "BEST " + best, W / 2, 148, 1, Palette.DIM);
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
