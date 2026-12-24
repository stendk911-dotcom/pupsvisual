package com.pups.visual;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.*;
import net.minecraft.resources.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import org.lwjgl.glfw.GLFW;
import java.time.*;
import java.time.format.*;
import java.util.*;

public class PupsVisualClient implements ClientModInitializer {

    public static final String[] NAMES = {
        "HUD","Watermark","ArrayList","Fullbright","FastEXP",
        "ESP","Tracers","Radar","TargetHUD","ArmorHUD",
        "Crosshair","SwingAnim","StatusHUD","Nether","WorldInfo",
        "AutoSprint","Zoom","Attack Aura","AirStuck","Server Helper"
    };

    public static final boolean[] ON = {
        true,true,true,false,false,
        false,false,false,false,false,
        true,true,false,true,false,
        false,false,false,false,true
    };

    public static double gammaValue = 100.0;
    public static double espRange = 60.0;
    public static double fastExpRadius = 8.0;
    public static int zoomFov = 35;
    public static double kaRange = 3.0;
    public static int kaTarget = 0;
    public static double kaFov = 360.0;
    public static String kaMode = "1.9";
    public static double kaCharge = 0.9;
    public static int kaCps = 12;
    public static boolean kaSwing = true;
    public static boolean kaSmooth = false;
    public static int chSize = 4;
    public static int chGap = 4;
    public static int chColor = 0;
    public static int chStyle = 0;

    private static Player target = null;
    private static long lastHit = 0L;
    private static KeyMapping guiKey;
    private static KeyMapping menuKey;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Map<String, Integer> binds = new HashMap<>();
    private static final Map<String, Boolean> bindState = new HashMap<>();
    private static final Map<String, Integer> itemBinds = new HashMap<>();
    private static final Map<String, Boolean> itemBindState = new HashMap<>();

    private static boolean both(boolean a, boolean b) { return a ? b : false; }
    private static boolean either(boolean a, boolean b) { return a ? true : b; }

