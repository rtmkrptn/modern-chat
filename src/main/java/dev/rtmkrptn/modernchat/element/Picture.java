package dev.rtmkrptn.modernchat.element;

import net.minecraft.resources.Identifier;

/**
 * A picture's pixels as a design system draws them: where its current frame sits in its
 * texture, in texture pixels.
 */
public record Picture(Identifier texture, float u, float v, int width, int height, int textureWidth, int textureHeight) {
}
