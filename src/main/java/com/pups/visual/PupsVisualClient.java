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
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

public class PupsVisualClient implements ClientModInitializer {

    public static double gammaValue = 16.0;
    public static double espRange = 60.0;
    public static double fastExpRadius = 8.0;
    public static double zoomFov = 35.0;

    private static KeyMapping clickGuiKey;
    private static KeyMapping miniMenuKey;
    private static final Map<ModuleType, KeyMapping> MODULE_KEYS = new EnumMap<>(ModuleType.class);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    public enum Category {
        RENDER, PLAYER
    }

    public enum ModuleType {
        HUD("HUD Info", Category.RENDER, true),
        WATERMARK("Watermark", Category.RENDER, true),
        ARRAY_LIST("ArrayList", Category.RENDER, true),
        FULLBRIGHT("Fullbright", Category.RENDER, false),
        FAST_EXP("FastEXP", Category.PLAYER, false),
        ESP("Player ESP", Category.RENDER, false),
        TRACERS("Tracers", Category.RENDER, false),
        RADAR("Radar", Category.RENDER, false),
        TARGET_HUD("Target HUD", Category.RENDER, false),
        ARMOR_HUD("Armor HUD", Category.RENDER, false),
        POTION_HUD("Potion HUD", Category.RENDER, false),
        COORDS("Nether Coords", Category.RENDER, true),
        CROSSHAIR("Custom Crosshair", Category.RENDER, true),
        SWING_ANIM("Swing Anim", Category.RENDER, true),
        STATUS_HUD("Status HUD", Category.RENDER, false),
        WORLD_INFO("World Info", Category.RENDER, false),
        NO_HURT_CAM("No HurtCam", Category.RENDER, false),
        NO_FIRE("No Fire Overlay", Category.RENDER, false),
        AUTO_SPRINT("Auto Sprint", Category.PLAYER, false),
        ZOOM("Zoom FOV", Category.PLAYER, false);

        public final String displayName;
        public final Category category;
        public boolean enabled;

