package com.pups.visual;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class PupsVisualClient implements ClientModInitializer {

    private static KeyMapping menuKey;
    private static boolean fullbright = false;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("pupsvisual", "main")
        );

        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pupsvisual.menu",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            category
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new MiniMenu());
                }
            }
            if (fullbright && client.options != null) {
                client.options.gamma().set(16.0);
            }
        });

        HudRenderCallback.EVENT.register((graphics, tickCounter) -> {
            Minecraft mc = Minecraft.getInstance();
            int y = 4;
            graphics.drawString(mc.font, "FPS: " + mc.getFps(), 4, y, 0xFF55FFFF, true);
            y += 12;
            graphics.drawString(mc.font, "Time: " + LocalTime.now().format(TIME_FMT), 4, y, 0xFFFFFFFF, true);
            y += 12;
            if (mc.player != null) {
                graphics.drawString(mc.font, String.format(Locale.ROOT, "XYZ: %.1f %.1f %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ()), 4, y, 0xFFFFFFFF, true);
            }
        });
    }

    public static class MiniMenu extends Screen {
        private int x, y, w = 170, rowH = 20, titleH = 22;
        private boolean dragging;
        private double dragX, dragY;

        public MiniMenu() {
            super(Component.literal("Pups Menu"));
        }

        @Override
        protected void init() {
            x = this.width - w - 8;
            y = 8;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
           int h = titleH + 8 + 2 + (rowH + 2) * 2;
            graphics.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
            graphics.fill(x, y, x + w, y + h, 0xEE15151A);
            graphics.fill(x, y, x + w, y + titleH, 0xFF23232A);
            graphics.drawString(this.font, "Pups Visual", x + 8, y + 7, 0xFF5AA0FF, true);

            int ry = y + titleH + 6;
            graphics.fill(x + 6, ry, x + w - 6, ry + rowH, 0xFF1E1E24);
            graphics.drawString(this.font, "HUD: ON", x + 12, ry + 6, 0xFFDDDDDD, true);
            ry += rowH + 2;

            graphics.fill(x + 6, ry, x + w - 6, ry + rowH, 0xFF1E1E24);
            graphics.drawString(this.font, "Fullbright: " + (fullbright ? "ON" : "OFF"), x + 12, ry + 6, 0xFFDDDDDD, true);
        }

        @Override
        public boolean mouseClicked(Click click, boolean doubled) {
            double mx = click.x();
            double my = click.y();

            if (mx >= x && mx <= x + w && my >= y && my <= y + titleH) {
                dragging = true;
                dragX = mx - x;
                dragY = my - y;
                return true;
            }
        int ry = y + titleH + 6;
            if (mx >= x + 6 && mx <= x + w - 6 && my >= ry && my <= ry + rowH) {
                return true;
            }

            ry += rowH + 2;
            if (mx >= x + 6 && mx <= x + w - 6 && my >= ry && my <= ry + rowH) {
                fullbright = !fullbright;
                Minecraft mc = Minecraft.getInstance();
                if (mc.options != null) {
                    mc.options.gamma().set(fullbright ? 16.0 : 1.0);
                }
                return true;
            }

            return false;
        }

        @Override
        public boolean mouseDragged(Click click, double offsetX, double offsetY) {
            if (dragging) {
                x = (int) (click.x() - dragX);
                y = (int) (click.y() - dragY);
                return true;
            }
            return false;
        }

        @Override
        public boolean mouseReleased(Click click) {
            dragging = false;
            return true;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
