package Surge;

import nl.klimdanick.E2.Core.Rendering.ShapeBatch;
import nl.klimdanick.E2.Utils.E2Color;

final class Icons {
	private static final String[][] SHAPES = {
		{ "..#..", ".##..", ".###.", "#####", ".###." },
		{ "..#..", "..#..", ".###.", "#####", ".###." },
		{ ".....", "..#..", ".###.", "#####", "#####" },
		{ "####.", "....#", ".###.", "#....", ".####" },
	};

	private Icons() {}

	static void draw(ShapeBatch batch, Element element, float centerX, float centerY, float pixel, E2Color color) {
		String[] rows = SHAPES[element.ordinal()];
		float left = centerX - 2.5f * pixel;
		float top = centerY - 2.5f * pixel;
		for (int row = 0; row < rows.length; row++) {
			String line = rows[row];
			int col = 0;
			while (col < line.length()) {
				if (line.charAt(col) != '#') {
					col++;
					continue;
				}
				int start = col;
				while (col < line.length() && line.charAt(col) == '#') col++;
				batch.rect(left + start * pixel, top + row * pixel, (col - start) * pixel, pixel, color);
			}
		}
	}
}
