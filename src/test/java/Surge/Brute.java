package Surge;

final class Brute extends Enemy {

	Brute(float x, float y, Element element, float pace, float phase) {
		super(x, y, 10, 6f, 2.4f, element, 3, pace, phase);
	}

	@Override
	void behave(World world, float h) {
		Player player = world.player;
		if (!player.dead) seek(player.x(), player.y(), force() * 0.5f, 0.15f);
	}

	@Override
	int score() {
		return 200;
	}

	@Override
	int frame(float time) {
		return (int) (time * 5 + phase);
	}

	@Override
	Atlas.Sprite sprite(Sprites sprites) {
		return sprites.brute[element.ordinal()];
	}
}
