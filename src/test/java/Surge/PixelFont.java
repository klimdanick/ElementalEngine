package Surge;

import java.util.Arrays;

import nl.klimdanick.E2.Core.Rendering.ShapeBatch;
import nl.klimdanick.E2.Utils.E2Color;

public final class PixelFont {
    public static final int GLYPH_W = 5, GLYPH_H = 7;

    private static final int ADVANCE = GLYPH_W + 1;
    private static final int LINE_HEIGHT = GLYPH_H + 2;
    private static final int RUN_ROW = 0, RUN_COL = 1, RUN_LEN = 2, RUN_SIZE = 3;

    private static final byte[][] RUNS = new byte[128][];

    private PixelFont() {
    }

    public static void draw(ShapeBatch batch, String text, float x, float y, float scale, E2Color color) {
        render(batch, text, x, y, scale, color, 0f);
    }

    public static void drawCentered(ShapeBatch batch, String text, float centerX, float y, float scale, E2Color color) {
        render(batch, text, centerX, y, scale, color, 0.5f);
    }

    public static void drawRight(ShapeBatch batch, String text, float rightX, float y, float scale, E2Color color) {
        render(batch, text, rightX, y, scale, color, 1f);
    }

    public static float width(String text, float scale) {
        float widest = 0;
        int start = 0;
        while (start <= text.length()) {
            int end = lineEnd(text, start);
            widest = Math.max(widest, lineWidth(end - start, scale));
            start = end + 1;
        }
        return widest;
    }

    public static float height(float scale) {
        return GLYPH_H * scale;
    }

    private static void render(ShapeBatch b, String text, float x, float y, float s, E2Color c, float align) {
        int start = 0;
        float lineY = y;
        while (start <= text.length()) {
            int end = lineEnd(text, start);
            // A whole-pixel offset keeps aligned text on the virtual pixel grid.
            float lineX = x - Math.round(lineWidth(end - start, s) * align);
            for (int i = start; i < end; i++) {
                drawGlyph(b, glyph(text.charAt(i)), lineX + (i - start) * ADVANCE * s, lineY, s, c);
            }
            lineY += LINE_HEIGHT * s;
            start = end + 1;
        }
    }

    private static void drawGlyph(ShapeBatch b, byte[] runs, float x, float y, float s, E2Color c) {
        if (runs == null) return;
        for (int i = 0; i < runs.length; i += RUN_SIZE) {
            b.rect(x + runs[i + RUN_COL] * s, y + runs[i + RUN_ROW] * s, runs[i + RUN_LEN] * s, s, c);
        }
    }

    private static byte[] glyph(char c) {
        return c < RUNS.length ? RUNS[c] : null;
    }

    private static int lineEnd(String text, int start) {
        int end = text.indexOf('\n', start);
        return end < 0 ? text.length() : end;
    }

    private static float lineWidth(int chars, float scale) {
        return chars == 0 ? 0 : (chars * ADVANCE - 1) * scale;
    }

    private static void define(char c, String... rows) {
        if (rows.length != GLYPH_H) throw new IllegalArgumentException("Bad glyph height: " + c);
        byte[] runs = new byte[GLYPH_W * GLYPH_H * RUN_SIZE];
        int n = 0;
        for (int row = 0; row < GLYPH_H; row++) {
            String line = rows[row];
            int col = 0;
            while (col < line.length()) {
                if (line.charAt(col) != '#') {
                    col++;
                    continue;
                }
                int start = col;
                while (col < line.length() && line.charAt(col) == '#') col++;
                runs[n + RUN_ROW] = (byte) row;
                runs[n + RUN_COL] = (byte) start;
                runs[n + RUN_LEN] = (byte) (col - start);
                n += RUN_SIZE;
            }
        }
        RUNS[c] = Arrays.copyOf(runs, n);
    }

    static {
        define(' ', ".....", ".....", ".....", ".....", ".....", ".....", ".....");

        define('A', ".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        define('B', "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####.");
        define('C', ".###.", "#...#", "#....", "#....", "#....", "#...#", ".###.");
        define('D', "####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####.");
        define('E', "#####", "#....", "#....", "####.", "#....", "#....", "#####");
        define('F', "#####", "#....", "#....", "####.", "#....", "#....", "#....");
        define('G', ".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".####");
        define('H', "#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        define('I', ".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###.");
        define('J', "..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##..");
        define('K', "#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#");
        define('L', "#....", "#....", "#....", "#....", "#....", "#....", "#####");
        define('M', "#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#");
        define('N', "#...#", "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#");
        define('O', ".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        define('P', "####.", "#...#", "#...#", "####.", "#....", "#....", "#....");
        define('Q', ".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#");
        define('R', "####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#");
        define('S', ".####", "#....", "#....", ".###.", "....#", "....#", "####.");
        define('T', "#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#..");
        define('U', "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        define('V', "#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#..");
        define('W', "#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#.");
        define('X', "#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#");
        define('Y', "#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..");
        define('Z', "#####", "....#", "...#.", "..#..", ".#...", "#....", "#####");

        define('0', ".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###.");
        define('1', "..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###.");
        define('2', ".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####");
        define('3', "#####", "...#.", "..#..", "...#.", "....#", "#...#", ".###.");
        define('4', "...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#.");
        define('5', "#####", "#....", "####.", "....#", "....#", "#...#", ".###.");
        define('6', "..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###.");
        define('7', "#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#...");
        define('8', ".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###.");
        define('9', ".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##..");

        define('.', ".....", ".....", ".....", ".....", ".....", ".##..", ".##..");
        define(',', ".....", ".....", ".....", ".....", ".##..", "..#..", ".#...");
        define(':', ".....", ".##..", ".##..", ".....", ".##..", ".##..", ".....");
        define(';', ".....", ".##..", ".##..", ".....", ".##..", "..#..", ".#...");
        define('!', "..#..", "..#..", "..#..", "..#..", "..#..", ".....", "..#..");
        define('?', ".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#..");
        define('-', ".....", ".....", ".....", "#####", ".....", ".....", ".....");
        define('+', ".....", "..#..", "..#..", "#####", "..#..", "..#..", ".....");
        define('/', ".....", "....#", "...#.", "..#..", ".#...", "#....", ".....");
        define('\'', "..#..", "..#..", ".#...", ".....", ".....", ".....", ".....");
        define('"', ".#.#.", ".#.#.", ".#.#.", ".....", ".....", ".....", ".....");
        define('(', "...#.", "..#..", ".#...", ".#...", ".#...", "..#..", "...#.");
        define(')', ".#...", "..#..", "...#.", "...#.", "...#.", "..#..", ".#...");
        define('%', "##...", "##..#", "...#.", "..#..", ".#...", "#..##", "...##");
        define('<', "...#.", "..#..", ".#...", "#....", ".#...", "..#..", "...#.");
        define('>', ".#...", "..#..", "...#.", "....#", "...#.", "..#..", ".#...");
        define('=', ".....", ".....", "#####", ".....", "#####", ".....", ".....");
        define('*', ".....", "..#..", "#.#.#", ".###.", "#.#.#", "..#..", ".....");
        define('#', ".#.#.", ".#.#.", "#####", ".#.#.", "#####", ".#.#.", ".#.#.");
        define('_', ".....", ".....", ".....", ".....", ".....", ".....", "#####");
        define('[', ".###.", ".#...", ".#...", ".#...", ".#...", ".#...", ".###.");
        define(']', ".###.", "...#.", "...#.", "...#.", "...#.", "...#.", ".###.");

        for (char c = 'A'; c <= 'Z'; c++) RUNS[Character.toLowerCase(c)] = RUNS[c];
    }
}
