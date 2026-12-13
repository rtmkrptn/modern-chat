package dev.rtmkrptn.modernchat.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import com.mojang.blaze3d.platform.NativeImage;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * The places where Minecraft 26.1, 26.2, 26.3 and 26.4 differ, behind one set of names, so the rest
 * of the mod is written once. The //#if blocks are switched per game version at build time (see
 * PreprocessSources in build.gradle); the live branch is the one for the default version.
 */
public final class Mc {
    private Mc() {}

    // ---- screen and chat: 26.1 keeps them on Minecraft and Gui; 26.2 moved the screen to Gui and the chat to Hud

    public static @Nullable Screen screen() {
        //#if MC>=26.2
        return Minecraft.getInstance().gui.screen();
        //#else
        //$$ return Minecraft.getInstance().screen;
        //#endif
    }

    public static void setScreen(@Nullable Screen screen) {
        //#if MC>=26.2
        Minecraft.getInstance().gui.setScreen(screen);
        //#else
        //$$ Minecraft.getInstance().setScreen(screen);
        //#endif
    }

    public static @Nullable Overlay overlay() {
        //#if MC>=26.2
        return Minecraft.getInstance().gui.overlay();
        //#else
        //$$ return Minecraft.getInstance().getOverlay();
        //#endif
    }

    public static ChatComponent chat() {
        //#if MC>=26.2
        return Minecraft.getInstance().gui.hud.getChat();
        //#else
        //$$ return Minecraft.getInstance().gui.getChat();
        //#endif
    }

    public static int guiTicks() {
        //#if MC>=26.2
        return Minecraft.getInstance().gui.hud.getGuiTicks();
        //#else
        //$$ return Minecraft.getInstance().gui.getGuiTicks();
        //#endif
    }

    public static EntityType<Player> playerType() {
        //#if MC>=26.2
        return net.minecraft.world.entity.EntityTypes.PLAYER;
        //#else
        //$$ return EntityType.PLAYER;
        //#endif
    }

    /** A full-width row with one widget in an options list. */
    public static void addWide(OptionsList list, AbstractWidget widget) {
        //#if MC>=26.2
        list.addBig(widget);
        //#else
        //$$ list.addSmall(java.util.List.of(widget)); // 26.1 has no addBig for a widget
        //#endif
    }

    // ---- keys: 26.3 renamed the keyboard key type and reads keys without the window

    /** The keyboard key with GLFW code {@code key}. */
    public static com.mojang.blaze3d.platform.InputConstants.Key keyboardKey(int key) {
        //#if MC>=26.3
        return com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(key);
        //#else
        //$$ return com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(key);
        //#endif
    }

    /** Whether the keyboard key with GLFW code {@code key} is held down now. */
    public static boolean isKeyDown(int key) {
        //#if MC>=26.3
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(key);
        //#else
        //$$ return com.mojang.blaze3d.platform.InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key);
        //#endif
    }

    // ---- drawing: the textured pipeline's type changed in 26.3 and again in 26.4

    /** The pipeline for drawing a texture in the GUI, as {@code GuiGraphicsExtractor.blit} takes it. */
    //#if MC>=26.4
    //$$ public static final net.minecraft.client.gui.GuiPipeline GUI_TEXTURED = net.minecraft.client.gui.GuiPipeline.TEXTURED;
    //#elseif MC>=26.3
    public static final com.mojang.renderpearl.api.pipeline.RenderPipeline GUI_TEXTURED = net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
    //#else
    //$$ public static final com.mojang.blaze3d.pipeline.RenderPipeline GUI_TEXTURED = net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
    //#endif

    /**
     * Uploads an image as a texture under the given id; the image is not used by the caller after
     * this. Before 26.4 a DynamicTexture owns it; 26.4 has no DynamicTexture, so the pixels go to the
     * GPU here and the image is closed, as DynamicTexture would have done on release.
     */
    public static void registerImage(Identifier id, Supplier<String> label, NativeImage image) {
        //#if MC>=26.4
        //$$ try {
        //$$     Minecraft.getInstance().getTextureManager().registerProvider(id,
        //$$             new net.minecraft.client.renderer.texture.ExternalTextureProvider(
        //$$                     net.minecraft.client.renderer.texture.TextureResources.from2dImage(label, image)));
        //$$ } finally {
        //$$     image.close();
        //$$ }
        //#else
        Minecraft.getInstance().getTextureManager().register(id, new net.minecraft.client.renderer.texture.DynamicTexture(label, image));
        //#endif
    }

    /** Draws a widget that is not in a screen's widget list (the popups' search boxes). */
    public static void extractWidget(AbstractWidget widget, GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        //#if MC>=26.4
        //$$ widget.extractRenderState(g); // 26.4 reads the mouse and the tick from g
        //#else
        widget.extractRenderState(g, mouseX, mouseY, partialTick);
        //#endif
    }

    public static void setVisible(AbstractWidget widget, boolean visible) {
        //#if MC>=26.4
        //$$ widget.setVisible(visible);
        //#else
        widget.visible = visible;
        //#endif
    }

    // ---- text and input

    /** Walks styled text from a starting style, stopping at the first result. */
    public static <T> Optional<T> visit(FormattedText text, FormattedText.StyledContentConsumer<T> consumer, Style style) {
        //#if MC>=26.4
        //$$ return text.visitUnbounded(consumer, style);
        //#else
        return text.visit(consumer, style);
        //#endif
    }

    /** A key press as a screen receives it (not a repeat). */
    public static KeyEvent keyEvent(int key, int scancode, int modifiers) {
        //#if MC>=26.4
        //$$ return new KeyEvent(key, scancode, modifiers, false);
        //#else
        return new KeyEvent(key, scancode, modifiers);
        //#endif
    }
}
