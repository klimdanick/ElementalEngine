package Surge;

import nl.klimdanick.E2.Utils.E2Color;

final class Shifter extends Wisp {
	static final float PERIOD = 3.4f;
	static final float WARNING = 0.8f;

	private float clock;

	Shifter(float x, float y, Element element, float pace, float phase) {
		super(x, y, element, false, pace, phase);
		clock = phase % 1;
	}

	@Override
	void behave(World world, float h) {
		clock += h;
		if (clock >= PERIOD) {
			clock -= PERIOD;
			element = element.next();
			world.fx.elementSwitch(element, x(), y());
		}
		super.behave(world, h);
	}

	boolean warning() {
		return clock > PERIOD - WARNING;
	}

	@Override
	int score() {
		return 90;
	}

	@Override
	Atlas.Sprite sprite(Sprites sprites) {
		return sprites.shifter;
	}

	@Override
	E2Color bodyTint(Sprites s) {
		if (!warning()) return s.tint(element.color, 1);
		float blink = ((int) (clock * 12)) % 2;
		E2Color next = element.next().color;
		return s.tint(
				Palette.lerp(element.color.r, next.r, blink),
				Palette.lerp(element.color.g, next.g, blink),
				Palette.lerp(element.color.b, next.b, blink), 1);
	}
}