        ModuleType(String displayName, Category category, boolean defaultOn) {
            this.displayName = displayName;
            this.category = category;
            this.enabled = defaultOn;
        }
    }

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("pupsvisual", "main")
        );

        // Все клавиши по умолчанию без бинда (UNKNOWN) — биндишь сам в Controls
        clickGuiKey = registerKey("clickgui", category);
        miniMenuKey = registerKey("minimenu", category);
        for (ModuleType mod : ModuleType.values()) {
            MODULE_KEYS.put(mod, registerKey(mod.name().toLowerCase(Locale.ROOT), category));
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (clickGuiKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new ClickGui());
        }
            while (miniMenuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new MiniMenu());
            }
            for (Map.Entry<ModuleType, KeyMapping> entry : MODULE_KEYS.entrySet()) {
                while (entry.getValue().consumeClick()) {
                    toggleModule(client, entry.getKey());
                }
            }

            if (client.player == null || client.level == null) return;

            if (ModuleType.FULLBRIGHT.enabled && client.options != null) {
                client.options.gamma().set(100.0);
            }
            if (ModuleType.ZOOM.enabled && client.options != null) {
                client.options.fov().set(zoomFov);
            }
            if (ModuleType.NO_HURT_CAM.enabled) {
                if (client.player.hurtTime > 0) client.player.hurtTime = 0;
            }
            if (ModuleType.NO_FIRE.enabled) {
                if (client.player.getRemainingFireTicks() > 0) {
                    client.player.setRemainingFireTicks(0);
                }
            }
            if (ModuleType.AUTO_SPRINT.enabled) {
                Vec3 mv = client.player.getDeltaMovement();
                if (Math.hypot(mv.x, mv.z) > 0.01
                        && !client.player.isUsingItem()
                        && client.player.getFoodData().getFoodLevel() > 6) {
                    client.player.setSprinting(true);
                }
            }

            // FastEXP: двигаем орбы и на клиенте, и на встроенном сервере (одиночка/LAN)
            if (ModuleType.FAST_EXP.enabled) {
                double pull = 0.45;
                for (ExperienceOrb orb : client.level.getEntitiesOfClass(
                        ExperienceOrb.class, client.player.getBoundingBox().inflate(fastExpRadius))) {
                    orb.setPos(
                        orb.getX() + (client.player.getX() - orb.getX()) * pull,
                        orb.getY() + (client.player.getY() + 0.4 - orb.getY()) * pull,
                        orb.getZ() + (client.player.getZ() - orb.getZ()) * pull
                    );
                }
                var server = client.getSingleplayerServer();
                if (server != null) {
                    var sp = server.getPlayerList().getPlayer(client.player.getUUID());
                    if (sp != null) {
                        for (ExperienceOrb orb : sp.serverLevel().getEntitiesOfClass(
                                ExperienceOrb.class, sp.getBoundingBox().inflate(fastExpRadius))) {
                            orb.setPos(
                                orb.getX() + (sp.getX() - orb.getX()) * pull,
                                orb.getY() + (sp.getY() + 0.4 - orb.getY()) * pull,
                                orb.getZ() + (sp.getZ() - orb.getZ()) * pull
                            );
                        }
                    }
                }
            }
        });

        HudRenderCallback.EVENT.register((g, tickCounter) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();

            // Watermark
            if (ModuleType.WATERMARK.enabled) {
                String wm = "Pups Visual §7v2.0";
                int tw = mc.font.width(wm);
                g.fill(4, 4, 12 + tw + 8, 20, 0xCC15151A);
                g.fill(4, 4, 6, 20, 0xFF5AA0FF);
                g.drawString(mc.font, wm, 10, 8, 0xFFFFFFFF, true);
            }

            // ArrayList
            if (ModuleType.ARRAY_LIST.enabled) {
                int ay = 4;
                for (ModuleType mod : ModuleType.values()) {
                    if (!mod.enabled  mod == ModuleType.ARRAY_LIST  mod == ModuleType.WATERMARK) continue;
                      String name = mod.displayName;
                    int tw = mc.font.width(name);
                    g.fill(w - tw - 10, ay, w - 4, ay + 11, 0xAA15151A);
                    g.fill(w - 5, ay, w - 4, ay + 11, 0xFF5AA0FF);
                    g.drawString(mc.font, name, w - tw - 8, ay + 2, 0xFFDDDDDD, true);
                    ay += 12;
                }
            }

            // HUD info
            int hy = 26;
            if (ModuleType.HUD.enabled) {
                g.drawString(mc.font, "FPS: §b" + mc.getFps(), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
                g.drawString(mc.font, "Time: §f" + LocalTime.now().format(TIME_FMT), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
                g.drawString(mc.font, String.format(Locale.ROOT, "XYZ: §f%.1f %.1f %.1f",
                        mc.player.getX(), mc.player.getY(), mc.player.getZ()), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
            }
            if (ModuleType.COORDS.enabled) {
                g.drawString(mc.font, String.format(Locale.ROOT, "Nether: §d%.1f %.1f",
                        mc.player.getX() / 8.0, mc.player.getZ() / 8.0), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
            }
            if (ModuleType.WORLD_INFO.enabled) {
                g.drawString(mc.font, "Day: §e" + (mc.level.getDayTime() % 24000), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
            }

            // Status HUD
            if (ModuleType.STATUS_HUD.enabled) {
                int sx = 6;
                int sy = h - 54;
                drawStatusBox(g, mc, "SPRINT", mc.player.isSprinting(), sx, sy); sx += 48;
                drawStatusBox(g, mc, "GROUND", mc.player.onGround(), sx, sy); sx += 48;
                drawStatusBox(g, mc, "CROUCH", mc.player.isCrouching(), sx, sy); sx += 48;
                drawStatusBox(g, mc, "USE", mc.player.isUsingItem(), sx, sy);
            }

            // Armor HUD
            if (ModuleType.ARMOR_HUD.enabled) {
                int armor = mc.player.getArmorValue();
                int pieces = 0;
                if (!mc.player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) pieces++;
                if (!mc.player.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) pieces++;
                if (!mc.player.getItemBySlot(EquipmentSlot.LEGS).isEmpty()) pieces++;
                if (!mc.player.getItemBySlot(EquipmentSlot.FEET).isEmpty()) pieces++;
                g.drawString(mc.font, "Armor: §b" + armor + " §7(" + pieces + "/4)", 6, h - 70, 0xFFFFFFFF, true);
            }

            // Potion HUD
            if (ModuleType.POTION_HUD.enabled && !mc.player.getActiveEffects().isEmpty()) {
                int py = h - 90;
                for (var eff : mc.player.getActiveEffects()) {
                    String txt = eff.getEffect().getRegisteredName() + " " + (eff.getAmplifier() + 1)
                            + " (" + (eff.getDuration() / 20) + "s)";
                    g.drawString(mc.font, txt, 6, py, 0xFFAAFFAA, true);
                    py -= 11;
                }
            }

            // Custom Crosshair / Swing Anim
            int cx = w / 2;
            int cy = h / 2;
            if (ModuleType.CROSSHAIR.enabled) {
                int spread = 4;
                if (ModuleType.SWING_ANIM.enabled && mc.player.swinging) spread = 8;
                int col = 0xFF55FFFF;
                g.fill(cx - spread - 4, cy, cx - spread, cy + 1, col);
                g.fill(cx + spread, cy, cx + spread + 4, cy + 1, col);
                g.fill(cx, cy - spread - 4, cx + 1, cy - spread, col);
                g.fill(cx, cy + spread, cx + 1, cy + spread + 4, col);
            }

            // ESP + Tracers
            if (ModuleType.ESP.enabled || ModuleType.TRACERS.enabled) {
                for (Player p : mc.level.players()) {
                    if (p == mc.player) continue;
                    double dist = mc.player.distanceTo(p);
                    if (dist > espRange || dist < 0.5) continue;
                      int[] head = projectToScreen(mc, p.getX(), p.getY() + p.getBbHeight() + 0.15, p.getZ(), w, h);
                    int[] feet = projectToScreen(mc, p.getX(), p.getY(), p.getZ(), w, h);
                    if (head == null || feet == null) continue;

                    if (ModuleType.TRACERS.enabled) {
                        drawLine(g, w / 2, h, head[0], head[1], 0xFF55FFFF);
                    }
                    if (ModuleType.ESP.enabled) {
                        int boxH = Math.max(12, Math.abs(feet[1] - head[1]));
                        int boxW = Math.max(10, boxH / 2);
                        int x1 = head[0] - boxW / 2;
                        int x2 = head[0] + boxW / 2;
                        int y1 = head[1];
                        int y2 = feet[1];
                        int color = 0xFFFF5555;
                        g.fill(x1, y1, x1 + 4, y1 + 1, color);
                        g.fill(x1, y1, x1 + 1, y1 + 4, color);
                        g.fill(x2 - 4, y1, x2, y1 + 1, color);
                        g.fill(x2 - 1, y1, x2, y1 + 4, color);
                        g.fill(x1, y2 - 1, x1 + 4, y2, color);
                        g.fill(x1, y2 - 4, x1 + 1, y2, color);
                        g.fill(x2 - 4, y2 - 1, x2, y2, color);
                        g.fill(x2 - 1, y2 - 4, x2, y2, color);

                        // Health bar
                        float hp = p.getHealth() / Math.max(1.0f, p.getMaxHealth());
                        int barH = Math.max(8, boxH);
                        int filled = (int) (barH * hp);
                        g.fill(x1 - 5, y2 - filled, x1 - 3, y2, 0xFF55FF55);

                        String info = p.getName().getString() + " §7" + String.format(Locale.ROOT, "%.1fm", dist);
                        g.drawString(mc.font, info, head[0] - mc.font.width(info) / 2, head[1] - 11, 0xFFFFFFFF, true);
                    }
                }
            }

            // Radar
            if (ModuleType.RADAR.enabled) {
                int rx = 68;
                int ry = h - 68;
                int r = 52;
                g.fill(rx - r, ry - r, rx + r, ry + r, 0xAA101016);
                g.fill(rx - 1, ry - r, rx + 1, ry + r, 0x44FFFFFF);
                g.fill(rx - r, ry - 1, rx + r, ry + 1, 0x44FFFFFF);
                g.fill(rx - 2, ry - 2, rx + 2, ry + 2, 0xFF55FFFF);

                for (Player p : mc.level.players()) {
                    if (p == mc.player) continue;
                    double dx = p.getX() - mc.player.getX();
                    double dz = p.getZ() - mc.player.getZ();
                    double dist = Math.hypot(dx, dz);
                    if (dist > 50.0) continue;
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

            // Target HUD
            if (ModuleType.TARGET_HUD.enabled) {
                Player nearest = null;
                double best = 20.0;
                for (Player p : mc.level.players()) {
                    if (p == mc.player) continue;
                    double d = mc.player.distanceTo(p);
                    if (d < best) {
                        best = d;
                        nearest = p;
                    }
                }
                if (nearest != null) {
                    int tx = w - 150;
                    int ty = h - 60;
   [                      g.fill(tx, ty, tx + 142, ty + 48, 0xCC15151A);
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

    private static KeyMapping registerKey(String name, KeyMapping.Category cat) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pupsvisual." + name,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            cat
        ));
    }

    public static void toggleModule(Minecraft client, ModuleType mod) {
        mod.enabled = !mod.enabled;
        if (client.options == null) return;
        if (mod == ModuleType.FULLBRIGHT) {
            client.options.gamma().set(mod.enabled ? 100.0 : 1.0);
        } else if (mod == ModuleType.ZOOM) {
            client.options.fov().set(mod.enabled ? zoomFov : 90.0);
        }
    }

    private static void drawStatusBox(GuiGraphics g, Minecraft mc, String label, boolean active, int x, int y) {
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

    private static int[] projectToScreen(Minecraft mc, double wx, double wy, double wz, int width, int height) {
        if (mc.player == null || mc.options == null) return null;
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

    // ================= CLICK GUI =================
    public static class ClickGui extends Screen {
        public ClickGui() {
            super(Component.literal("Pups Visual ClickGUI"));
        }

        @Override
        protected void init() {
            ModuleType[] mods = ModuleType.values();
            int cols = 3;
            int colW = 155;
            int btnH = 20;
            int gap = 3;
            int totalW = cols * colW + (cols - 1) * 8;
            int startX = Math.max(10, (this.width - totalW) / 2);
            int startY = Math.max(42, this.height / 2 - 160);
            int perCol = (mods.length + cols - 1) / cols;
        for (int i = 0; i < mods.length; i++) {
                final ModuleType mod = mods[i];
                int col = i / perCol;
                int row = i % perCol;
                String label = (mod.enabled ? "§a● " : "§c○ ") + mod.displayName;
                Button b = Button.builder(Component.literal(label), btn -> {
                    toggleModule(Minecraft.getInstance(), mod);
                    this.rebuildWidgets();
                }).bounds(startX + col * (colW + 8), startY + row * (btnH + gap), colW, btnH).build();
                this.addRenderableWidget(b);
            }

            int sy = startY