    private static KeyMapping reg(String n, KeyMapping.Category c) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.pupsvisual." + n, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, c));
    }

    public static void flip(int i) {
        ON[i] = !ON[i];
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) return;
        if (i == 3) mc.options.gamma().set(ON[3] ? gammaValue : 1.0);
        if (i == 16) mc.options.fov().set(Integer.valueOf(ON[16] ? zoomFov : 90));
    }

    @Override
    public void onInitializeClient() {
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pupsvisual", "main"));
        guiKey = reg("clickgui", cat);
        menuKey = reg("minimenu", cat);
        ClientSendMessageEvents.ALLOW_CHAT.register(this::onChat);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (guiKey.consumeClick()) { if (client.screen == null) client.setScreen(new Menu()); }
            while (menuKey.consumeClick()) { if (client.screen == null) client.setScreen(new Menu()); }
            if (client.player == null) return;
            if (client.level == null) return;
                long handle = client.getWindow().getHandle();
            for (Map.Entry<String, Integer> e : binds.entrySet()) {
                boolean pressed = isBindPressed(handle, e.getValue());
                boolean was = bindState.getOrDefault(e.getKey(), false);
                if (both(pressed, !was)) toggleModule(e.getKey());
                bindState.put(e.getKey(), pressed);
            }
            for (Map.Entry<String, Integer> e : itemBinds.entrySet()) {
                boolean pressed = isBindPressed(handle, e.getValue());
                boolean was = itemBindState.getOrDefault(e.getKey(), false);
                if (both(pressed, !was)) useItemByName(e.getKey());
                itemBindState.put(e.getKey(), pressed);
            }

            if (both(ON[3], client.options != null)) client.options.gamma().set(gammaValue);
            if (both(ON[16], client.options != null)) client.options.fov().set(Integer.valueOf(zoomFov));
            if (ON[15]) {
                Vec3 mv = client.player.getDeltaMovement();
                if (Math.hypot(mv.x, mv.z) > 0.01) {
                    if (!client.player.isUsingItem()) {
                        if (client.player.getFoodData().getFoodLevel() > 6) client.player.setSprinting(true);
                    }
                }
            }
            if (ON[4]) pullOrbs(client.level, client.player, fastExpRadius);
            if (ON[17]) {
                target = findTarget(client);
                if (target != null) attackTarget(client, target);
            } else target = null;

            if (ON[18]) {
                client.player.setDeltaMovement(0, 0, 0);
                client.player.setNoGravity(true);
            } else {
                client.player.setNoGravity(false);
            }
        });

        HudRenderCallback.EVENT.register((g, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            if (mc.level == null) return;
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();

            if (ON[1]) {
                String wm = "Pups Visual v3.0";
                int tw = mc.font.width(wm);
                g.fill(4, 4, 18 + tw, 20, 0xCC15151A);
                g.fill(4, 4, 6, 20, 0xFF5AA0FF);
                g.drawString(mc.font, wm, 10, 8, 0xFFFFFFFF, true);
            }
            if (ON[2]) {
                int ay = 4;
                for (int i = 0; i < NAMES.length; i++) {
                    if (ON[i]) {
                        if (i != 1) {
                            int tw = mc.font.width(NAMES[i]);
                            g.fill(w - tw - 10, ay, w - 4, ay + 11, 0xAA15151A);
                            g.fill(w - 5, ay, w - 4, ay + 11, 0xFF5AA0FF);
                            g.drawString(mc.font, NAMES[i], w - tw - 8, ay + 2, 0xFFDDDDDD, true);
                            ay += 12;
                        }
                    }
                }
            }

            int hy = 26;
            if (ON[0]) {
                g.drawString(mc.font, "FPS: " + mc.getFps(), 6, hy, 0xFF55FFFF, true); hy += 11;
                g.drawString(mc.font, "Time: " + LocalTime.now().format(TIME_FMT), 6, hy, 0xFFFFFFFF, true); hy += 11;
                g.drawString(mc.font, String.format(Locale.ROOT, "XYZ: %.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()), 6, hy, 0xFFFFFFFF, true); hy += 11;
            }
            if (ON[13]) {
                g.drawString(mc.font, String.format(Locale.ROOT, "Nether: %.1f %.1f", mc.player.getX() / 8.0, mc.player.getZ() / 8.0), 6, hy, 0xFFFFAAFF, true); hy += 11;
            }
            if (ON[14]) {
                g.drawString(mc.font, "DayTime: " + (mc.level.getDayTime() % 24000), 6, hy, 0xFFFFFFAA, true); hy += 11;
                        }
            if (ON[9]) g.drawString(mc.font, "Armor: " + mc.player.getArmorValue(), 6, h - 48, 0xFF55FFFF, true);
            if (ON[12]) {
                int sx = 6; int sy = h - 70;
                box(g, mc, "SPRINT", mc.player.isSprinting(), sx, sy); sx += 48;
                box(g, mc, "GROUND", mc.player.onGround(), sx, sy); sx += 48;
                box(g, mc, "CROUCH", mc.player.isCrouching(), sx, sy); sx += 48;
                box(g, mc, "USE", mc.player.isUsingItem(), sx, sy);
            }
            drawCross(g, mc, w, h);
            drawSwing(g, mc, w, h);
            if (ON[6]) drawTracers(g, mc, w, h);
            if (ON[7]) drawRadar(g, mc, w, h);
            if (ON[8]) drawTargetHud(g, mc, w, h);
            if (ON[5]) drawEsp(g, mc, w, h);
            if (ON[17]) g.drawString(mc.font, "Attack Aura: ON", 6, h - 34, 0xFF55FF55, true);
            if (ON[18]) g.drawString(mc.font, "AirStuck: ON", 6, h - 22, 0xFFFF55FF, true);
        });
    }

    private boolean onChat(String message) {
        if (message.startsWith(".bind")) { processBind(message); return false; }
        if (message.startsWith(".use ")) { useItemByName(message.substring(5).trim()); return false; }
        return true;
    }

    private void processBind(String message) {
        String[] parts = message.split(" ");
        if (parts.length < 2) { msg("Usage: .bind add <module> <key>"); return; }
        String action = parts[1].toLowerCase();
        if (action.equals("list")) { msg("Binds: " + binds.keySet() + " | Items: " + itemBinds.keySet()); return; }
        if (action.equals("clear")) { binds.clear(); itemBinds.clear(); msg("All binds cleared"); return; }
        if (action.equals("remove")) {
            if (parts.length < 3) { msg("Usage: .bind remove <name>"); return; }
            String name = parts[2].toLowerCase().replace(" ", "");
            binds.remove(name); itemBinds.remove(name); msg("Removed: " + name); return;
        }
        if (!action.equals("add")) { msg("Usage: .bind add <module> <key>"); return; }
        if (parts.length < 4) { msg("Usage: .bind add <module> <key>"); return; }
        String keyName = parts[parts.length - 1];
        StringBuilder sb = new StringBuilder();
        for (int i = 2; i < parts.length - 1; i++) { sb.append(parts[i]); if (i < parts.length - 2) sb.append(" "); }
        String name = sb.toString().toLowerCase().replace(" ", "");
        int code = keyCodeFromName(keyName);
        if (code == GLFW.GLFW_KEY_UNKNOWN) { msg("Unknown key: " + keyName); return; }
        if (name.startsWith("item:")) { itemBinds.put(name.substring(5), code); msg("Bound item " + name.substring(5) + " to " + keyName); }
        else { binds.put(name, code); msg("Bound " + name + " to " + keyName); }
    }

    private void msg(String s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui != null) mc.gui.getChat().addMessage(Component.literal(s));
    }

    private static int keyCodeFromName(String s) {
        String n = s.toLowerCase();
        if (n.equals("space")) return GLFW.GLFW_KEY_SPACE;
        if (n.equals("shift")) return GLFW.GLFW_KEY_LEFT_SHIFT;
        if (n.equals("ctrl")) return GLFW.GLFW_KEY_LEFT_CONTROL;
        if (n.equals("alt")) return GLFW.GLFW_KEY_LEFT_ALT;
        if (n.equals("tab")) return GLFW.GLFW_KEY_TAB;
        if (n.equals("left")) return 1000;
        if (n.equals("right")) return 1001;
        if (n.equals("middle")) return 1002;
        if (n.startsWith("mouse")) { try { return 1000 + Integer.parseInt(n.substring(5)); } catch (Exception e) { return GLFW.GLFW_KEY_UNKNOWN; } }
        if (n.length() == 1) {
            char c = n.charAt(0);
            if (c >= 'a' && c <= 'z') return GLFW.GLFW_KEY_A + (c - 'a');
            if (c >= '0' && c <= '9') return GLFW.GLFW_KEY_0 + (c - '0');
        }
        if (n.startsWith("f")) { try { int f = Integer.parseInt(n.substring(1)); if (f >= 1 && f <= 12) return GLFW.GLFW_KEY_F1 + (f - 1); } catch (Exception e) {} }
        return GLFW.GLFW_KEY_UNKNOWN;
    }
        private static boolean isBindPressed(long handle, int code) {
        if (code >= 1000) return GLFW.glfwGetMouseButton(handle, code - 1000) == GLFW.GLFW_PRESS;
        return InputConstants.isKeyDown(handle, code);
    }

    private void toggleModule(String name) {
        if (name.equals("hud")) flip(0);
        else if (name.equals("watermark")) flip(1);
        else if (name.equals("arraylist")) flip(2);
        else if (name.equals("fullbright")) flip(3);
        else if (name.equals("fastexp")) flip(4);
        else if (name.equals("esp")) flip(5);
        else if (name.equals("tracers")) flip(6);
        else if (name.equals("radar")) flip(7);
        else if (name.equals("targethud")) flip(8);
        else if (name.equals("armorhud")) flip(9);
        else if (name.equals("crosshair")) flip(10);
        else if (name.equals("swinganim")) flip(11);
        else if (name.equals("statushud")) flip(12);
        else if (name.equals("nether")) flip(13);
        else if (name.equals("worldinfo")) flip(14);
        else if (name.equals("autosprint")) flip(15);
        else if (name.equals("zoom")) flip(16);
        else if (name.equals("attackaura")) flip(17);
        else if (name.equals("airstuck")) flip(18);
        else if (name.equals("serverhelper")) flip(19);
    }

    private static void selectSlot(Player p, int i) {
        try {
            java.lang.reflect.Field f = p.getInventory().getClass().getDeclaredField("selected");
            f.setAccessible(true);
            f.setInt(p.getInventory(), i);
        } catch (Throwable t) {
            try {
                java.lang.reflect.Method m = p.getInventory().getClass().getMethod("setSelectedSlot", int.class);
                m.invoke(p.getInventory(), i);
            } catch (Throwable t2) {}
        }
    }

    private void useItemByName(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                String n = stack.getHoverName().getString().toLowerCase();
                if (n.contains(name.toLowerCase())) {
                    selectSlot(mc.player, i);
                    if (mc.gameMode != null) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    return;
                }
            }
        }
        msg("Item not found: " + name);
    }

    private static Player findTarget(Minecraft mc) {
        if (mc.player == null) return null;
        if (mc.level == null) return null;
        if (kaTarget == 2) return null;
        Player best = null;
        double bestDist = kaRange;
        Vec3 look = mc.player.getViewVector(1.0f).normalize();
        Vec3 eye = mc.player.getEyePosition();
        double halfFov = kaFov / 2.0;
        for (Player p : mc.level.players()) {
            if (p == mc.player) continue;
            if (p.isSpectator()) continue;
            if (!p.isAlive()) continue;
            if (kaTarget == 1) continue;
            double d = mc.player.distanceTo(p);
            if (d > bestDist) continue;
            Vec3 to = p.getEyePosition().subtract(eye).normalize();
            double dot = look.dot(to);
            if (dot > 1.0) dot = 1.0;
            if (dot < -1.0) dot = -1.0;
            double angle = Math.toDegrees(Math.acos(dot));
            if (angle > halfFov) continue;
            if (!mc.player.hasLineOfSight(p)) continue;
            bestDist = d;
            best = p;
        }
        return best;
    }

    private static void attackTarget(Minecraft mc, Player t) {
        if (mc.player == null) return;
        if (mc.gameMode == null) return;
        if (kaMode.equals("1.9")) {
            if (mc.player.getAttackStrengthScale(0.5f) < kaCharge) return;
          } else {
            long now = System.currentTimeMillis();
            int delay = 1000 / Math.max(1, kaCps);
            if (now - lastHit < delay) return;
            lastHit = now;
        }
        double dx = t.getX() - mc.player.getX();
        double dy = t.getEyeY() - mc.player.getEyeY();
        double dz = t.getZ() - mc.player.getZ();
        double dxz = Math.sqrt(dx * dx + dz * dz);
        float ty = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float tp = (float) (-Math.toDegrees(Math.atan2(dy, dxz)));
        if (kaSmooth) {
            float yd = wrap(ty - mc.player.getYRot());
            float pd = tp - mc.player.getXRot();
            float st = 25.0f;
            float sy = yd; if (sy > st) sy = st; if (sy < -st) sy = -st;
            float sp = pd; if (sp > st) sp = st; if (sp < -st) sp = -st;
            mc.player.setYRot(mc.player.getYRot() + sy);
            mc.player.setXRot(mc.player.getXRot() + sp);
        } else {
            mc.player.setYRot(ty);
            mc.player.setXRot(tp);
        }
        mc.gameMode.attack(mc.player, t);
        if (kaSwing) mc.player.swing(InteractionHand.MAIN_HAND);
    }

    private static float wrap(float deg) {
        deg = deg % 360.0f;
        if (deg >= 180.0f) deg -= 360.0f;
        if (deg < -180.0f) deg += 360.0f;
        return deg;
    }

    private static void pullOrbs(Level level, Player player, double radius) {
        double pull = 0.6;
        for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, player.getBoundingBox().inflate(radius))) {
            orb.setPos(orb.getX() + (player.getX() - orb.getX()) * pull, orb.getY() + (player.getY() + 0.4 - orb.getY()) * pull, orb.getZ() + (player.getZ() - orb.getZ()) * pull);
        }
    }

    private static void box(GuiGraphics g, Minecraft mc, String label, boolean on, int x, int y) {
        g.fill(x, y, x + 44, y + 18, on ? 0xCC2A5A3A : 0xCC1E1E24);
        g.drawString(mc.font, label, x + 4, y + 5, on ? 0xFF88FF88 : 0xFF888888, true);
    }

    private static int[] proj(Minecraft mc, double wx, double wy, double wz, int width, int height) {
        if (mc.player == null) return null;
        if (mc.options == null) return null;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 fwd = mc.player.getViewVector(1.0f);
        Vec3 up0 = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = fwd.cross(up0);
        if (right.lengthSqr() < 1.0E-4) right = new Vec3(1.0, 0.0, 0.0);
        else right = right.normalize();
        Vec3 up = right.cross(fwd).normalize();
        Vec3 delta = new Vec3(wx - eye.x, wy - eye.y, wz - eye.z);
        double df = delta.dot(fwd);
        if (df <= 0.1) return null;
        double fov = mc.options.fov().get();
        double scale = (height / 2.0) / Math.tan(Math.toRadians(fov) / 2.0);
        int sx = (int) (width / 2.0 + (delta.dot(right) / df) * scale);
        int sy = (int) (height / 2.0 - (delta.dot(up) / df) * scale);
        return new int[]{sx, sy};
    }

    private static void drawCross(GuiGraphics g, Minecraft mc, int w, int h) {
        if (!ON[10]) return;
        int cx = w / 2; int cy = h / 2;
        int col = crossColor();
        if (chStyle == 0) {
            g.fill(cx - chGap - chSize, cy, cx - chGap, cy + 1, col);
            g.fill(cx + chGap, cy, cx + chGap + chSize, cy + 1, col);
            g.fill(cx, cy - chGap - chSize, cx + 1, cy - chGap, col);
            g.fill(cx, cy + chGap, cx + 1, cy + chGap + chSize, col);
        } else if (chStyle == 1) {
            g.fill(cx - 1, cy - 1, cx + 2, cy + 2, col);
        } else {
            int r = chSize + chGap;
            for (int a = 0; a < 360; a += 10) {
                double rad = Math.toRadians(a);
                int x = cx + (int) (Math.cos(rad) * r);
                int y = cy + (int) (Math.sin(rad) * r);
                g.fill(x, y, x + 1, y + 1, col);
            }
        }
    }
        private static int crossColor() {
        if (chColor == 1) return 0xFF55FF55;
        if (chColor == 2) return 0xFFFF5555;
        if (chColor == 3) return 0xFFFFFFFF;
        if (chColor == 4) return 0xFFFFFF55;
        return 0xFF55FFFF;
    }

    private static void drawSwing(GuiGraphics g, Minecraft mc, int w, int h) {
        if (!ON[11]) return;
        if (mc.player == null) return;
        if (!mc.player.swinging) return;
        int cx = w / 2; int cy = h / 2;
        int r = 22;
        for (int a = -40; a <= 40; a += 4) {
            double rad = Math.toRadians(a - 90);
            int x = cx + (int) (Math.cos(rad) * r);
            int y = cy + (int) (Math.sin(rad) * r);
            g.fill(x, y, x + 1, y + 1, 0xFF55FFFF);
        }
    }

    private static void drawTracers(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null) return;
        if (mc.level == null) return;
        int cx = w / 2; int cy = h / 2;
        for (Player p : mc.level.players()) {
            if (p == mc.player) continue;
            if (mc.player.distanceTo(p) > espRange) continue;
            int[] hd = proj(mc, p.getX(), p.getY() + p.getBbHeight() + 0.15, p.getZ(), w, h);
            if (hd == null) continue;
            double dx = hd[0] - cx; double dy = hd[1] - cy;
            double len = Math.sqrt(dx * dx + dy * dy);
            if (len < 10.0) continue;
            double nx = dx / len; double ny = dy / len;
            int x1 = (int) (cx + nx * 12); int y1 = (int) (cy + ny * 12);
            int x2 = (int) (cx + nx * 38); int y2 = (int) (cy + ny * 38);
            for (int i = 0; i <= 20; i++) {
                float t = i / 20.0f;
                int lx = (int) (x1 + (x2 - x1) * t);
                int ly = (int) (y1 + (y2 - y1) * t);
                g.fill(lx, ly, lx + 1, ly + 1, 0xFF55FFFF);
            }
            double perpX = -ny; double perpY = nx;
            drawLine(g, (int) (x2 + nx * 6), (int) (y2 + ny * 6), (int) (x2 + perpX * 5), (int) (y2 + perpY * 5), 0xFF55FFFF);
            drawLine(g, (int) (x2 + nx * 6), (int) (y2 + ny * 6), (int) (x2 - perpX * 5), (int) (y2 - perpY * 5), 0xFF55FFFF);
        }
    }

    private static void drawLine(GuiGraphics g, int x1, int y1, int x2, int y2, int col) {
        for (int i = 0; i <= 10; i++) {
            float t = i / 10.0f;
            int x = (int) (x1 + (x2 - x1) * t);
            int y = (int) (y1 + (y2 - y1) * t);
            g.fill(x, y, x + 1, y + 1, col);
        }
    }

    private static void drawRadar(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null) return;
        if (mc.level == null) return;
        int rx = 68; int ry = h - 68; int r = 52;
        g.fill(rx - r, ry - r, rx + r, ry + r, 0xAA101016);
        g.fill(rx - 1, ry - r, rx + 1, ry + r, 0x44FFFFFF);
        g.fill(rx - r, ry - 1, rx + r, ry + 1, 0x44FFFFFF);
        g.fill(rx - 2, ry - 2, rx + 2, ry + 2, 0xFF55FFFF);
        for (Player p : mc.level.players()) {
            if (p != mc.player) drawRadarDot(g, mc, p.getX(), p.getZ(), rx, ry, r, 0xFFFF5555, 2);
        }
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(50.0))) {
            if (e instanceof Player) continue;
            if (!e.isAlive()) continue;
            drawRadarDot(g, mc, e.getX(), e.getZ(), rx, ry, r, 0xFFFFAA55, 1);
        }
    }

    private static void drawRadarDot(GuiGraphics g, Minecraft mc, double wx, double wz, int rx, int ry, int r, int col, int size) {
        double dx = wx - mc.player.getX();
        double dz = wz - mc.player.getZ();
        if (Math.hypot(dx, dz) > 50.0) return;
        float yaw = (float) Math.toRadians(mc.player.getYRot());
        float sin = (float) Math.sin(yaw);
        float cos = (float) Math.cos(yaw);
        int px = rx + (int) ((-dx * cos - dz * sin) / 50.0 * r);
        int py = ry + (int) ((-dx * sin + dz * cos) / 50.0 * r);
        g.fill(px - size, py - size, px + size, py + size, col);
    }
        private static void drawTargetHud(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null) return;
        if (mc.level == null) return;
        Player near = null; double best = 20.0;
        for (Player p : mc.level.players()) {
            if (p == mc.player) continue;
            double d = mc.player.distanceTo(p);
            if (d < best) { best = d; near = p; }
        }
        if (near == null) return;
        int tx = w - 150; int ty = h - 60;
        g.fill(tx, ty, tx + 142, ty + 48, 0xCC15151A);
        g.fill(tx, ty, tx + 3, ty + 48, 0xFFFF5555);
        g.drawString(mc.font, near.getName().getString(), tx + 8, ty + 6, 0xFFFFFFFF, true);
        g.drawString(mc.font, String.format(Locale.ROOT, "HP: %.1f Dist: %.1fm", near.getHealth(), best), tx + 8, ty + 18, 0xFFAAAAAA, true);
        float ratio = near.getHealth() / Math.max(1.0f, near.getMaxHealth());
        g.fill(tx + 8, ty + 32, tx + 134, ty + 38, 0xFF333333);
        g.fill(tx + 8, ty + 32, tx + 8 + (int) (126 * ratio), ty + 38, 0xFF55FF55);
    }

    private static void drawEsp(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null) return;
        if (mc.level == null) return;
        for (Player p : mc.level.players()) {
            if (p == mc.player) continue;
            double dist = mc.player.distanceTo(p);
            if (dist > espRange) continue;
            if (dist < 0.5) continue;
            int[] hd = proj(mc, p.getX(), p.getY() + p.getBbHeight() + 0.15, p.getZ(), w, h);
            int[] ft = proj(mc, p.getX(), p.getY(), p.getZ(), w, h);
            if (hd == null) continue;
            if (ft == null) continue;
            int bh = Math.max(12, Math.abs(ft[1] - hd[1]));
            int bw = Math.max(10, bh / 2);
            int x1 = hd[0] - bw / 2; int x2 = hd[0] + bw / 2;
            g.fill(x1, hd[1], x1 + 4, hd[1] + 1, 0xFFFF5555);
            g.fill(x2 - 4, hd[1], x2, hd[1] + 1, 0xFFFF5555);
            g.fill(x1, ft[1] - 1, x1 + 4, ft[1], 0xFFFF5555);
            g.fill(x2 - 4, ft[1] - 1, x2, ft[1], 0xFFFF5555);
            String info = p.getName().getString() + " " + String.format(Locale.ROOT, "%.1fm", dist);
            g.drawString(mc.font, info, hd[0] - mc.font.width(info) / 2, hd[1] - 11, 0xFFFFFFFF, true);
        }
    }

    private static void useItemByName(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                String n = stack.getHoverName().getString().toLowerCase();
                if (n.contains(name.toLowerCase())) {
                    selectSlot(mc.player, i);
                    if (mc.gameMode != null) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    return;
                }
            }
        }
        if (mc.gui != null) mc.gui.getChat().addMessage(Component.literal("Item not found: " + name));
    }

    public static class Menu extends Screen {
        private int scrollOffset = 0;
        private int maxScroll = 0;

        public Menu() { super(Component.literal("Pups Visual")); }

        @Override
        protected void init() {
            int cw = 300; int bh = 20; int gap = 3; int rh = bh + gap;
            int total = 37 * rh + 20;
            maxScroll = Math.max(0, total - 300);
            if (scrollOffset > maxScroll) scrollOffset = maxScroll;
            if (scrollOffset < 0) scrollOffset = 0;
            int x = (this.width - cw) / 2;
            int startY = 40 - scrollOffset;
            int idx = 0;

            for (int i = 0; i < NAMES.length; i++) {
                final int fi = i;
                String lbl = (ON[fi] ? "[ON] " : "[OFF] ") + NAMES[fi];
                addBtn(x, startY + idx * rh, cw, bh, lbl, btn -> { flip(fi); btn.setMessage(Component.literal((ON[fi] ? "[ON] " : "[OFF] ") + NAMES[fi])); });
                idx++;
            }
                ddBtn(x, startY + idx * rh, cw, bh, "KA Range: " + fmt(kaRange), btn -> {
                if (kaRange >= 8.0) kaRange = 3.0; else if (kaRange >= 6.0) kaRange = 8.0; else if (kaRange >= 4.5) kaRange = 6.0; else kaRange = 4.5;
                btn.setMessage(Component.literal("KA Range: " + fmt(kaRange)));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "KA Target: " + tgtName(), btn -> {
                kaTarget = (kaTarget + 1) % 3; btn.setMessage(Component.literal("KA Target: " + tgtName()));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "KA FOV: " + (int) kaFov, btn -> {
                if (kaFov >= 360.0) kaFov = 180.0; else if (kaFov >= 180.0) kaFov = 90.0; else if (kaFov >= 90.0) kaFov = 60.0; else kaFov = 360.0;
                btn.setMessage(Component.literal("KA FOV: " + (int) kaFov));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "KA Mode: " + kaMode, btn -> {
                if (kaMode.equals("1.9")) kaMode = "1.8"; else kaMode = "1.9"; btn.setMessage(Component.literal("KA Mode: " + kaMode));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "KA Charge: " + fmt(kaCharge), btn -> {
                if (kaCharge >= 0.95) kaCharge = 0.7; else if (kaCharge >= 0.85) kaCharge = 1.0; else if (kaCharge >= 0.75) kaCharge = 0.9; else kaCharge = 0.8;
                btn.setMessage(Component.literal("KA Charge: " + fmt(kaCharge)));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "KA CPS: " + kaCps, btn -> {
                if (kaCps >= 20) kaCps = 8; else if (kaCps >= 16) kaCps = 20; else if (kaCps >= 12) kaCps = 16; else kaCps = 12;
                btn.setMessage(Component.literal("KA CPS: " + kaCps));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "KA Swing: " + (kaSwing ? "ON" : "OFF"), btn -> {
                kaSwing = !kaSwing; btn.setMessage(Component.literal("KA Swing: " + (kaSwing ? "ON" : "OFF")));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "KA Rot: " + (kaSmooth ? "Smooth" : "Instant"), btn -> {
                kaSmooth = !kaSmooth; btn.setMessage(Component.literal("KA Rot: " + (kaSmooth ? "Smooth" : "Instant")));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "CH Size: " + chSize, btn -> {
                if (chSize >= 8) chSize = 2; else if (chSize >= 6) chSize = 8; else if (chSize >= 4) chSize = 6; else chSize = 4;
                btn.setMessage(Component.literal("CH Size: " + chSize));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "CH Gap: " + chGap, btn -> {
                if (chGap >= 6) chGap = 2; else chGap += 2; btn.setMessage(Component.literal("CH Gap: " + chGap));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "CH Color: " + colName(), btn -> {
                chColor = (chColor + 1) % 5; btn.setMessage(Component.literal("CH Color: " + colName()));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "CH Style: " + styleName(), btn -> {
                chStyle = (chStyle + 1) % 3; btn.setMessage(Component.literal("CH Style: " + styleName()));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "FastEXP Radius: " + fmt(fastExpRadius), btn -> {
                if (fastExpRadius >= 24.0) fastExpRadius = 8.0; else if (fastExpRadius >= 16.0) fastExpRadius = 24.0; else fastExpRadius = 16.0;
                btn.setMessage(Component.literal("FastEXP Radius: " + fmt(fastExpRadius)));
            }); idx++;

            addBtn(x, startY + idx * rh, cw, bh, "Use Snowball", btn -> useItemByName("snowball")); idx++;
            addBtn(x, startY + idx * rh, cw, bh, "Use Wind Charge", btn -> useItemByName("wind_charge")); idx++;
            addBtn(x, startY + idx * rh, cw, bh, "Use Glow Dust", btn -> useItemByName("glowstone")); idx++;
            addBtn(x, startY + idx * rh, cw, bh, "Use Potion", btn -> useItemByName("potion")); idx++;
            addBtn(x, startY + idx * rh, cw, bh, "Use Powder Snow", btn -> useItemByName("powder_snow")); idx++;
            addBtn(x, startY + idx * rh, cw, bh, "Close [ESC]", btn -> this.onClose());
        }

        private void addBtn(int x, int y, int w, int h, String label, Button.OnPress onPress) {
            if (y < 36) return;
            if (y > 340) return;
            Button b = Button.builder(Component.literal(label), onPress).bounds(x, y, w, h).build();
            this.addRenderableWidget(b);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double hx, double vy) {
            scrollOffset -= (int) (vy * 25);
            if (scrollOffset > maxScroll) scrollOffset = maxScroll;
            if (scrollOffset < 0) scrollOffset = 0;
            this.rebuildWidgets();
            return true;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, this.width, this.height, 0x99000000);
            g.fill(0, 0, this.width, 34, 0xCC15151A);
            g.fill(0, 34, this.width, 36, 0xFF5AA0FF);
            g.drawString(this.font, "Pups Visual - Menu (scroll)", 10, 12, 0xFFFFFFFF, true);
            super.render(g, mx, my, delta);
        }

        @Override
        public boolean isPauseScreen() { return false; }

        private static String fmt(double v) { return String.format(Locale.ROOT, "%.1f", v); }
        private static String tgtName() { if (kaTarget == 0) return "All"; if (kaTarget == 1) return "Players"; return "Mobs"; }
        private static String colName() { if (chColor == 1) return "Green"; if (chColor == 2) return "Red"; if (chColor == 3) return "White"; if (chColor == 4) return "Yellow"; return "Cyan"; }
        private static String styleName() { if (chStyle == 1) return "Dot"; if (chStyle == 2) return "Circle"; return "Cross"; }
    }
}
