[23.12.2026 20:42] BNT в ответ BNT:
> ‎⁨fullbright = !fullbright;                 MinecraftClient mc =...
package com.pups.visual;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class PupsVisualClient implements ClientModInitializer {

    private static KeyBinding menuKey;
    private static boolean fullbright = false;

    @Override
    public void onInitializeClient() {
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.pupsvisual.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.pupsvisual"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new MiniMenu());
            }
            if (fullbright) {
                client.options.getGamma().setValue(16.0);
            }
        });

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            int y = 4;
            ctx.drawText(mc.textRenderer, "FPS: " + mc.getCurrentFps(), 4, y, 0xFF55FFFF, true);
            y += 12;
            ctx.drawText(mc.textRenderer, "Time: " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")), 4, y, 0xFFFFFFFF, true);
            y += 12;
            if (mc.player != null) {
                ctx.drawText(mc.textRenderer, String.format(Locale.ROOT, "XYZ: %.1f %.1f %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ()), 4, y, 0xFFFFFFFF, true);
            }
        });
    }

    public static class MiniMenu extends Screen {
        private int x, y, w = 170, rowH = 20, titleH = 22;
        private boolean dragging;
        private int dragX, dragY;

        public MiniMenu() { super(Text.literal("Pups Menu")); }

        @Override
        protected void init() {
            x = this.width - w - 8;
            y = 8;
        }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            int h = titleH + 8 + 2 * (rowH + 2);
            ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
            ctx.fill(x, y, x + w, y + h, 0xEE15151A);
            ctx.fill(x, y, x + w, y + titleH, 0xFF23232A);
            ctx.drawText(this.textRenderer, "Pups Visual", x + 8, y + 7, 0xFF5AA0FF, true);

            int ry = y + titleH + 6;
            ctx.fill(x + 6, ry, x + w - 6, ry + rowH, 0xFF1E1E24);
            ctx.drawText(this.textRenderer, "HUD: ON", x + 12, ry + 6, 0xFFDDDDDD, true);
            ry += rowH + 2;

            ctx.fill(x + 6, ry, x + w - 6, ry + rowH, 0xFF1E1E24);
            ctx.drawText(this.textRenderer, "Fullbright: " + (fullbright ? "ON" : "OFF"), x + 12, ry + 6, 0xFFDDDDDD, true);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (mx >= x && mx <= x + w && my >= y && my <= y + titleH) {
                dragging = true;
                dragX = (int) mx - x;
                dragY = (int) my - y;
                return true;
            }
            int ry = y + titleH + 6;
            if (mx >= x + 6 && mx <= x + w - 6 && my >= ry && my <= ry + rowH) {
                return true;
            }
            ry += rowH + 2;
            if (mx >= x + 6 && mx <= x + w - 6 && my >= ry && my <= ry + rowH) {
[23.12.2026 20:42] BNT в ответ BNT:
> ‎⁨fullbright = !fullbright;                 MinecraftClient mc =...
fullbright = !fullbright;
                MinecraftClient mc = MinecraftClient.getInstance();
                mc.options.getGamma().setValue(fullbright ? 16.0 : 1.0);
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
            if (dragging) {
                x = (int) mx - dragX;
                y = (int) my - dragY;
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            dragging = false;
            return true;
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
