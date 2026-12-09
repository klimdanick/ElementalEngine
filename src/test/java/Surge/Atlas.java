package Surge;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import nl.klimdanick.E2.Core.Rendering.SpriteBatch;
import nl.klimdanick.E2.Core.Rendering.Texture;
import nl.klimdanick.E2.Core.Rendering.TextureRegion;
import nl.klimdanick.E2.Utils.E2Color;

final class Atlas {
	static final String IMAGE = "src/test/resources/surge/atlas.png";
	static final String MANIFEST = "src/test/resources/surge/atlas.txt";

	static final class Sprite {
		final String name;
		final int width, height;
		private final TextureRegion[] frames;

		private Sprite(String name, int width, int height, TextureRegion[] frames) {
			this.name = name;
			this.width = width;
			this.height = height;
			this.frames = frames;
		}

		int frameCount() {
			return frames.length;
		}

		TextureRegion frame(int index) {
			return frames[Math.floorMod(index, frames.length)];
		}

		int frameAt(float time, float framesPerSecond) {
			return (int) Math.floor(time * framesPerSecond);
		}

		void draw(SpriteBatch batch, int frame, float centerX, float centerY, E2Color tint) {
			drawSized(batch, frame, centerX, centerY, width, height, 0, tint);
		}

		void draw(SpriteBatch batch, int frame, float centerX, float centerY, float scale, float degrees, E2Color tint) {
			drawSized(batch, frame, centerX, centerY, width * scale, height * scale, degrees, tint);
		}

		void drawSized(SpriteBatch batch, int frame, float cx, float cy, float w, float h, float degrees, E2Color tint) {
			batch.draw(frame(frame), cx, cy, w, h, w / 2, h / 2, degrees, 1, 1, tint);
		}

		void drawMirrored(SpriteBatch batch, int frame, float centerX, float centerY, E2Color tint) {
			batch.draw(frame(frame), centerX, centerY, width, height, -width / 2f, height / 2f, 0, -1, 1, tint);
		}
	}

	private final Map<String, Sprite> sprites = new HashMap<>();

	private Atlas(Texture texture, List<String> manifest) {
		int atlasWidth = 0, atlasHeight = 0;
		for (String raw : manifest) {
			String line = raw.strip();
			if (line.isEmpty() || line.startsWith("#")) continue;
			String[] p = line.split("\\s+");
			if (p[0].equals("size")) {
				atlasWidth = Integer.parseInt(p[1]);
				atlasHeight = Integer.parseInt(p[2]);
				continue;
			}
			if (atlasWidth == 0) throw new IllegalStateException(MANIFEST + " must start with a size line");
			int x = Integer.parseInt(p[1]), y = Integer.parseInt(p[2]);
			int w = Integer.parseInt(p[3]), h = Integer.parseInt(p[4]);
			int count = Integer.parseInt(p[5]);
			TextureRegion[] frames = new TextureRegion[count];
			for (int i = 0; i < count; i++) {
				frames[i] = region(texture, x + i * w, y, w, h, atlasWidth, atlasHeight);
			}
			sprites.put(p[0], new Sprite(p[0], w, h, frames));
		}
	}

	// The engine loads textures flipped vertically, so v is measured from the image's bottom edge.
	private static TextureRegion region(Texture texture, int x, int y, int w, int h, int atlasW, int atlasH) {
		float u0 = (float) x / atlasW, u1 = (float) (x + w) / atlasW;
		float vBottom = (float) (atlasH - y - h) / atlasH, vTop = (float) (atlasH - y) / atlasH;
		return new TextureRegion(texture, u0, vBottom, u1, vTop);
	}

	static Atlas load() {
		try {
			return new Atlas(new Texture(IMAGE), Files.readAllLines(Path.of(MANIFEST)));
		} catch (IOException e) {
			throw new IllegalStateException("Cannot read " + MANIFEST + " (run from the repository root)", e);
		}
	}

	Sprite get(String name) {
		Sprite sprite = sprites.get(name);
		if (sprite == null) throw new IllegalArgumentException("No sprite '" + name + "' in " + MANIFEST);
		return sprite;
	}

	Sprite get(String prefix, Element element) {
		return get(prefix + "_" + element.action());
	}

	boolean has(String name) {
		return sprites.containsKey(name);
	}
}
