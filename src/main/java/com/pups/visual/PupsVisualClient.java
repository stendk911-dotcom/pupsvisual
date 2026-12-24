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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class PupsVisualClient implements ClientModInitializer {

    public static final String[] NAMES = {
        "HUD","Watermark","ArrayList","Fullbright","FastEXP",
        "ESP","Tracers","Radar","TargetHUD","ArmorHUD",
        "Crosshair","SwingAnim","StatusHUD","Nether","WorldInfo",
        "AutoSprint","Zoom","Attack Aura"
    };

    public static final boolean[] ON = {
        true,true,true,false,false,
        false,false,false,false,false,
        true,true,false,true,false,
        false,false,false
    };

    public static double gammaValue = 100.0;
    public static double espRange = 60.0;
    public static double fastExpRadius = 8.0;
    public static int zoomFov = 35;
    public static double auraRange = 4.5;

    private static Player target = null;
    private static long lastHit = 0L;
    private static KeyMapping guiKey;
    private static KeyMapping menuKey;
    private static KeyMapping auraKey;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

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
        auraKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.attackaura.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, cat
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (guiKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new Menu());
            }
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new Menu());
            }
            while (auraKey.consumeClick()) {
                ON[17] = !ON[17];
            }
            if (client.player == null) return;
            if (client.level == null) return;

            if (ON[3]) {
                if (client.options != null) client.options.gamma().set(gammaValue);
            }
            if (ON[16]) {
                if (client.options != null) client.options.fov().set(Integer.valueOf(zoomFov));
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
        });

        HudRenderCallback.EVENT.register((g, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            if (mc.level == null) return;
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();

            if (ON[1]) {
                String wm = "Pups Visual v2.5";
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
            if (ON[9]) {
                g.drawString(mc.font, "Armor: " + mc.player.getArmorValue(), 6, h - 48, 0xFF55FFFF, true);
            }
            if (ON[12]) {
                int sx = 6; int sy = h - 70;
                box(g, mc, "SPRINT", mc.player.isSprinting(), sx, sy); sx += 48;
                box(g, mc, "GROUND", mc.player.onGround(), sx, sy); sx += 48;
                box(g, mc, "CROUCH", mc.player.isCrouching(), sx, sy); sx += 48;
                box(g, mc, "USE", mc.player.isUsingItem(), sx, sy);
            }

            int cx = w / 2; int cy = h / 2;
            if (ON[10]) {
                int sp = 4;
                if (ON[11]) {
                    if (mc.player.swinging) sp = 8;
                }
                int col = 0xFF55FFFF;
                g.fill(cx - sp - 4, cy, cx - sp, cy + 1, col);
                g.fill(cx + sp, cy, cx + sp + 4, cy + 1, col);
                g.fill(cx, cy - sp - 4, cx + 1, cy - sp, col);
                g.fill(cx, cy + sp, cx + 1, cy + sp + 4, col);
            }
             if (ON[5]) {
                for (Player p : mc.level.players()) {
                    if (p != mc.player) {
                        double dist = mc.player.distanceTo(p);
                        if (dist <= espRange) {
                            if (dist >= 0.5) {
                                int[] hd = proj(mc, p.getX(), p.getY() + p.getBbHeight() + 0.15, p.getZ(), w, h);
                                int[] ft = proj(mc, p.getX(), p.getY(), p.getZ(), w, h);
                                if (hd != null) {
                                    if (ft != null) {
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
                            }
                        }
                    }
                }
            }

            if (ON[6]) {
                for (Player p : mc.level.players()) {
                    if (p != mc.player) {
                        double dist = mc.player.distanceTo(p);
                        if (dist <= espRange) {
                            int[] hd = proj(mc, p.getX(), p.getY() + p.getBbHeight() + 0.15, p.getZ(), w, h);
                            if (hd != null) {
                                int steps = 25;
                                for (int i = 0; i <= steps; i++) {
                                    float t = i / (float) steps;
                                    int lx = (int) (w / 2 + (hd[0] - w / 2) * t);
                                    int ly = (int) (h + (hd[1] - h) * t);
                                    g.fill(lx, ly, lx + 1, ly + 1, 0xFF55FFFF);
                                }
                            }
                        }
                    }
                }
            }

            if (ON[7]) {
                int rx = 68; int ry = h - 68; int r = 52;
                g.fill(rx - r, ry - r, rx + r, ry + r, 0xAA101016);
                g.fill(rx - 1, ry - r, rx + 1, ry + r, 0x44FFFFFF);
                g.fill(rx - r, ry - 1, rx + r, ry + 1, 0x44FFFFFF);
                for (Player p : mc.level.players()) {
                    if (p != mc.player) {
                        double dx = p.getX() - mc.player.getX();
                        double dz = p.getZ() - mc.player.getZ();
                        if (Math.hypot(dx, dz) <= 50.0) {
                            float yaw = (float) Math.toRadians(mc.player.getYRot());
                            float sin = (float) Math.sin(yaw);
                            float cos = (float) Math.cos(yaw);
                            int px = rx + (int) ((-dx * cos - dz * sin) / 50.0 * r);
                            int py = ry + (int) ((-dx * sin + dz * cos) / 50.0 * r);
                            g.fill(px - 2, py - 2, px + 2, py + 2, 0xFFFF5555);
                        }
                    }
                }
            }

            if (ON[8]) {
                Player near = null;
                double best = 20.0;
           for (Player p : mc.level.players()) {
                    if (p != mc.player) {
                        double d = mc.player.distanceTo(p);
                        if (d < best) { best = d; near = p; }
                    }
                }
                if (near != null) {
                    int tx = w - 150; int ty = h - 60;
                    g.fill(tx, ty, tx + 142, ty + 48, 0xCC15151A);
                    g.fill(tx, ty, tx + 3, ty + 48, 0xFFFF5555);
                    g.drawString(mc.font, near.getName().getString(), tx + 8, ty + 6, 0xFFFFFFFF, true);
                    g.drawString(mc.font, String.format(Locale.ROOT, "HP: %.1f Dist: %.1fm", near.getHealth(), best), tx + 8, ty + 18, 0xFFAAAAAA, true);
                    float ratio = near.getHealth() / Math.max(1.0f, near.getMaxHealth());
                    g.fill(tx + 8, ty + 32, tx + 134, ty + 38, 0xFF333333);
                    g.fill(tx + 8, ty + 32, tx + 8 + (int) (126 * ratio), ty + 38, 0xFF55FF55);
                }
            }

            if (ON[17]) {
                g.drawString(mc.font, "Attack Aura: ON (R)", 6, h - 34, 0xFF55FF55, true);
            }
        });
    }

    private static Player findTarget(Minecraft client) {
        if (client.player == null) return null;
        if (client.level == null) return null;
        Player closest = null;
        double closestDist = auraRange;
        for (Player p : client.level.players()) {
            if (p == client.player) continue;
            if (p.isSpectator()) continue;
            if (!p.isAlive()) continue;
            double d = client.player.distanceTo(p);
            if (d < closestDist) {
                closestDist = d;
                closest = p;
            }
        }
        return closest;
    }

    private static void attackTarget(Minecraft client, Player t) {
        if (client.player == null) return;
        if (client.gameMode == null) return;
        long now = System.currentTimeMillis();
        if (now - lastHit < 100L) return;
        client.gameMode.attack(client.player, t);
        client.player.swing(InteractionHand.MAIN_HAND);
        lastHit = now;
    }

    private static void pullOrbs(Level level, Player player, double radius) {
        double pull = 0.45;
        for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, player.getBoundingBox().inflate(radius))) {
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

    public static class Menu extends Screen {
        public Menu() {
            super(Component.literal("Pups Visual"));
        }
        @Override
        protected void init() {
            int cw = 145;
            int bh = 20;
            int gap = 3;
            int rh = bh + gap;
            int pw = 457;
            int px = (this.width - pw) / 2;
            int py = Math.max(10, (this.height - 220) / 2 - 10);
            int sx = px + 8;
            int sy = py + 28;

            for (int i = 0; i < NAMES.length; i++) {
                final int idx = i;
                String lbl = (ON[idx] ? "[ON] " : "[OFF] ") + NAMES[idx];
                Button b = Button.builder(Component.literal(lbl), btn -> {
                    flip(idx);
                    btn.setMessage(Component.literal((ON[idx] ? "[ON] " : "[OFF] ") + NAMES[idx]));
                }).bounds(sx + (idx % 3) * (cw + gap), sy + (idx / 3) * rh, cw, bh).build();
                this.addRenderableWidget(b);
            }

            Button close = Button.builder(Component.literal("Close [ESC]"), btn -> this.onClose())
                .bounds(sx + cw + gap, sy + 6 * rh + 6, cw, bh).build();
            this.addRenderableWidget(close);
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, this.width, this.height, 0x99000000);
            int pw = 457;
            int ph = 210;
            int px = (this.width - pw) / 2;
            int py = Math.max(10, (this.height - ph) / 2 - 10);
            g.fill(px - 6, py - 6, px + pw + 6, py + ph + 6, 0xEE15151A);
            g.fill(px - 6, py - 6, px + pw + 6, py + 20, 0xFF23232A);
            g.fill(px - 6, py - 6, px + 4, py + 20, 0xFF5AA0FF);
            g.drawString(this.font, "Pups Visual - Menu", px + 6, py, 0xFFFFFFFF, true);
            super.render(g, mx, my, delta);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
