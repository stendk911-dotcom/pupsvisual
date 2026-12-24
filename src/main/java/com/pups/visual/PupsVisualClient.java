package com.pups.visual;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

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

    private static LivingEntity target = null;
    private static long lastHit = 0L;
    private static KeyMapping guiKey;
    private static KeyMapping menuKey;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final Map<String, Integer> binds = new HashMap<>();
    private static final Map<String, Boolean> bindState = new HashMap<>();
    private static final Map<String, Integer> itemBinds = new HashMap<>();
    private static final Map<String, Boolean> itemBindState = new HashMap<>();

    private static boolean both(boolean a, boolean b) {
        if (!a) return false;
        return b;
    }

    private static boolean either(boolean a, boolean b) {
        if (a) return true;
        return b;
    }

    private static KeyMapping reg(String n, KeyMapping.Category c) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pupsvisual." + n, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, c
        ));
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
        KeyMapping.Category cat = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("pupsvisual", "main")
        );
        guiKey = reg("clickgui", cat);
        menuKey = reg("minimenu", cat);

        ClientSendMessageEvents.ALLOW_CHAT.register(this::onChat);
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (guiKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new Menu());
            }
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new Menu());
            }

            if (client.player == null) return;
            if (client.level == null) return;

            long handle = client.getWindow().getWindow();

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

            if (both(ON[3], client.options != null)) {
                client.options.gamma().set(gammaValue);
            }
            if (both(ON[16], client.options != null)) {
                client.options.fov().set(Integer.valueOf(zoomFov));
            }
            if (ON[15]) {
                Vec3 mv = client.player.getDeltaMovement();
                if (Math.hypot(mv.x, mv.z) > 0.01) {
                    if (!client.player.isUsingItem()) {
                        if (client.player.getFoodData().getFoodLevel() > 6) {
                            client.player.setSprinting(true);
                        }
                    }
                }
            }
            if (ON[4]) {
                pullOrbs(client.level, client.player, fastExpRadius);
            }

            if (ON[17]) {
                target = findTarget(client);
                if (target != null) attackTarget(client, target);
            } else {
                target = null;
            }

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
                String wm = "Pups Visual v3.1";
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
                g.drawString(mc.font, "FPS: " + mc.getFps(), 6, hy, 0xFF55FFFF, true);
                hy += 11;
                g.drawString(mc.font, "Time: " + LocalTime.now().format(TIME_FMT), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
                g.drawString(mc.font, String.format(Locale.ROOT, "XYZ: %.1f %.1f %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ()), 6, hy, 0xFFFFFFFF, true);
                hy += 11;
            }
            if (ON[13]) {
                g.drawString(mc.font, String.format(Locale.ROOT, "Nether: %.1f %.1f",
                    mc.player.getX() / 8.0, mc.player.getZ() / 8.0), 6, hy, 0xFFFFAAFF, true);
                hy += 11;
            }
            if (ON[14]) {
                g.drawString(mc.font, "DayTime: " + (mc.level.getDayTime() % 24000), 6, hy, 0xFFFFFFAA, true);
                hy += 11;
            }
            if (ON[9]) {
                g.drawString(mc.font, "Armor: " + mc.player.getArmorValue(), 6, h - 48, 0xFF55FFFF, true);
            }
            if (ON[12]) {
                int sx = 6;
                int sy = h - 70;
                box(g, mc, "SPRINT", mc.player.isSprinting(), sx, sy);
                sx += 48;
                box(g, mc, "GROUND", mc.player.onGround(), sx, sy);
                sx += 48;
                box(g, mc, "CROUCH", mc.player.isCrouching(), sx, sy);
                sx += 48;
                box(g, mc, "USE", mc.player.isUsingItem(), sx, sy);
            }

            drawCross(g, mc, w, h);
            drawSwing(g, mc, w, h);
            if (ON[6]) drawTracers(g, mc, w, h);
            if (ON[7]) drawRadar(g, mc, w, h);
            if (ON[8]) drawTargetHud(g, mc, w, h);
            if (ON[5]) drawEsp(g, mc, w, h);

            if (ON[17]) {
                g.drawString(mc.font, "Attack Aura: ON", 6, h - 34, 0xFF55FF55, true);
            }
            if (ON[18]) {
                g.drawString(mc.font, "AirStuck: ON", 6, h - 22, 0xFFFF55FF, true);
            }
        });
    }

    private boolean onChat(String message) {
        if (message.startsWith(".bind")) {
            processBind(message);
            return false;
        }
        if (message.startsWith(".use ")) {
            useItemByName(message.substring(5).trim());
            return false;
        }
        return true;
    }

    private void processBind(String message) {
        String[] parts = message.split(" ");
        if (parts.length < 2) {
            msg("Usage: .bind add <module> <key>");
            return;
        }
        String action = parts[1].toLowerCase();
        if (action.equals("list")) {
            msg("Binds: " + binds.keySet() + " | Items: " + itemBinds.keySet());
            return;
        }
        if (action.equals("clear")) {
            binds.clear();
            itemBinds.clear();
            msg("All binds cleared");
            return;
        }
        if (action.equals("remove")) {
            if (parts.length < 3) {
                msg("Usage: .bind remove <name>");
                return;
            }
            String name = parts[2].toLowerCase().replace(" ", "");
            binds.remove(name);
            itemBinds.remove(name);
            msg("Removed: " + name);
            return;
        }
        if (!action.equals("add")) {
            msg("Usage: .bind add <module> <key>");
            return;
        }
        if (parts.length < 4) {
            msg("Usage: .bind add <module> <key>");
            return;
        }
        String keyName = parts[parts.length - 1];
        StringBuilder sb = new StringBuilder();
        for (int i = 2; i < parts.length - 1; i++) {
            sb.append(parts[i]);
            if (i < parts.length - 2) sb.append(" ");
        }
        String name = sb.toString().toLowerCase().replace(" ", "");
        int code = keyCodeFromName(keyName);
        if (code == GLFW.GLFW_KEY_UNKNOWN) {
        msg("Unknown key: " + keyName);
            return;
        }
        if (name.startsWith("item:")) {
            itemBinds.put(name.substring(5), code);
            msg("Bound item " + name.substring(5) + " to " + keyName);
        } else {
            binds.put(name, code);
            msg("Bound " + name + " to " + keyName);
        }
    }

    private void msg(String s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(s), false);
        }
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
        if (n.startsWith("mouse")) {
            try {
                return 1000 + Integer.parseInt(n.substring(5));
            } catch (Exception e) {
                return GLFW.GLFW_KEY_UNKNOWN;
            }
        }
        if (n.length() == 1) {
            char c = n.charAt(0);
            if (c >= 'a' && c <= 'z') return GLFW.GLFW_KEY_A + (c - 'a');
            if (c >= '0' && c <= '9') return GLFW.GLFW_KEY_0 + (c - '0');
        }
        if (n.startsWith("f")) {
            try {
                int f = Integer.parseInt(n.substring(1));
                if (f >= 1 && f <= 12) return GLFW.GLFW_KEY_F1 + (f - 1);
            } catch (Exception e) {
            }
        }
        return GLFW.GLFW_KEY_UNKNOWN;
    }

    private static boolean isBindPressed(long handle, int code) {
        if (code >= 1000) {
            return GLFW.glfwGetMouseButton(handle, code - 1000) == GLFW.GLFW_PRESS;
        }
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
            } catch (Throwable t2) {
            }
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
                    if (mc.gameMode != null) {
                        mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    }
                    return;
                }
            }
        }
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("Item not found: " + name), false);
        }
    }

    private static LivingEntity findTarget(Minecraft mc) {
        if (mc.player == null) return null;
        if (mc.level == null) return null;
        LivingEntity best = null;
        double bestDist = kaRange;
        Vec3 look = mc.player.getViewVector(1.0f).normalize();
        Vec3 eye = mc.player.getEyePosition();
        double halfFov = kaFov / 2.0;

        for (LivingEntity e : mc.level.getEntitiesOfClass(
                LivingEntity.class, mc.player.getBoundingBox().inflate(kaRange))) {
            if (e == mc.player) continue;
            if (e.isSpectator()) continue;
            if (!e.isAlive()) continue;
            if (kaTarget == 1) {
                if (!(e instanceof Player)) continue;
            }
            if (kaTarget == 2) {
                if (e instanceof Player) continue;
            }
            double d = mc.player.distanceTo(e);
            if (d > bestDist) continue;
            Vec3 to = e.getEyePosition().subtract(eye).normalize();
            double dot = look.dot(to);
            if (dot > 1.0) dot = 1.0;
            if (dot < -1.0) dot = -1.0;
            double angle = Math.toDegrees(Math.acos(dot));
            if (angle > halfFov) continue;
            if (!mc.player.hasLineOfSight(e)) continue;
            bestDist = d;
            best = e;
        }
        return best;
    }

    private static void attackTarget(Minecraft mc, LivingEntity t) {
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
            float sy = yd;
            if (sy > st) sy = st;
            if (sy < -st) sy = -st;
            float sp = pd;
            if (sp > st) sp = st;
            if (sp < -st) sp = -st;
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
            for (ExperienceOrb orb : level.getEntitiesOfClass(
                ExperienceOrb.class, player.getBoundingBox().inflate(radius))) {
            orb.setPos(
                orb.getX() + (player.getX() - orb.getX()) * pull,
                orb.getY() + (player.getY() + 0.4 - orb.getY()) * pull,
                orb.getZ() + (player.getZ() - orb.getZ()) * pull
            );
        }
    }

    private static void box(GuiGraphics g, Minecraft mc, String label, boolean on, int x, int y) {
        g.fill(x, y, x + 44, y + 18, on ? 0xCC2A5A3A : 0xCC1E1E24);
        g.drawString(mc.font, label, x + 4, y + 5, on ? 0xFF88FF88 : 0xFF888888, true);
    }
    private static void drawRadar(GuiGraphics g, Minecraft mc, int w, int h) {
    if (mc.player == null) return;
    if (mc.level == null) return;
    int rx = 68;
    int ry = h - 68;
    int r = 52;
    g.fill(rx - r, ry - r, rx + r, ry + r, 0xAA101016);
    g.fill(rx - 1, ry - r, rx + 1, ry + r, 0x44FFFFFF);
    g.fill(rx - r, ry - 1, rx + r, ry + 1, 0x44FFFFFF);
    g.fill(rx - 2, ry - 2, rx + 2, ry + 2, 0xFF55FFFF);
    for (Player p : mc.level.players()) {
        if (p != mc.player) {
            drawRadarDot(g, mc, p.getX(), p.getZ(), rx, ry, r, 0xFFFF5555, 2);
        }
    }
    for (LivingEntity e : mc.level.getEntitiesOfClass(
            LivingEntity.class, mc.player.getBoundingBox().inflate(50.0))) {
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
    Player near = null;
    double best = 20.0;
    for (Player p : mc.level.players()) {
        if (p == mc.player) continue;
        double d = mc.player.distanceTo(p);
        if (d < best) {
            best = d;
            near = p;
        }
    }
    if (near == null) return;
    int tx = w - 150;
    int ty = h - 60;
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
        int x1 = hd[0] - bw / 2;
        int x2 = hd[0] + bw / 2;
        g.fill(x1, hd[1], x1 + 4, hd[1] + 1, 0xFFFF5555);
        g.fill(x2 - 4, hd[1], x2, hd[1] + 1, 0xFFFF5555);
        g.fill(x1, ft[1] - 1, x1 + 4, ft[1], 0xFFFF5555);
        g.fill(x2 - 4, ft[1] - 1, x2, ft[1], 0xFFFF5555);
        String info = p.getName().getString() + " " + String.format(Locale.ROOT, "%.1fm", dist);
        g.drawString(mc.font, info, hd[0] - mc.font.width(info) / 2, hd[1] - 11, 0xFFFFFFFF, true);
    }
}
