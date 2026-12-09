package Surge;

import static org.lwjgl.glfw.GLFW.*;

import nl.klimdanick.E2.Core.Input.Input;

record Controls(float moveX, float moveY, Element select, int cycle, boolean ability, boolean surge) {

	static final Controls NONE = new Controls(0, 0, null, 0, false, false);

	static void bindKeys() {
		Input.bind("up", GLFW_KEY_W, GLFW_KEY_UP);
		Input.bind("down", GLFW_KEY_S, GLFW_KEY_DOWN);
		Input.bind("left", GLFW_KEY_A, GLFW_KEY_LEFT);
		Input.bind("right", GLFW_KEY_D, GLFW_KEY_RIGHT);
		Input.bind(Element.FIRE.action(), GLFW_KEY_1);
		Input.bind(Element.WATER.action(), GLFW_KEY_2);
		Input.bind(Element.EARTH.action(), GLFW_KEY_3);
		Input.bind(Element.AIR.action(), GLFW_KEY_4);
		Input.bind("next", GLFW_KEY_E);
		Input.bind("previous", GLFW_KEY_Q);
		Input.bind("ability", GLFW_KEY_SPACE, GLFW_KEY_J);
		Input.bind("surge", GLFW_KEY_LEFT_SHIFT, GLFW_KEY_RIGHT_SHIFT, GLFW_KEY_F);
		Input.bind("start", GLFW_KEY_ENTER, GLFW_KEY_KP_ENTER);
		Input.bind("back", GLFW_KEY_ESCAPE);
		Input.bind("pause", GLFW_KEY_P);
		Input.bind("menu", GLFW_KEY_M);
		Input.bind("debug", GLFW_KEY_F3);
	}

	static Controls read() {
		float x = axis("right", "left");
		float y = axis("down", "up");
		float length = (float) Math.hypot(x, y);
		if (length > 0) {
			x /= length;
			y /= length;
		}
		int cycle = Input.pressed("next") ? 1 : Input.pressed("previous") ? -1 : 0;
		return new Controls(x, y, selected(), cycle, Input.pressed("ability"), Input.pressed("surge"));
	}

	private static float axis(String positive, String negative) {
		return (Input.get(positive) ? 1 : 0) - (Input.get(negative) ? 1 : 0);
	}

	private static Element selected() {
		for (Element e : Element.values()) {
			if (Input.pressed(e.action())) return e;
		}
		return null;
	}
}
