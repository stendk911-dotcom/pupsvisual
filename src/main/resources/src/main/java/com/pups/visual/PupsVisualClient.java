[23.12.2026 18:58] BNT: package com.pups.visual;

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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PupsVisualClient implements ClientModInitializer {

    public static final List<Module> MODULES = new ArrayList<>();
    private static KeyBinding clickGuiKey;
    private static KeyBinding miniMenuKey;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static class Module {
        public final String name;
        public final int key;
        public boolean enabled;
        public Module(String name, int key) {
            this.name = name;
            this.key = key;
        }
    }

    @Override
    public void onInitializeClient() {
        MODULES.add(new Module("HUD", GLFW.GLFW_KEY_F6));
        MODULES.add(new Module("Fullbright", GLFW.GLFW_KEY_F7));
        MODULES.add(new Module("FastEXP", GLFW.GLFW_KEY_F8));
        MODULES.add(new Module("SwingAnim", GLFW.GLFW_KEY_F9));
        MODULES.add(new Module("Sky", GLFW.GLFW_KEY_F10));

        clickGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.pupsvisual.clickgui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_1, "category.pupsvisual"
        ));
        miniMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.pupsvisual.minimenu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.pupsvisual"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (clickGuiKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new PupsScreen());
            }
            while (miniMenuKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new MiniMenu());
            }
            long handle = client.getWindow().getHandle();
            for (Module m : MODULES) {
                if (m.key != -1 && InputUtil.isKeyPressed(handle, m.key)) {
                    if (!m.enabled) {
                        m.enabled = true;
                        onModule(m);
                    }
                }
            }
            if (client.currentScreen == null) {
                for (Module m : MODULES) {
                    if (m.key != -1 && !InputUtil.isKeyPressed(handle, m.key)) {
                        // keep state
                    }
                }
            }
        });

        HudRenderCallback.EVENT.register((ctx, tickCounter) -> {
            Module hud = find("HUD");
            if (hud == null || !hud.enabled) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            int y = 4;
            ctx.drawText(mc.textRenderer, "FPS: " + mc.getCurrentFps(), 4, y, 0xFF55FFFF, true); y += 12;
            ctx.drawText(mc.textRenderer, "Time: " + LocalTime.now().format(TIME_FMT), 4, y, 0xFFFFFFFF, true); y += 12;
            if (mc.player != null) {
                ctx.drawText(mc.textRenderer, String.format(Locale.ROOT, "XYZ: %.1f %.1f %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ()), 4, y, 0xFFFFFFFF, true);
            }
        });
    }

    public static Module find(String name) {
        for (Module m : MODULES) if (m.name.equals(name)) return m;
        return null;
    }

    public static void toggle(Module m) {
        m.enabled = !m.enabled;
        onModule(m);
    }
[23.12.2026 18:58] BNT: private static void onModule(Module m) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (m.name.equals("Fullbright")) {
            mc.options.getGamma().setValue(m.enabled ? 16.0 : 1.0);
        }
    }

    // ================= MINI MENU =================
    public static class MiniMenu extends Screen {
        private int x, y, w = 170, rowH = 20, titleH = 22;
        private boolean dragging;
        private int dragX, dragY;

        public MiniMenu() { super(Text.literal("Pups Mini Menu")); }

        @Override
        protected void init() {
            x = this.width - w - 8;
            y = 8;
        }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            int h = titleH + 8 + MODULES.size() * (rowH + 2);
            ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
            ctx.fill(x, y, x + w, y + h, 0xEE15151A);
            ctx.fill(x, y, x + w, y + titleH, 0xFF23232A);
            ctx.drawText(this.textRenderer, "Pups Visual", x + 8, y + 7, 0xFF5AA0FF, true);

            int ry = y + titleH + 6;
            for (Module m : MODULES) {
                boolean hover = mouseX >= x + 6 && mouseX <= x + w - 6 && mouseY >= ry && mouseY <= ry + rowH;
                ctx.fill(x + 6, ry, x + w - 6, ry + rowH, hover ? 0xFF2A2A34 : 0xFF1E1E24);
                ctx.drawText(this.textRenderer, m.name, x + 12, ry + 6, m.enabled ? 0xFFDDDDDD : 0xFF888888, true);
                int tx = x + w - 28;
                ctx.fill(tx, ry + 6, tx + 18, ry + 14, m.enabled ? 0xFF46A05A : 0xFF464650);
                ry += rowH + 2;
            }
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (mx >= x && mx <= x + w && my >= y && my <= y + titleH) {
                dragging = true; dragX = (int) mx - x; dragY = (int) my - y; return true;
            }
            int ry = y + titleH + 6;
            for (Module m : MODULES) {
                if (mx >= x + 6 && mx <= x + w - 6 && my >= ry && my <= ry + rowH) {
                    toggle(m); return true;
                }
                ry += rowH + 2;
            }
            return false;
        }

        @Override
        public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
            if (dragging) { x = (int) mx - dragX; y = (int) my - dragY; return true; }
            return false;
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            dragging = false; return true;
        }

        @Override
        public boolean shouldPause() { return false; }
    }

    // ================= CLICK GUI =================
    public static class PupsScreen extends Screen {
        private int x, y, w = 220, h = 180, rowH = 24;
        private boolean dragging;
        private int dragX, dragY;

        public PupsScreen() { super(Text.literal("Pups Visual")); }

        @Override
        protected void init() {
            x = (this.width - w) / 2;
            y = (this.height - h) / 2;
        }

        @Override
        public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
            ctx.fill(0, 0, this.width, this.height, 0x80000000);
            ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
            ctx.fill(x, y, x + w, y + h, 0xFF19191E);
            ctx.fill(x, y, x + w, y + 26, 0xFF23232A);
            ctx.drawText(this.textRenderer, "Pups Visual", x + 10, y + 9, 0xFF5AA0FF, true);

            int ry = y + 34;
            for (Module m : MODULES) {
                boolean hover = mouseX >= x + 8 && mouseX <= x + w - 8 && mouseY >= ry && mouseY <= ry + rowH;
                ctx.fill(x + 8, ry, x + w - 8, ry + rowH, hover ? 0xFF2A2A34 : 0xFF23232A);
[23.12.2026 18:58] BNT: ctx.drawText(this.textRenderer, m.name, x + 16, ry + 8, 0xFFDDDDDD, true);
                ctx.drawText(this.textRenderer, m.enabled ? "ON" : "OFF", x + w - 44, ry + 8,
                    m.enabled ? 0xFF46A05A : 0xFF888888, true);
                ry += rowH + 4;
            }
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (mx >= x && mx <= x + w && my >= y && my <= y + 26) {
                dragging = true; dragX = (int) mx - x; dragY = (int) my - y; return true;
            }
            int ry = y + 34;
            for (Module m : MODULES) {
                if (mx >= x + 8 && mx <= x + w - 8 && my >= ry && my <= ry + rowH) {
                    toggle(m); return true;
                }
                ry += rowH + 4;
            }
            return false;
        }

        @Override
        public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
            if (dragging) { x = (int) mx - dragX; y = (int) my - dragY; return true; }
            return false;
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            dragging = false; return true;
        }

        @Override
        public boolean shouldPause() { return false; }
    }
}
