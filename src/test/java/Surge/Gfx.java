package Surge;

record Gfx(Sprites sprites, Layers layers, Fx fx) {

	void shadow(float x, float y, float width) {
		Atlas.Sprite s = sprites.shadow;
		s.drawSized(layers.ground, 0, x, y, width, Math.max(3, width * 0.38f), 0, sprites.white(1));
	}
}
