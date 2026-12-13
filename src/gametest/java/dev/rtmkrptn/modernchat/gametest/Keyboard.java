package dev.rtmkrptn.modernchat.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

import java.lang.reflect.Method;

/**
 * Sends key and character events through the game's keyboard handler, as a real keyboard does.
 * Before 26.3 those handlers are private, so they are reached by reflection.
 */
final class Keyboard {
    private Keyboard() {
    }

    static void key(Minecraft mc, int action, KeyEvent event) {
        call(mc, "keyPress", new Class<?>[] {long.class, int.class, KeyEvent.class}, mc.getWindow().handle(), action, event);
    }

    static void chr(Minecraft mc, int codepoint) {
        call(mc, "charTyped", new Class<?>[] {long.class, CharacterEvent.class}, mc.getWindow().handle(), new CharacterEvent(codepoint));
    }

    private static void call(Minecraft mc, String name, Class<?>[] types, Object... args) {
        try {
            Method method = net.minecraft.client.KeyboardHandler.class.getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(mc.keyboardHandler, args);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
