package Surge;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import nl.klimdanick.E2.Core.Rendering.Batch;

// The renderer ends batches in priority order, so a batch that draws nothing but changes GL state
// switches the blend mode for every batch that flushes after it.
final class BlendMode extends Batch {
	private final boolean additive;

	BlendMode(int priority, boolean additive) {
		this.priority = priority;
		this.additive = additive;
	}

	@Override
	protected void begin() {}

	@Override
	protected void end() {
		// Alpha is accumulated separately so the off-screen framebuffer stays opaque when it is drawn to the window.
		if (additive) {
			GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE);
		} else {
			GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
		}
	}

	@Override
	protected void flush() {}

	@Override
	protected void init() {}
}
