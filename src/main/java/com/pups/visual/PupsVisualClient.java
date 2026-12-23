package com.pups.visual;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class PupsVisualClient implements ClientModInitializer {

    public static double gammaValue = 100.0;
    public static double espRange = 60.0;
    public static double fastExpRadius = 8.0;
    public static int zoomFov = 35;

    private static KeyMapping clickGuiKey;
    private static KeyMapping miniMenuKey;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    public enum Mod {
        HUD("HUD Info", true),
        WATERMARK("Watermark", true),
        ARRAYLIST("ArrayList", true),
        FULLBRIGHT("Fullbright", false),
        FASTEXP("FastEXP", false),
        ESP("Player ESP", false),
        TRACERS("Tracers", false),
        RADAR("Radar", false),
        TARGETHUD("Target HUD", false),
        ARMORHUD("Armor HUD", false),
        NETHER("Nether Coords", true),
        CROSSHAIR("Custom Crosshair", true),
        SWING("Swing Anim", true),
        STATUSHUD("Status HUD", false),
        WORLDTIME("World Time", false),
        NOHURTCAM("No HurtCam", false),
        AUTOSPRINT("Auto Sprint", false),
        ZOOM("Zoom FOV", false);

        public final String name;
        public boolean enabled;

        Mod(String name, boolean on) {
            this.name = name;
            this.enabled = on;
        }
    }

    public static boolean both(boolean a, boolean b) {
        if (!a) return false;
        return b;
    }

    public static boolean either(boolean a, boolean b) {
        if (a) return true;
        return b;
    }

    private static KeyMapping registerKey(String name, KeyMapping.Category cat) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pupsvisual." + name,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            cat
        ));
    }

    @Override
    public void onInitializeClient() {
        KeyMapping.Category cat = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("pupsvisual", "main")
        );

        clickGuiKey = registerKey("clickgui", cat);
        miniMenuKey = registerKey("minimenu", cat);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (clickGuiKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new ClickGui());
                }
            }
            while (miniMenuKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(new MiniMenu());
                }
            }

            if (client.player == null) return;
            if (client.level == null) return;

            if (Mod.FULLBRIGHT.enabled) {
                if (client.options != null) {
                    client.options.gamma().set(gammaValue);
                }
             }
            if (Mod.ZOOM.enabled) {
                if (client.options != null) {
                    client.options.fov().set(Integer.valueOf(zoomFov));
                }
            }
            if (Mod.NOHURTCAM.enabled) {
                client.player.hurtTime = 0;
            }
            if (Mod.AUTOSPRINT.enabled) {
                Vec3 mv = client.player.getDeltaMovement();
                double speed = Math.hypot(mv.x, mv.z);
                if (speed > 0.01) {
                    if (!client.player.isUsingItem()) {
                        if (client.player.getFoodData().getFoodLevel() > 6) {
                            client.player.setSprinting(true);
                        }
                    }
                }
            }
            if (Mod.FASTEXP.enabled) {
                pullOrbs(client.level, client.player, fastExpRadius);
                var server = client.getSingleplayerServer();
                if (server != null) {
                    var sp = server.getPlayerList().getPlayer(client.player.getUUID());
                    if (sp != null) {
                        pullOrbs(sp.serverLevel(), sp, fastExpRadius);
                    }
                }
            }
        });

        HudRenderCallback.EVENT.register((g, tickCounter) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            if (mc.level == null) return;

            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();

            if (Mod.WATERMARK.enabled) {
                String wm = "Pups Visual v2.0";
                int tw = mc.font.width(wm);
                g.fill(4, 4, 18 + tw, 20, 0xCC15151A);
                g.fill(4, 4, 6, 20, 0xFF5AA0FF);
                g.drawString(mc.font, wm, 10, 8, 0xFFFFFFFF, true);
            }

            if (Mod.ARRAYLIST.enabled) {
                int ay = 4;
                Mod[] all = Mod.values();
                for (int i = 0; i < all.length; i++) {
                    Mod m = all[i];
                    if (m.enabled) {
                        if (m != Mod.ARRAYLIST) {
                            if (m != Mod.WATERMARK) {
                                int tw = mc.font.width(m.name);
                                g.fill(w - tw - 10, ay, w - 4, ay + 11, 0xAA15151A);
                                g.fill(w - 5, ay, w - 4, ay + 11, 0xFF5AA0FF);
                                g.drawString(mc.font, m.name, w - tw - 8, ay + 2, 0xFFDDDDDD, true);
                                ay += 12;
                            }
                        }
                    }
                }
            }

            int hy = 26;
            if (Mod.HUD.enabled) {
                g.drawString(mc.font, "FPS: " + mc.getFps(), 6, hy, 0xFF55FFFF, true);
                hy += 11;
                g.drawString(mc.font, "Time: " + LocalTime.now().format(TIME_FMT), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
                g.drawString(mc.font, String.format(Locale.ROOT, "XYZ: %.1f %.1f %.1f",
                        mc.player.getX(), mc.player.getY(), mc.player.getZ()), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
            }
            if (Mod.NETHER.enabled) {
                g.drawString(mc.font, String.format(Locale.ROOT, "Nether: %.1f %.1f",
                        mc.player.getX() / 8.0, mc.player.getZ() / 8.0), 6, hy, 0xFFFFAAFF, true);
                hy += 11;
            }
            if (Mod.WORLDTIME.enabled) {
                long dt = mc.level.getDayTime() % 24000;
                g.drawString(mc.font, "DayTime: " + dt, 6, hy, 0xFFFFFFAA, true);
                hy += 11;
            }

            if (Mod.STATUSHUD.enabled) {
                int sx = 6;
                int sy = h - 54;
                       drawStatus(g, mc, "SPRINT", mc.player.isSprinting(), sx, sy);
                sx += 48;
                drawStatus(g, mc, "GROUND", mc.player.onGround(), sx, sy);
                sx += 48;
                drawStatus(g, mc, "CROUCH", mc.player.isCrouching(), sx, sy);
                sx += 48;
                drawStatus(g, mc, "USE", mc.player.isUsingItem(), sx, sy);
            }

            if (Mod.ARMORHUD.enabled) {
                int armor = mc.player.getArmorValue();
                int pieces = 0;
                if (!mc.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) pieces++;
                if (!mc.player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) pieces++;
                if (!mc.player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()) pieces++;
                if (!mc.player.getItemBySlot(EquipmentSlot.FEET).isEmpty()) pieces++;
                g.drawString(mc.font, "Armor: " + armor + " (" + pieces + "/4)", 6, h - 70, 0xFF55FFFF, true);
            }

            int cx = w / 2;
            int cy = h / 2;
            if (Mod.CROSSHAIR.enabled) {
                int spread = 4;
                if (Mod.SWING.enabled) {
                    if (mc.player.swingTime > 0) {
                        spread = 8;
                    }
                }
                g.fill(cx - spread - 4, cy, cx - spread, cy + 1, 0xFF55FFFF);
                g.fill(cx + spread, cy, cx + spread + 4, cy + 1, 0xFF55FFFF);
                g.fill(cx, cy - spread - 4, cx + 1, cy - spread, 0xFF55FFFF);
                g.fill(cx, cy + spread, cx + 1, cy + spread + 4, 0xFF55FFFF);
            }

            if (either(Mod.ESP.enabled, Mod.TRACERS.enabled)) {
                for (Player p : mc.level.players()) {
                    if (p != mc.player) {
                        double dist = mc.player.distanceTo(p);
                        if (dist <= espRange) {
                            if (dist >= 0.5) {
                                int[] head = project(mc, p.getX(), p.getY() + p.getBbHeight() + 0.15, p.getZ(), w, h);
                                int[] feet = project(mc, p.getX(), p.getY(), p.getZ(), w, h);
                                if (head != null) {
                                    if (feet != null) {
                                        if (Mod.TRACERS.enabled) {
                                            drawLine(g, w / 2, h, head[0], head[1], 0xFF55FFFF);
                                        }
                                        if (Mod.ESP.enabled) {
                                            int boxH = Math.max(12, Math.abs(feet[1] - head[1]));
                                            int boxW = Math.max(10, boxH / 2);
                                            int x1 = head[0] - boxW / 2;
                                            int x2 = head[0] + boxW / 2;
                                            int y1 = head[1];
                                            int y2 = feet[1];
                                            g.fill(x1, y1, x1 + 4, y1 + 1, 0xFFFF5555);
                                            g.fill(x1, y1, x1 + 1, y1 + 4, 0xFFFF5555);
                                            g.fill(x2 - 4, y1, x2, y1 + 1, 0xFFFF5555);
                                            g.fill(x2 - 1, y1, x2, y1 + 4, 0xFFFF5555);
                                            g.fill(x1, y2 - 1, x1 + 4, y2, 0xFFFF5555);
                                            g.fill(x1, y2 - 4, x1 + 1, y2, 0xFFFF5555);
                                            g.fill(x2 - 4, y2 - 1, x2, y2, 0xFFFF5555);
                                            g.fill(x2 - 1, y2 - 4, x2, y2, 0xFFFF5555);
                                            String info = p.getName().getString() + " " + String.format(Locale.ROOT, "%.1fm", dist);
                 g.drawString(mc.font, info, head[0] - mc.font.width(info) / 2, head[1] - 11, 0xFFFFFFFF, true);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (Mod.RADAR.enabled) {
                int rx = 68;
                int ry = h - 68;
                int r = 52;
                g.fill(rx - r, ry - r, rx + r, ry + r, 0xAA101016);
                g.fill(rx - 1, ry - r, rx + 1, ry + r, 0x44FFFFFF);
                g.fill(rx - r, ry - 1, rx + r, ry + 1, 0x44FFFFFF);
                g.fill(rx - 2, ry - 2, rx + 2, ry + 2, 0xFF55FFFF);

                for (Player p : mc.level.players()) {
                    if (p != mc.player) {
                        double dx = p.getX() - mc.player.getX();
                        double dz = p.getZ() - mc.player.getZ();
                        double dist = Math.hypot(dx, dz);
                        if (dist <= 50.0) {
                            float yaw = (float) Math.toRadians(mc.player.getYRot());
                            float sin = (float) Math.sin(yaw);
                            float cos = (float) Math.cos(yaw);
                            float sx = (float) ((-dx * cos - dz * sin) / 50.0 * r);
                            float sy = (float) ((-dx * sin + dz * cos) / 50.0 * r);
                            int px = rx + (int) sx;
                            int py = ry + (int) sy;
                            g.fill(px - 2, py - 2, px + 2, py + 2, 0xFFFF5555);
                        }
                    }
                }
            }

            if (Mod.TARGETHUD.enabled) {
                Player nearest = null;
                double best = 20.0;
                for (Player p : mc.level.players()) {
                    if (p != mc.player) {
                        double d = mc.player.distanceTo(p);
                        if (d < best) {
                            best = d;
                            nearest = p;
                        }
                    }
                }
                if (nearest != null) {
                    int tx = w - 150;
                    int ty = h - 60;
                    g.fill(tx, ty, tx + 142, ty + 48, 0xCC15151A);
                    g.fill(tx, ty, tx + 3, ty + 48, 0xFFFF5555);
                    g.drawString(mc.font, nearest.getName().getString(), tx + 8, ty + 6, 0xFFFFFFFF, true);
                    g.drawString(mc.font, String.format(Locale.ROOT, "HP: %.1f  Dist: %.1fm",
                            nearest.getHealth(), best), tx + 8, ty + 18, 0xFFAAAAAA, true);
                    float ratio = nearest.getHealth() / Math.max(1.0f, nearest.getMaxHealth());
                    g.fill(tx + 8, ty + 32, tx + 134, ty + 38, 0xFF333333);
                    g.fill(tx + 8, ty + 32, tx + 8 + (int) (126 * ratio), ty + 38, 0xFF55FF55);
                }
            }
        });
    }

    private static void pullOrbs(Level level, Player player, double radius) {
        double pull = 0.45;
        for (ExperienceOrb orb : level.getEntitiesOfClass(
                ExperienceOrb.class, player.getBoundingBox().inflate(radius))) {
            orb.setPos(
                orb.getX() + (player.getX() - orb.getX()) * pull,
                orb.getY() + (player.getY() + 0.4 - orb.getY()) * pull,
                orb.getZ() + (player.getZ() - orb.getZ()) * pull
            );
        }
    }

    public static void toggleMod(Minecraft client, Mod m) {
        m.enabled = !m.enabled;
        if (client.options == null) return;
        if (m == Mod.FULLBRIGHT) {
            client.options.gamma().set(m.enabled ? gammaValue : 1.0);
        } else if (m == Mod.ZOOM) {
            client.options.fov().set(Integer.valueOf(m.enabled ? zoomFov : 90));
        }
    }
                        private static void drawStatus(GuiGraphics g, Minecraft mc, String label, boolean active, int x, int y) {
        g.fill(x, y, x + 44, y + 18, active ? 0xCC2A5A3A : 0xCC1E1E24);
        g.drawString(mc.font, label, x + 4, y + 5, active ? 0xFF88FF88 : 0xFF888888, true);
    }

    private static void drawLine(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        int steps = 30;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            int x = (int) (x1 + (x2 - x1) * t);
            int y = (int) (y1 + (y2 - y1) * t);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }

    private static int[] project(Minecraft mc, double wx, double wy, double wz, int width, int height) {
        if (mc.player == null) return null;
        if (mc.options == null) return null;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 forward = mc.player.getViewVector(1.0f);
        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-4) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();
        Vec3 delta = new Vec3(wx - eye.x, wy - eye.y, wz - eye.z);
        double dotRight = delta.dot(right);
        double dotUp = delta.dot(up);
        double dotForward = delta.dot(forward);
        if (dotForward <= 0.1) return null;

        double fov = mc.options.fov().get();
        double scale = (height / 2.0) / Math.tan(Math.toRadians(fov) / 2.0);
        int sx = (int) (width / 2.0 + (dotRight / dotForward) * scale);
        int sy = (int) (height / 2.0 - (dotUp / dotForward) * scale);
        return new int[]{sx, sy};
    }

    public static class ClickGui extends Screen {
        public ClickGui() {
            super(Component.literal("Pups Visual ClickGUI"));
        }

        @Override
        protected void init() {
            Mod[] mods = Mod.values();
            int cols = 3;
            int colW = 155;
            int btnH = 20;
            int gap = 3;
            int totalW = cols * colW + (cols - 1) * 8;
            int startX = Math.max(10, (this.width - totalW) / 2);
            int startY = Math.max(42, this.height / 2 - 160);
            int perCol = (mods.length + cols - 1) / cols;

            for (int i = 0; i < mods.length; i++) {
                final Mod mod = mods[i];
                int col = i / perCol;
                int row = i % perCol;
                String label = (mod.enabled ? "[ON] " : "[OFF] ") + mod.name;
                Button b = Button.builder(Component.literal(label), btn -> {
                    toggleMod(Minecraft.getInstance(), mod);
                    this.rebuildWidgets();
                }).bounds(startX + col * (colW + 8), startY + row * (btnH + gap), colW, btnH).build();
                this.addRenderableWidget(b);
            }

            int sy = startY + perCol * (btnH + gap) + 12;
            Button gammaBtn = Button.builder(
                Component.literal("Gamma: " + (int) gammaValue),
                btn -> {
                    gammaValue = gammaValue >= 100.0 ? 16.0 : (gammaValue >= 50.0 ? 100.0 : 50.0);
                    if (Mod.FULLBRIGHT.enabled) {
                        Minecraft.getInstance().options.gamma().set(gammaValue);
                    }
                    this.rebuildWidgets();
                }
            ).bounds(startX, sy, colW, btnH).build();
            this.addRenderableWidget(gammaBtn);

            Button espBtn = Button.builder(
                Component.literal("ESP Range: " + (int) espRange + "m"),
                btn -> {
                    espRange = espRange >= 100.0 ? 30.0 : (espRange >= 60.0 ? 100.0 : 60.0);
                    this.rebuildWidgets();
                }
            ).bounds(startX + colW + 8, sy, colW, btnH).build();
            this.addRenderableWidget(espBtn);
                       Button expBtn = Button.builder(
                Component.literal("FastEXP R: " + (int) fastExpRadius),
                btn -> {
                    fastExpRadius = fastExpRadius >= 32.0 ? 8.0 : (fastExpRadius >= 16.0 ? 32.0 : 16.0);
                    this.rebuildWidgets();
                }
            ).bounds(startX + (colW + 8) * 2, sy, colW, btnH).build();
            this.addRenderableWidget(expBtn);

            Button closeBtn = Button.builder(Component.literal("Close [ESC]"), btn -> this.onClose())
                .bounds(startX + (colW + 8) * 2, sy + btnH + 4, colW, btnH).build();
            this.addRenderableWidget(
