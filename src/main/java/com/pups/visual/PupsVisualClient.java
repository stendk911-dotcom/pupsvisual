package com.pups.visual;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.Camera;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class PupsVisualClient implements ClientModInitializer {

    private static final int[] RADAR_RINGS = {17, 34, 52};

    public static final String[] NAMES = {
        "ХУД", "Водяной знак", "Список модулей", "Полная яркость", "Поиск опыта",
        "Подсветка сущностей", "Лучи", "Радар", "ХУД цели", "Прицел",
        "Анимация удара", "Attack Aura", "Аир-стак", "Помощник сервера",
        "Триггер-бот", "Аим-ассист", "Мейс-хелпер", "Клавиши", "Счётчик сущностей", "Быстрый опыт", "Tags", "Auto Swap", "Arrows", "Optimizer", "Aspect Ratio", "Solar Manta"
    };

    public static final boolean[] ON = {
        true, true, true, false, false,
        false, false, true, false, true,
        true, false, false, true, false, false, false, false, false, false, false, false, false, false, false, false
    };

    public static double gammaValue = 100.0;
    public static double espRange = 60.0;
    public static double fastExpRadius = 8.0;
    public static double kaRange = 4.5;
    public static boolean kaCritOnly = true;
    public static boolean tagsEnabled = false;
    public static boolean autoSwapEnabled = false;

    // Quick AutoSwap from the supplied standalone module (G by default).
    // Mode 0 selects a named sphere; mode 1 selects a totem.
    private static KeyMapping quickSwapKey;
    private static int quickSwapMode = 0;
    private static String quickSphereName = "Сфера";

    // Animated aspect-ratio presets. A render mixin must consume
    // getProjectionStretch() to alter the actual world projection.
    private static KeyMapping aspectRatioKey;
    private static final String[] ASPECT_PRESET_NAMES = {
        "21:9", "16:9", "16:10", "4:3", "5:4", "1:1", "9:16", "Custom"
    };
    private static final float[] ASPECT_PRESET_VALUES = {
        21.0f / 9.0f, 16.0f / 9.0f, 16.0f / 10.0f, 4.0f / 3.0f,
        5.0f / 4.0f, 1.0f, 9.0f / 16.0f, 4.0f / 3.0f
    };
    private static int aspectPreset = 3;
    private static float customAspectRatio = 16.0f / 9.0f;
    private static float currentAspectRatio = -1.0f;
    private static long aspectLastUpdateNanos = 0L;
    private static String lastHeldCategory = "";
    public static int autoSwapMode = 0; // 0 same category, 1 swords, 2 totem, 3 pearls, 4 shield, 5 talisman/sphere, 6 any
    public static boolean autoMace = false;
    public static boolean maxMaceDamage = false;
    public static boolean maceDamageBoost = true;
    public static boolean maceAutoEquip = true;
    public static boolean maceKeepAfterFall = false;
    public static boolean maceAssistAuraAim = true;
    public static boolean maceClearObstacles = true;
    private static boolean maceLaunchRequested = false;
    private static long maceLaunchDeadline = 0L;
    private static float maceSavedPitch = 0.0f;
    private static int maceWindSlot = -1;
    private static int previousMaceSlot = -1;
    private static boolean maceSlotSelected = false;
    public static int chSize = 4;
    public static int chGap = 4;
    public static int chColor = 0;
    public static int chStyle = 0;
    public static int swingSize = 22;
    public static double radarRange = 50.0;
    public static int arrowsDistance = 82;
    public static int arrowsSize = 9;
    public static boolean optimizerParticles = true;
    public static boolean optimizerFoliage = false, optimizerGrass = false, optimizerFlowers = false, optimizerGrowth = false;
    private static boolean optimizerApplied = false;
    private static Object previousParticleStatus = null;
    private static final double PVP_ASSIST_RANGE = 3.0;
    private static final float PVP_ASSIST_SMOOTHING = 0.68f;
    private static final float AIM_DEADZONE = 0.12f;
    private static Player lockedPvPTarget = null;
    public static boolean triggerAutoAttack = true;
    private static String triggerTrainerStatus = "No player nearby";
    public static boolean hudFps = true, hudTime = true, hudCoords = true;
    public static boolean hudSpeed = true, hudDirection = true;
    public static boolean espPlayers = true, espMobs = true;
    public static int visualColor = 0xFF55FFFF;

    private static final Set<String> FRIENDS = new TreeSet<>();
    private static Path friendsFile() { return FabricLoader.getInstance().getConfigDir().resolve("pupsvisual-friends.txt"); }

    // Local launcher-style profiles (names only; no passwords or Microsoft credentials).
    private static final List<String> LOCAL_PROFILES = new java.util.ArrayList<>();
    private static String activeLocalProfile = "";
    private static Path profilesFile() { return FabricLoader.getInstance().getGameDir().resolve("offline_profiles.txt"); }
    private static Path activeProfileFile() { return FabricLoader.getInstance().getGameDir().resolve("active_offline_profile.txt"); }
    private static Path legacyProfilesFile() { return FabricLoader.getInstance().getConfigDir().resolve("pupsvisual-accounts.txt"); }
    private static Path legacyActiveProfileFile() { return FabricLoader.getInstance().getConfigDir().resolve("pupsvisual-active-account.txt"); }

    private static void loadLocalProfiles() {
        LOCAL_PROFILES.clear();
        try {
            Path sourceProfiles = Files.exists(profilesFile()) ? profilesFile() : legacyProfilesFile();
            if (Files.exists(sourceProfiles)) {
                for (String line : Files.readAllLines(sourceProfiles)) {
                    String name = line.trim();
                    if (name.matches("[A-Za-z0-9_]{3,16}") && !LOCAL_PROFILES.contains(name)) LOCAL_PROFILES.add(name);
                }
            }
            Path sourceActive = Files.exists(activeProfileFile()) ? activeProfileFile() : legacyActiveProfileFile();
            if (Files.exists(sourceActive)) activeLocalProfile = Files.readString(sourceActive).trim();
            if (!LOCAL_PROFILES.contains(activeLocalProfile)) activeLocalProfile = LOCAL_PROFILES.isEmpty() ? "" : LOCAL_PROFILES.get(0);
            // Migrate old client-config storage to a plain game-directory profile list.
            if (!sourceProfiles.equals(profilesFile()) || !sourceActive.equals(activeProfileFile())) saveLocalProfiles();
        } catch (Exception ignored) { }
    }

    private static void saveLocalProfiles() {
        try {
            Files.createDirectories(profilesFile().getParent());
            Files.write(profilesFile(), LOCAL_PROFILES);
            Files.writeString(activeProfileFile(), activeLocalProfile == null ? "" : activeLocalProfile);
        } catch (Exception e) { msg("Не удалось сохранить локальные профили"); }
    }

    /** Applies a local/offline identity to the current client session.
     * This works on offline-mode servers only; online-mode servers require Microsoft auth.
     */
    private static boolean applyLocalProfile(String name) {
        if (name == null || !name.matches("[A-Za-z0-9_]{3,16}")) return false;
        try {
            Minecraft mc = Minecraft.getInstance();
            Class<?> userClass = Class.forName("net.minecraft.client.User");
            java.util.UUID offlineUuid = java.util.UUID.nameUUIDFromBytes(
                ("OfflinePlayer:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Object user = null;
            for (java.lang.reflect.Constructor<?> ctor : userClass.getDeclaredConstructors()) {
                Class<?>[] types = ctor.getParameterTypes();
                Object[] args = new Object[types.length];
                int stringIndex = 0;
                boolean supported = true;
                for (int i = 0; i < types.length; i++) {
                    Class<?> type = types[i];
                    if (type == String.class) {
                        args[i] = switch (stringIndex++) {
                            case 0 -> name;
                            case 1 -> offlineUuid.toString();
                            case 2 -> "";
                            default -> "";
                        };
                    } else if (type == java.util.Optional.class) {
                        args[i] = java.util.Optional.empty();
                    } else if (type == java.util.UUID.class) {
                        args[i] = offlineUuid;
                    } else if (type.isEnum()) {
                        Object[] constants = type.getEnumConstants();
                        Object chosen = constants.length == 0 ? null : constants[0];
                        for (Object constant : constants) {
                            if (constant.toString().equalsIgnoreCase("LEGACY")) { chosen = constant; break; }
                        }
                        args[i] = chosen;
                    } else {
                        supported = false;
                        break;
                    }
                }
                if (!supported || stringIndex == 0) continue;
                try {
                    ctor.setAccessible(true);
                    user = ctor.newInstance(args);
                    break;
                } catch (ReflectiveOperationException ignored) { }
            }
            if (user == null) return false;
            for (Class<?> c = mc.getClass(); c != null; c = c.getSuperclass()) {
                for (java.lang.reflect.Field field : c.getDeclaredFields()) {
                    if (field.getType() == userClass) {
                        field.setAccessible(true);
                        field.set(mc, user);
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) { }
        return false;
    }

    private static String randomLocalName() {
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        String candidate;
        do { candidate = "Pups" + random.nextInt(100000, 1000000); }
        while (LOCAL_PROFILES.contains(candidate));
        return candidate;
    }
    private static void loadFriends() {
        try { if (Files.exists(friendsFile())) { FRIENDS.clear(); for (String line : Files.readAllLines(friendsFile())) if (line.matches("[A-Za-z0-9_]{1,16}")) FRIENDS.add(line.toLowerCase(Locale.ROOT)); } } catch (Exception ignored) {}
    }
    private static void saveFriends() {
        try { Files.createDirectories(friendsFile().getParent()); Files.write(friendsFile(), FRIENDS); } catch (Exception e) { msg("Не удалось сохранить друзей"); }
    }
    private static boolean isFriend(LivingEntity e) {
        return e instanceof Player player && FRIENDS.contains(player.getName().getString().toLowerCase(Locale.ROOT));
    }
    private static LivingEntity target = null;
    private static LivingEntity aimGuideTarget = null;
    private static LivingEntity triggerGuideTarget = null;
    private static float aimGuideX = -1.0f, aimGuideY = -1.0f;
    private static boolean aimGuideVisible = false;
    private static KeyMapping guiKey;
    private static KeyMapping menuKey;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final Map<String, Integer> binds = new HashMap<>();
    private static final Map<String, Boolean> bindState = new HashMap<>();
    private static final Map<String, Integer> itemBinds = new HashMap<>();
    private static final Map<String, Boolean> itemBindState = new HashMap<>();
    private static final Map<String, Integer> serverBinds = new HashMap<>();
    private static final Map<String, Boolean> serverBindState = new HashMap<>();
    private static boolean xWasDown = false;
    private static final AirStuck airStuck = new AirStuck();
    private static int nearbyOrbCount = 0;
    private static int orbCounterTicks = 0;
    private static int cachedEntityPlayers = 0, cachedEntityMobs = 0;
    private static List<LivingEntity> cachedVisualEntities = List.of();
    private static int visualCacheTicks = 0;
    private static int entityCounterTicks = 0;

    // Camera projection is prepared once per HUD frame instead of allocating
    // several Vec3 objects and recalculating FOV for every entity/feature.
    private static double cameraX, cameraY, cameraZ;
    private static double forwardX, forwardY, forwardZ;
    private static double rightX, rightY, rightZ;
    private static double upX, upY, upZ;
    private static double projectionScale;
    private static int renderWidth, renderHeight;
    private static int waitingBindIndex = -1;
    private static String waitingItemBindName = null;
    private static String waitingServerBindName = null;
    private static final String[] SERVER_ITEMS = {
        "дезориентация", "явная пыль", "снежок", "заряд ветра", "трапка", "эндер жемчуг",
        "божья аура", "пласт", "огненный смерч", "взрывная трапка", "обычная трапка",
        "стан", "взрывная штучка", "ком снега"
    };
    private static final String[] SHORT_NAMES = {
        "HUD", "Watermark", "Module List", "Fullbright", "XP Finder",
        "ESP", "Tracers", "Radar", "Target HUD", "Crosshair",
        "Swing Animation", "Attack Aura", "Air Stuck", "Server Helper",
        "TriggerBot", "Aim Assist", "Mace Helper", "Keystrokes", "Entity Counter", "Fast XP", "Tags", "Auto Swap", "Arrows", "Optimizer", "Aspect Ratio", "Solar Manta"
    };

    private static KeyMapping reg(String n, KeyMapping.Category c) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pupsvisual." + n, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, c
        ));
    }

    public static void flip(int i) {
        ON[i] = !ON[i];
        Minecraft mc = Minecraft.getInstance();
        if (i == 20) tagsEnabled = ON[20];
        if (i == 21) autoSwapEnabled = ON[21];
        if (i == 23) applyOptimizer(ON[23]);
        if (i == 16 && !ON[16]) {
            cancelMaceLaunch(mc, true);
            if (mc.player != null && maceSlotSelected && previousMaceSlot >= 0 && !maceKeepAfterFall)
                selectSlot(mc.player, previousMaceSlot);
            maceSlotSelected = false;
            previousMaceSlot = -1;
        }
        if (mc.options == null) return;
        if (i == 3) mc.options.gamma().set(ON[3] ? gammaValue : 1.0);
    }

    @Override
    public void onInitializeClient() {
        KeyMapping.Category cat = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("pupsvisual", "main")
        );
        guiKey = reg("clickgui", cat);
        menuKey = reg("minimenu", cat);
        quickSwapKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pupsvisual.quickswap", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, cat
        ));
        aspectRatioKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.pupsvisual.aspectratio", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, cat
        ));
        ClientSendMessageEvents.ALLOW_CHAT.register(this::onChat);
        loadFriends();
        loadLocalProfiles();
        if (!activeLocalProfile.isEmpty()) applyLocalProfile(activeLocalProfile);
        PupsModuleRewrites.initialize();
        SolarMantaRenderer.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (quickSwapKey.consumeClick()) quickSwapSelectedItem(client);
            while (aspectRatioKey.consumeClick()) {
                if (ON[24]) {
                    aspectPreset = (aspectPreset + 1) % ASPECT_PRESET_NAMES.length;
                    if (client.player != null)
                        client.player.displayClientMessage(Component.literal("Aspect Ratio: " + getAspectPresetName()), true);
                }
            }
            updateAspectRatio(client);
            // Replace the vanilla title screen with the PupsVisual branded menu.
            if (client.screen instanceof net.minecraft.client.gui.screens.TitleScreen) {
                client.setScreen(new BrandMainMenu());
            }
            while (guiKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new Menu());
            }
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new Menu());
            }
            if (client.player == null || client.level == null) {
                airStuck.tick(false, null);
                lockedPvPTarget = null;
                cachedVisualEntities = List.of();
                visualCacheTicks = 0;
                projectionScale = 0.0;
                return;
            }

            // Shared, throttled entity snapshot for ESP/radar/tags/arrows/counter.
            // Do not scan the world when none of these features is active.
            boolean needVisualEntities = ON[5] || ON[6] || ON[7] || ON[18]
                    || (ON[20] && tagsEnabled) || ON[22];
            if (!needVisualEntities) {
                cachedVisualEntities = List.of();
                cachedEntityPlayers = 0;
                cachedEntityMobs = 0;
                visualCacheTicks = 0;
            } else if (++visualCacheTicks >= 8 || cachedVisualEntities.isEmpty()) {
                visualCacheTicks = 0;
                double visualRadius = 8.0;
                if (ON[5] || ON[6] || ON[18] || (ON[20] && tagsEnabled))
                    visualRadius = Math.max(visualRadius, espRange);
                if (ON[7]) visualRadius = Math.max(visualRadius, radarRange);
                if (ON[22]) visualRadius = Math.max(visualRadius, 64.0);
                // All built-in visual features work within 64 blocks. A larger
                // world query only adds CPU cost and creates unnecessary objects.
                visualRadius = Math.min(64.0, visualRadius);
                cachedVisualEntities = List.copyOf(client.level.getEntitiesOfClass(
                        LivingEntity.class, client.player.getBoundingBox().inflate(visualRadius),
                        entity -> entity != client.player && entity.isAlive()));
                if (ON[18]) {
                    cachedEntityPlayers = 0;
                    cachedEntityMobs = 0;
                    for (LivingEntity entity : cachedVisualEntities) {
                        if (entity instanceof Player) cachedEntityPlayers++;
                        else cachedEntityMobs++;
                    }
                }
            }

            for (Map.Entry<String, Integer> e : binds.entrySet()) {
                boolean pressed = isBindPressed(e.getValue());
                boolean was = bindState.getOrDefault(e.getKey(), false);
                if (pressed) {
                    if (!was) toggleModule(e.getKey());
                }
                bindState.put(e.getKey(), pressed);
            }
            for (Map.Entry<String, Integer> e : itemBinds.entrySet()) {
                boolean pressed = client.screen == null && isBindPressed(e.getValue());
                boolean was = itemBindState.getOrDefault(e.getKey(), false);
                if (pressed) {
                    if (!was) useItemByName(e.getKey());
                }
                itemBindState.put(e.getKey(), pressed);
            }

            if (autoSwapEnabled && client.screen == null) updateAutoSwap(client);
            for (Map.Entry<String, Integer> e : serverBinds.entrySet()) {
                boolean pressed = client.screen == null && isBindPressed(e.getValue());
                boolean was = serverBindState.getOrDefault(e.getKey(), false);
                if (pressed && !was && client.getConnection() != null) {
                    client.getConnection().sendCommand(e.getKey());
                }
                serverBindState.put(e.getKey(), pressed);
            }
            if (ON[3]) {
                if (client.options != null) client.options.gamma().set(gammaValue);
            }
            if (ON[4]) {
                // XP counter is intentionally throttled: entity queries are not needed every tick.
                if (++orbCounterTicks >= 5) {
                    orbCounterTicks = 0;
                    nearbyOrbCount = countNearbyOrbs(client.level, client.player, fastExpRadius);
                }
            } else {
                nearbyOrbCount = 0;
                orbCounterTicks = 0;
            }
            // Fast XP: only while holding the use key, with bottles already in hand.
            if (ON[19] && client.screen == null && client.gameMode != null && client.options.keyUse.isDown()) {
                for (InteractionHand hand : InteractionHand.values()) {
                    if (client.player.getItemInHand(hand).is(Items.EXPERIENCE_BOTTLE)) {
                        client.gameMode.useItem(client.player, hand);
                        break;
                    }
                }
            }
            // Entity counter reuses the shared snapshot instead of performing
            // another independent world query every ten ticks.
            if (!ON[18]) {
                cachedEntityPlayers = 0;
                cachedEntityMobs = 0;
            }
            target = null;
            if (client.hitResult instanceof EntityHitResult aimedHit
                    && aimedHit.getEntity() instanceof LivingEntity aimedEntity
                    && aimedEntity != client.player && aimedEntity.isAlive()) {
                target = aimedEntity;
            }
            triggerGuideTarget = null;
            if (client.screen == null) {
                if (ON[11]) {
                    target = findTarget(client);
                    // Free mode: do not touch camera yaw/pitch and do not require
                    // the target to be under the crosshair. Attack the nearest valid
                    // entity in range; the server still applies its own hit validation.
                    aimGuideTarget = null;
                    aimGuideVisible = false;
                    if (target != null) attackAuraTarget(client, target);
                }
                if (ON[14] || ON[15]) runPvPAssist(client);
                else {
                    triggerGuideTarget = null;
                    triggerTrainerStatus = "PvPAssist disabled";
                    if (!ON[11]) { aimGuideTarget = null; aimGuideVisible = false; }
                }
                if (ON[16]) {
                    updateMaceHelper(client);
                    updateMaceSelection(client);
                } else {
                    cancelMaceLaunch(client, false);
                }
            } else {
                aimGuideTarget = null;
                aimGuideVisible = false;
            }

            // AirStuck: compatible adaptation of the supplied Shard fall-freeze logic.
            airStuck.tick(ON[12], client.player);
        });

        HudRenderCallback.EVENT.register((g, tick) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            if (mc.level == null) return;
            int w = mc.getWindow().getGuiScaledWidth();
            int h = mc.getWindow().getGuiScaledHeight();
            prepareProjection(mc, w, h);

            if (ON[1]) {
                String wm = "Pups Visual v4.2";
                int tw = mc.font.width(wm);
                g.fill(4, 4, 18 + tw, 20, 0xCC15151A);
                g.fill(4, 4, 6, 20, visualColor);
                g.drawString(mc.font, wm, 10, 8, 0xFFFFFFFF, true);
            }
            if (ON[16]) {
                String maceStatus = maceLaunchRequested ? "MACE  /  AIMING" : maceSlotSelected ? "MACE  /  READY" : "MACE  /  ACTIVE";
                int mw = mc.font.width(maceStatus);
                int my = h - 34;
                g.fill(w - mw - 18, my - 3, w - 5, my + 12, 0xBB11141E);
                g.fill(w - mw - 18, my - 3, w - 5, my - 2, 0xFFA78BFA);
                g.drawString(mc.font, maceStatus, w - mw - 12, my, 0xFFFFFFFF, true);
            }
            if (ON[2]) {
                int ay = 4;
                for (int i = 0; i < NAMES.length; i++) {
                    if (ON[i]) {
                        int tw = mc.font.width(NAMES[i]);
                        g.fill(w - tw - 10, ay, w - 4, ay + 11, 0xAA15151A);
                        g.fill(w - 5, ay, w - 4, ay + 11, visualColor);
                        g.drawString(mc.font, NAMES[i], w - tw - 8, ay + 2, 0xFFDDDDDD, true);
                        ay += 12;
                    }
                }
            }
            int hy = 26;
            if (ON[0]) {
                if (hudFps) { g.drawString(mc.font, "ФПС: " + mc.getFps(), 6, hy, 0xFF55FFFF, true); hy += 11; }
                if (hudTime) { g.drawString(mc.font, "Время: " + LocalTime.now().format(TIME_FMT), 6, hy, 0xFFFFFFFF, true); hy += 11; }
                if (hudCoords) { g.drawString(mc.font, String.format(Locale.ROOT, "Координаты: %.1f %.1f %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ()), 6, hy, 0xFFFFFFFF, true); hy += 11; }
            }
            if (ON[0]) {
                if (hudSpeed) {
                    Vec3 velocity = mc.player.getDeltaMovement();
                    double speed = Math.hypot(velocity.x, velocity.z) * 20.0;
                    g.drawString(mc.font, String.format(Locale.ROOT, "Скорость: %.2f б/с", speed), 6, hy, visualColor, true);
                    hy += 11;
                }
                if (hudDirection) {
                    String[] dirs = {"Юг", "Запад", "Север", "Восток"};
                    int dir = Math.floorMod((int)Math.floor(mc.player.getYRot() / 90.0 + 0.5), 4);
                    g.drawString(mc.font, "Направление: " + dirs[dir], 6, hy, 0xFFFFFFFF, true);
                }
            }
            if (ON[4]) g.drawString(mc.font, "XP рядом: " + nearbyOrbCount, 6, h - 10, 0xFF55DDAA, true);
            if (ON[9]) drawCross(g, w, h);
            if (ON[10]) drawSwing(g, mc, w, h);
            if (ON[17]) drawKeystrokes(g, mc, w, h);
            if (ON[18]) drawEntityCounter(g, mc, w);
            if (ON[20] && tagsEnabled) drawPlayerTags(g, mc, w, h);
            if (ON[22]) drawArrows(g, mc, w, h);
            if (ON[7]) drawRadar(g, mc, w, h);
            if (ON[6]) drawTracers(g, mc, w, h);
            if (ON[5]) drawEsp(g, mc, w, h);
            if (ON[8]) drawTargetHud(g, mc, w, h);
            if (ON[15] || ON[11]) drawAimGuide(g, mc, w, h);
            if (ON[11]) g.drawString(mc.font, "Attack Aura: ВКЛ", 6, h - 34, 0xFF55FF55, true);
            if (ON[12]) g.drawString(mc.font, "Аир-стак [X]: ВКЛ", 6, h - 22, 0xFFFF55FF, true);
            if (ON[14]) g.drawString(mc.font, "Trigger Trainer: " + triggerTrainerStatus, 6, h - 46, 0xFFFFAA55, true);
            if (ON[15]) g.drawString(mc.font, "Aim Assist: ВКЛ (3 блока, быстрый)", 6, h - 58, 0xFF55FFFF, true);
        });
    }

    private boolean onChat(String message) {
        if (!PupsModuleRewrites.handleChat(message)) return false;
        if (message.equals(".friend") || message.startsWith(".friend ")) {
            String[] args = message.trim().split("\\s+");
            if (args.length == 2 && args[1].equalsIgnoreCase("list")) {
                msg("Друзья: " + (FRIENDS.isEmpty() ? "нет" : String.join(", ", FRIENDS)));
            } else if (args.length == 3 && args[2].matches("[A-Za-z0-9_]{1,16}")) {
                String name = args[2].toLowerCase(Locale.ROOT);
                if (args[1].equalsIgnoreCase("add")) { FRIENDS.add(name); saveFriends(); msg("Друг добавлен: " + args[2]); }
                else if (args[1].equalsIgnoreCase("remove") || args[1].equalsIgnoreCase("del")) { FRIENDS.remove(name); saveFriends(); msg("Друг удалён: " + args[2]); }
                else msg("Использование: .friend add/remove <ник>");
            } else msg("Использование: .friend add/remove <ник> или .friend list");
            return false;
        }
        if (message.equals(".serverbind") || message.startsWith(".serverbind ")) {
            String[] parts = message.trim().split("\\s+", 4);
            if (parts.length == 2 && parts[1].equalsIgnoreCase("list")) {
                msg("Серверные бинды: " + serverBinds);
            } else if (parts.length == 2 && parts[1].equalsIgnoreCase("clear")) {
                serverBinds.clear(); serverBindState.clear(); msg("Серверные бинды удалены");
            } else if (parts.length == 3 && parts[1].equalsIgnoreCase("remove")) {
                String cmd = parts[2].replaceFirst("^/", "");
                serverBinds.remove(cmd); serverBindState.remove(cmd); msg("Бинд удалён");
            } else if (parts.length == 4 && parts[1].equalsIgnoreCase("add")) {
                int key = keyCodeFromName(parts[2]);
                String cmd = parts[3].replaceFirst("^/", "").trim();
                if (key == GLFW.GLFW_KEY_UNKNOWN || cmd.isEmpty()) msg("Неверная клавиша или команда");
                else { serverBinds.put(cmd, key); serverBindState.put(cmd, false); msg("Бинд: " + parts[2] + " → /" + cmd); }
            } else msg(".serverbind add <клавиша> <команда> | list | remove <команда> | clear");
            return false;
        }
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
        if (parts.length < 2) { msg("Использование: .bind add <module> <key>"); return; }
        String action = parts[1].toLowerCase();
        if (action.equals("list")) {
            msg("Привязки: " + binds.keySet() + " | Предметы: " + itemBinds.keySet());
            return;
        }
        if (action.equals("clear")) {
            binds.clear(); itemBinds.clear(); bindState.clear(); itemBindState.clear(); msg("Все привязки удалены");
            return;
        }
        if (action.equals("remove")) {
            if (parts.length < 3) { msg("Usage: .bind remove <name>"); return; }
            String name = parts[2].toLowerCase().replace(" ", "");
            binds.remove(name); itemBinds.remove(name); msg("Удалена привязка: " + name);
            return;
        }
        if (!action.equals("add")) { msg("Использование: .bind add <module> <key>"); return; }
        if (parts.length < 4) { msg("Использование: .bind add <module> <key>"); return; }
        String keyName = parts[parts.length - 1];
        StringBuilder sb = new StringBuilder();
        for (int i = 2; i < parts.length - 1; i++) {
            sb.append(parts[i]);
            if (i < parts.length - 2) sb.append(" ");
        }
        String name = sb.toString().toLowerCase().replace(" ", "");
        int code = keyCodeFromName(keyName);
        if (code == GLFW.GLFW_KEY_UNKNOWN) { msg("Неизвестная клавиша: " + keyName); return; }
        if (name.startsWith("item:")) {
            itemBinds.put(name.substring(5), code);
            msg("Предмет " + name.substring(5) + " привязан к " + keyName);
        } else {
            binds.put(name, code);
            msg("Модуль " + name + " привязан к " + keyName);
        }
    }

    private static void msg(String s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(s), false);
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
            try { return 1000 + Integer.parseInt(n.substring(5)); } catch (Exception e) { return GLFW.GLFW_KEY_UNKNOWN; }
        }
        if (n.length() == 1) {
            char c = n.charAt(0);
            if (c >= 'a' && c <= 'z') return GLFW.GLFW_KEY_A + (c - 'a');
            if (c >= '0' && c <= '9') return GLFW.GLFW_KEY_0 + (c - '0');
        }
        if (n.startsWith("f")) {
            try { int f = Integer.parseInt(n.substring(1)); if (f >= 1 && f <= 12) return GLFW.GLFW_KEY_F1 + (f - 1); } catch (Exception e) {}
        }
        return GLFW.GLFW_KEY_UNKNOWN;
    }

    private static String keyLabel(int code) {
        if (code >= GLFW.GLFW_KEY_A && code <= GLFW.GLFW_KEY_Z) return String.valueOf((char)('A' + code - GLFW.GLFW_KEY_A));
        if (code >= GLFW.GLFW_KEY_0 && code <= GLFW.GLFW_KEY_9) return String.valueOf((char)('0' + code - GLFW.GLFW_KEY_0));
        if (code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F12) return "F" + (code - GLFW.GLFW_KEY_F1 + 1);
        return switch (code) {
            case GLFW.GLFW_KEY_SPACE -> "SPACE";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "L-SHIFT";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "R-SHIFT";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "L-CTRL";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "R-CTRL";
            case GLFW.GLFW_KEY_LEFT_ALT -> "L-ALT";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "R-ALT";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            default -> "KEY " + code;
        };
    }

    private static boolean isBindPressed(int code) {
        if (code >= 1000) return GLFW.glfwGetMouseButton(GLFW.glfwGetCurrentContext(), code - 1000) == GLFW.GLFW_PRESS;
        return GLFW.glfwGetKey(GLFW.glfwGetCurrentContext(), code) == GLFW.GLFW_PRESS;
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
        else if (name.equals("crosshair")) flip(9);
        else if (name.equals("swinganim")) flip(10);
        else if (name.equals("attackaura")) flip(11);
        else if (name.equals("airstuck")) flip(12);
        else if (name.equals("serverhelper")) flip(13);
        else if (name.equals("triggerbot") || name.equals("триггербот")) flip(14);
        else if (name.equals("aimassist") || name.equals("аимассист")) flip(15);
        else if (name.equals("macehelper") || name.equals("мейсхелпер")) flip(16);
        else if (name.equals("keystrokes")) flip(17);
        else if (name.equals("entitycounter")) flip(18);
        else if (name.equals("tags")) { tagsEnabled = !tagsEnabled; ON[20] = tagsEnabled; }
        else if (name.equals("autoswap")) { autoSwapEnabled = !autoSwapEnabled; ON[21] = autoSwapEnabled; }
        else if (name.equals("arrows") || name.equals("стрелки")) flip(22);
        else if (name.equals("optimizer")) flip(23);
        else if (name.equals("aspectratio")) flip(24);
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

    private static void useItemByName(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (name.equalsIgnoreCase("windcharge") || name.equalsIgnoreCase("заряд ветра")) {
            startMaceLaunch(mc);
            return;
        }
        for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
            ItemStack stack = mc.player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                String n = stack.getHoverName().getString().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
                String query = name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
                String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);
                boolean matches = name.equalsIgnoreCase("mace") ? stack.is(Items.MACE)
                        : name.equalsIgnoreCase("эндер жемчуг") ? stack.is(Items.ENDER_PEARL)
                        : name.equalsIgnoreCase("снежок") ? stack.is(Items.SNOWBALL)
                        : name.equalsIgnoreCase("заряд ветра") ? stack.is(Items.WIND_CHARGE)
                        : n.contains(query) || query.contains(n) || itemId.contains(query);
                if (matches) {
                    int selected = mc.player.getInventory().getSelectedSlot();
                    if (i >= 9 && mc.gameMode != null) {
                        mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId,
                                i, selected, net.minecraft.world.inventory.ClickType.SWAP, mc.player);
                    } else if (i < 9) {
                        selectSlot(mc.player, i);
                    }
                    // Mace has no right-click use action: the helper selects its hotbar slot.
                    if (stack.is(Items.MACE)) {
                        mc.player.displayClientMessage(Component.literal("Булава выбрана"), true);
                        return;
                    }
                    if (mc.gameMode != null) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                    return;
                }
            }
        }
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("Предмет не найден: " + name), false);
    }

    private static void quickSwapSelectedItem(Minecraft mc) {
        if (mc.player == null) return;
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            boolean matches = quickSwapMode == 1
                    ? stack.is(Items.TOTEM_OF_UNDYING)
                    : stack.getHoverName().getString().toLowerCase(Locale.ROOT)
                            .contains(quickSphereName.toLowerCase(Locale.ROOT));
            if (matches) {
                selectSlot(mc.player, slot);
                mc.player.displayClientMessage(Component.literal(
                        "AutoSwap: " + (quickSwapMode == 1 ? "TOTEM" : quickSphereName) + " выбрано"), true);
                return;
            }
        }
        mc.player.displayClientMessage(Component.literal("AutoSwap: предмет не найден в хотбаре"), true);
    }

    private static void updateAspectRatio(Minecraft mc) {
        if (mc.getWindow() == null) return;
        long now = System.nanoTime();
        float windowRatio = (float) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        if (currentAspectRatio <= 0.0f) currentAspectRatio = windowRatio;
        if (aspectLastUpdateNanos == 0L) aspectLastUpdateNanos = now;
        float delta = Math.min(0.1f, (now - aspectLastUpdateNanos) / 1_000_000_000.0f);
        aspectLastUpdateNanos = now;
        float target = aspectPreset == ASPECT_PRESET_VALUES.length - 1
                ? customAspectRatio : ASPECT_PRESET_VALUES[aspectPreset];
        float blend = 1.0f - (float)Math.exp(-delta / 0.16f);
        currentAspectRatio += (target - currentAspectRatio) * blend;
    }

    private static String getAspectPresetName() {
        return ASPECT_PRESET_NAMES[aspectPreset];
    }

    public static void setCustomAspectRatio(float ratio) {
        if (Float.isFinite(ratio)) customAspectRatio = Math.max(0.4f, Math.min(3.2f, ratio));
    }

    public static float getProjectionStretch() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null || currentAspectRatio <= 0.0f) return 1.0f;
        float actual = (float)mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        return actual / currentAspectRatio;
    }

    private static String itemCategory(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        if (name.contains("талисман")) return "талисман";
        if (name.contains("сфер")) return "сфера";
        if (name.contains("щит")) return "щит";
        return stack.getItem().toString();
    }

    private static boolean autoSwapMatches(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        String id = stack.getItem().toString().toLowerCase(Locale.ROOT);
        String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
        return switch (autoSwapMode) {
            case 1 -> id.contains("sword") || name.contains("меч");
            case 2 -> id.contains("totem") || name.contains("тотем");
            case 3 -> id.contains("ender_pearl") || name.contains("жемчуг");
            case 4 -> id.contains("shield") || name.contains("щит");
            case 5 -> name.contains("талисман") || name.contains("сфер");
            case 6 -> true;
            default -> itemCategory(stack).equals(lastHeldCategory);
        };
    }

    private static void updateAutoSwap(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null) return;
        int selected = mc.player.getInventory().getSelectedSlot();
        ItemStack held = mc.player.getInventory().getItem(selected);
        if (!held.isEmpty()) {
            lastHeldCategory = itemCategory(held);
            return;
        }
        if (lastHeldCategory.isEmpty() && autoSwapMode == 0) return;
        for (int slot = 9; slot < 36; slot++) {
            ItemStack candidate = mc.player.getInventory().getItem(slot);
            if (autoSwapMatches(candidate)) {
                mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId,
                        slot, selected, net.minecraft.world.inventory.ClickType.SWAP, mc.player);
                lastHeldCategory = "";
                return;
            }
        }
    }

    // Uses reflection so this source does not depend on a ParticleStatus package name
    // that changed between Minecraft mapping/version combinations.
    private static Object readParticleStatus(Minecraft mc) {
        try {
            Object option = mc.options.getClass().getMethod("particles").invoke(mc.options);
            return option.getClass().getMethod("get").invoke(option);
        } catch (ReflectiveOperationException ignored) { return null; }
    }

    private static boolean writeParticleStatus(Minecraft mc, Object value) {
        if (value == null) return false;
        try {
            Object option = mc.options.getClass().getMethod("particles").invoke(mc.options);
            for (java.lang.reflect.Method method : option.getClass().getMethods()) {
                if (method.getName().equals("set") && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isInstance(value)) {
                    method.invoke(option, value);
                    return true;
                }
            }
        } catch (ReflectiveOperationException ignored) { }
        return false;
    }

    private static Object minimalParticleStatus(Minecraft mc) {
        Object current = readParticleStatus(mc);
        if (current instanceof Enum<?> value) {
            try {
                @SuppressWarnings({"rawtypes", "unchecked"})
                Object minimal = Enum.valueOf((Class) value.getDeclaringClass(), "MINIMAL");
                return minimal;
            } catch (IllegalArgumentException ignored) { }
        }
        return null;
    }

    private static void applyOptimizer(boolean enabled) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null) return;
        if (enabled) {
            if (!optimizerApplied) previousParticleStatus = readParticleStatus(mc);
            if (optimizerParticles) writeParticleStatus(mc, minimalParticleStatus(mc));
            else if (previousParticleStatus != null) writeParticleStatus(mc, previousParticleStatus);
            optimizerApplied = true;
        } else if (optimizerApplied) {
            if (previousParticleStatus != null) writeParticleStatus(mc, previousParticleStatus);
            optimizerApplied = false;
        }
    }

    /**
     * Fabric-side adaptation of the supplied AirStuck. The original source depends
     * on Nebula's Module/EventListener/PacketEvent/RotationController APIs, which
     * are not part of this Fabric project. This keeps the Shard fall-freeze cycle
     * without importing those unavailable dependencies.
     */
    private static final class AirStuck {
        private static final long RELEASE_INTERVAL_NANOS = 1_200_000_000L;
        private Player sessionPlayer;
        private Vec3 freezePosition = Vec3.ZERO;
        private Vec3 savedVelocity = Vec3.ZERO;
        private double savedFallDistance;
        private long frozenAt;
        private boolean frozen;
        private boolean releasing;

        void tick(boolean enabled, Player player) {
            if (!enabled || player == null) {
                if (frozen && sessionPlayer != null && sessionPlayer.isAlive()) {
                    sessionPlayer.setDeltaMovement(savedVelocity);
                    sessionPlayer.fallDistance = savedFallDistance;
                }
                reset();
                return;
            }
            if (sessionPlayer != player) reset();
            sessionPlayer = player;

            if (player.onGround()) {
                frozen = false;
                releasing = false;
                savedVelocity = player.getDeltaMovement();
                savedFallDistance = player.fallDistance;
                return;
            }

            if (releasing) {
                releasing = false;
                savedVelocity = player.getDeltaMovement();
                savedFallDistance = player.fallDistance;
                if (player.getDeltaMovement().y < 0.0 && player.fallDistance > 0.0f) {
                    freezePosition = player.position();
                    frozen = true;
                    frozenAt = System.nanoTime();
                }
            }

            if (!frozen) {
                savedVelocity = player.getDeltaMovement();
                savedFallDistance = player.fallDistance;
                if (savedFallDistance >= 0.45f && savedVelocity.y < 0.0) {
                    freezePosition = player.position();
                    frozen = true;
                    frozenAt = System.nanoTime();
                }
            }

            if (frozen && System.nanoTime() - frozenAt >= RELEASE_INTERVAL_NANOS) {
                frozen = false;
                releasing = true;
                player.setDeltaMovement(savedVelocity);
                player.fallDistance = savedFallDistance;
                return;
            }
            if (frozen) {
                player.setDeltaMovement(Vec3.ZERO);
                player.setPos(freezePosition.x, freezePosition.y, freezePosition.z);
            }
        }

        boolean isHolding() {
            return frozen;
        }

        private void reset() {
            sessionPlayer = null;
            freezePosition = Vec3.ZERO;
            savedVelocity = Vec3.ZERO;
            savedFallDistance = 0.0;
            frozenAt = 0L;
            frozen = false;
            releasing = false;
        }
    }

    private static void drawPlayerTags(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null || mc.level == null) return;
        int rendered = 0;
        for (LivingEntity candidate : cachedVisualEntities) {
            if (!(candidate instanceof Player p)) continue;
            if (rendered >= 12) break;
            if (p == mc.player || !p.isAlive() || mc.player.distanceToSqr(p) > espRange * espRange) continue;
            int[] pos = screenPos(mc, p.getX(), p.getY() + p.getBbHeight() + 0.35, p.getZ(), w, h);
            if (pos == null || pos[0] < 0 || pos[0] >= w || pos[1] < 0 || pos[1] >= h) continue;
            int center = pos[0];
            String nick = p.getDisplayName().getString();
            int nickWidth = mc.font.width(nick);
            int y = Math.max(4, pos[1] - 34);
            // Compact translucent nameplate; server-provided display name retains donor prefix/rank.
            g.fill(center - nickWidth / 2 - 5, y - 2, center + nickWidth / 2 + 5, y + 10, 0xB9101018);
            g.fill(center - nickWidth / 2 - 5, y - 2, center + nickWidth / 2 + 5, y - 1, isFriend(p) ? 0xFF55FF88 : 0xFFB65CFF);
            g.drawCenteredString(mc.font, nick, center, y, isFriend(p) ? 0xFF65FF9A : 0xFFFFFFFF);
            int iconY = y + 13;
            ItemStack[] armor = {
                p.getItemBySlot(EquipmentSlot.HEAD), p.getItemBySlot(EquipmentSlot.CHEST),
                p.getItemBySlot(EquipmentSlot.LEGS), p.getItemBySlot(EquipmentSlot.FEET)
            };
            int count = 0;
            for (ItemStack stack : armor) if (!stack.isEmpty()) count++;
            ItemStack main = p.getMainHandItem();
            ItemStack off = p.getOffhandItem();
            int extra = (!main.isEmpty() ? 1 : 0) + (!off.isEmpty() ? 1 : 0);
            int total = count + extra;
            if (total > 0) {
                int left = center - total * 9;
                g.fill(left - 3, iconY - 2, left + total * 18 - 1, iconY + 17, 0x990B0D12);
                int ix = left;
                for (ItemStack stack : armor) {
                    if (stack.isEmpty()) continue;
                    g.renderItem(stack, ix, iconY);
                    ix += 18;
                }
                if (!main.isEmpty()) { g.renderItem(main, ix, iconY); ix += 18; }
                if (!off.isEmpty()) g.renderItem(off, ix, iconY);
            }
            rendered++;
        }
    }

    /**
     * Attack Aura adapted from the supplied Rotation-Combined source.
     * Selects the nearest valid living target (players and mobs), excluding friends.
     */
    private static LivingEntity findTarget(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null) return null;
        LivingEntity best = null;
        double bestDistanceSqr = Math.max(1.0, kaRange * kaRange);
        for (LivingEntity entity : mc.level.getEntitiesOfClass(
                LivingEntity.class, mc.player.getBoundingBox().inflate(kaRange),
                candidate -> candidate != mc.player
                        && candidate.isAlive()
                        && !candidate.isRemoved()
                        && !candidate.isSpectator()
                        && !isFriend(candidate))) {
            double distanceSqr = mc.player.distanceToSqr(entity);
            if (distanceSqr <= bestDistanceSqr) {
                bestDistanceSqr = distanceSqr;
                best = entity;
            }
        }
        return best;
    }

    private static void rotateAttackAura(Minecraft mc, LivingEntity entity) {
        if (mc.player == null || entity == null || !entity.isAlive()) return;
        net.minecraft.world.phys.AABB box = entity.getBoundingBox().contract(
                Math.min(entity.getBbWidth() * 0.16, 0.09),
                Math.min(entity.getBbHeight() * 0.10, 0.15),
                Math.min(entity.getBbWidth() * 0.16, 0.09));
        Vec3 eyePos = mc.player.getEyePosition();
        Vec3 velocity = entity.getDeltaMovement().scale(0.15);
        double tx = clamp(entity.getX() + velocity.x, box.minX, box.maxX);
        double ty = clamp(entity.getY() + entity.getBbHeight() * 0.66 + velocity.y, box.minY, box.maxY);
        double tz = clamp(entity.getZ() + velocity.z, box.minZ, box.maxZ);
        Vec3 delta = new Vec3(tx, ty, tz).subtract(eyePos);
        if (delta.lengthSqr() < 1.0E-8) return;

        float desiredYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float desiredPitch = Mth.clamp((float) -Math.toDegrees(
                Math.atan2(delta.y, Math.hypot(delta.x, delta.z))), -89.0f, 89.0f);
        float yawDelta = Mth.wrapDegrees(desiredYaw - mc.player.getYRot());
        float pitchDelta = desiredPitch - mc.player.getXRot();
        mc.player.setYRot(Mth.wrapDegrees(mc.player.getYRot() + Mth.clamp(yawDelta, -12.0f, 12.0f)));
        mc.player.setXRot(Mth.clamp(mc.player.getXRot() + Mth.clamp(pitchDelta, -9.0f, 9.0f), -89.0f, 89.0f));
    }

    /** Attack only when a vanilla critical hit is currently possible and cooldown is ready. */
    private static void attackAuraTarget(Minecraft mc, LivingEntity entity) {
        if (mc.player == null || mc.gameMode == null || entity == null || !entity.isAlive()) return;
        if (entity.isSpectator() || isFriend(entity)) return;
        if (mc.player.isUsingItem() || !mc.player.hasLineOfSight(entity)) return;
        if (mc.player.distanceTo(entity) > kaRange) return;
        if (kaCritOnly && !isCriticalHitReady(mc.player)) return;
        if (mc.player.getAttackStrengthScale(0.5F) < 0.92F) return;

        mc.gameMode.attack(mc.player, entity);
        mc.player.swing(InteractionHand.MAIN_HAND);
        mc.player.resetAttackStrengthTicker();
    }

    // PvPAssist integration: nearest-player selection, soft aim and critical-hit trainer.
    // The trainer only reports critical readiness; it never performs an attack.
    private static void runPvPAssist(Minecraft mc) {
        aimGuideTarget = null;
        aimGuideVisible = false;
        triggerGuideTarget = null;

        if (mc.player == null || mc.level == null) return;
        if (mc.screen != null || mc.player.isUsingItem()) {
            triggerTrainerStatus = "Paused";
            return;
        }

        Player targetPlayer = findPvPAssistTarget(mc);
        if (targetPlayer == null) {
            triggerTrainerStatus = "No player nearby";
            return;
        }

        // Attack Aura owns rotation while active; AimAssist must not overwrite its angles.
        if (ON[15] && !ON[11]) {
            aimGuideTarget = targetPlayer;
            aimGuideVisible = true;
            smoothPvPAim(mc, targetPlayer);
        }
        if (ON[14]) {
            triggerGuideTarget = targetPlayer;
            updateCriticalTrainer(mc, targetPlayer);
        }
    }

    private static Player findPvPAssistTarget(Minecraft mc) {
        // Keep the current target while it remains valid and in range.
        // This hysteresis prevents rapid target switching and camera shake.
        if (lockedPvPTarget != null
                && lockedPvPTarget.isAlive()
                && !lockedPvPTarget.isSpectator()
                && mc.player.distanceTo(lockedPvPTarget) <= PVP_ASSIST_RANGE) {
            return lockedPvPTarget;
        }

        lockedPvPTarget = null;
        Player closestPlayer = null;
        double closestDistance = PVP_ASSIST_RANGE;
        for (Player player : mc.level.players()) {
            if (player == mc.player || !player.isAlive() || player.isSpectator()) continue;
            double distance = mc.player.distanceTo(player);
            if (distance < closestDistance) {
                closestDistance = distance;
                closestPlayer = player;
            }
        }
        lockedPvPTarget = closestPlayer;
        return closestPlayer;
    }

    private static void smoothPvPAim(Minecraft mc, Player target) {
        Vec3 eyes = mc.player.getEyePosition();
        Vec3 center = target.getBoundingBox().getCenter();
        double dx = center.x - eyes.x;
        double dy = center.y - eyes.y;
        double dz = center.z - eyes.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        float yawDiff = Mth.wrapDegrees(yaw - mc.player.getYRot());
        float pitchDiff = Mth.wrapDegrees(pitch - mc.player.getXRot());

        // Ignore tiny angular noise, then turn quickly for large errors and
        // ease in near the target to avoid oscillation.
        if (Math.abs(yawDiff) < AIM_DEADZONE) yawDiff = 0.0f;
        if (Math.abs(pitchDiff) < AIM_DEADZONE) pitchDiff = 0.0f;

        float yawSmoothing = Mth.clamp(
                PVP_ASSIST_SMOOTHING + Math.abs(yawDiff) * 0.0060f,
                0.68f, 0.88f);
        float pitchSmoothing = Mth.clamp(
                PVP_ASSIST_SMOOTHING + Math.abs(pitchDiff) * 0.0060f,
                0.68f, 0.88f);

        mc.player.setYRot(mc.player.getYRot() + yawDiff * yawSmoothing);
        mc.player.setXRot(Mth.clamp(
                mc.player.getXRot() + pitchDiff * pitchSmoothing,
                -90.0f, 90.0f));
    }

    private static boolean isCriticalHitReady(Player player) {
        return player != null
                && !player.onGround()
                && player.fallDistance > 0.0f
                && !player.onClimbable()
                && !player.isInWater()
                && !player.isPassenger()
                && !player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
    }

    private static void updateCriticalTrainer(Minecraft mc, Player target) {
        boolean criticalPossible = isCriticalHitReady(mc.player);

        if (triggerAutoAttack && criticalPossible && mc.gameMode != null
                && mc.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof Player crosshairPlayer
                && crosshairPlayer != mc.player
                && crosshairPlayer.isAlive()
                && !crosshairPlayer.isSpectator()
                && !isFriend(crosshairPlayer)
                && mc.player.distanceTo(crosshairPlayer) <= PVP_ASSIST_RANGE
                && mc.player.hasLineOfSight(crosshairPlayer)
                && !mc.player.isUsingItem()
                && mc.player.getAttackStrengthScale(0.5F) >= 0.92F) {
            mc.gameMode.attack(mc.player, crosshairPlayer);
            mc.player.swing(InteractionHand.MAIN_HAND);
            mc.player.resetAttackStrengthTicker();
            triggerTrainerStatus = "AUTO HIT: " + crosshairPlayer.getName().getString();
            return;
        }

        triggerTrainerStatus = criticalPossible
                ? "CRITICAL READY: " + target.getName().getString()
                : "Target: " + target.getName().getString() + " | Waiting for hit";
    }

    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }

    private static int findMaceSlot(Player player) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getItem(i).is(Items.MACE)) return i;
        }
        return -1;
    }

    private static void updateMaceSelection(Minecraft mc) {
        if (mc.player == null) return;
        if (!maceAutoEquip || mc.player.onGround()) {
            if (maceSlotSelected && previousMaceSlot >= 0 && !maceKeepAfterFall) {
                selectSlot(mc.player, previousMaceSlot);
            }
            maceSlotSelected = false;
            previousMaceSlot = -1;
            return;
        }
        double requiredFall = maxMaceDamage ? 8.0 : 1.5;
        if (mc.player.fallDistance < requiredFall) return;
        int maceSlot = findMaceSlot(mc.player);
        if (maceSlot < 0) return;
        if (!maceSlotSelected) previousMaceSlot = mc.player.getInventory().getSelectedSlot();
        selectSlot(mc.player, maceSlot);
        maceSlotSelected = true;
    }

    private static void startMaceLaunch(Minecraft mc) {
        if (!ON[16]) { msg("Сначала включи Mace Helper"); return; }
        if (mc.player == null || mc.level == null || mc.gameMode == null || airStuck.isHolding()) return;
        int windSlot = -1;
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getItem(i).is(Items.WIND_CHARGE)) { windSlot = i; break; }
        }
        if (windSlot < 0) {
            msg("Mace Helper: заряд ветра должен быть на панели быстрого доступа");
            return;
        }
        if (maceClearObstacles && !mc.level.noCollision(mc.player,
                mc.player.getBoundingBox().expandTowards(0.0, 3.0, 0.0))) {
            msg("Mace Helper: над головой препятствие");
            return;
        }
        maceWindSlot = windSlot;
        maceSavedPitch = mc.player.getXRot();
        maceLaunchRequested = true;
        maceLaunchDeadline = System.currentTimeMillis() + 1800L;
        msg("Mace Helper: готовлю запуск");
    }

    private static void updateMaceHelper(Minecraft mc) {
        if (!maceLaunchRequested || mc.player == null || mc.gameMode == null) return;
        if (System.currentTimeMillis() > maceLaunchDeadline || maceWindSlot < 0
                || !mc.player.getInventory().getItem(maceWindSlot).is(Items.WIND_CHARGE)) {
            cancelMaceLaunch(mc, true);
            return;
        }
        if (airStuck.isHolding()) return;
        float nextPitch = HolyTimeRotationController.approachPitch(mc.player.getXRot(), 90.0f, 18.0f);
        mc.player.setXRot(nextPitch);
        if (nextPitch >= 85.0f) {
            int previous = mc.player.getInventory().getSelectedSlot();
            selectSlot(mc.player, maceWindSlot);
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            maceLaunchRequested = false;
            maceLaunchDeadline = 0L;
            // Return to the previous slot; automatic mace selection takes over during the fall.
            if (maceAutoEquip && findMaceSlot(mc.player) >= 0) {
                previousMaceSlot = previous;
                maceSlotSelected = true;
            } else {
                selectSlot(mc.player, previous);
            }
            maceWindSlot = -1;
            msg("Mace Helper: заряд использован");
        }
    }

    private static void cancelMaceLaunch(Minecraft mc, boolean restorePitch) {
        if (maceLaunchRequested && restorePitch && mc != null && mc.player != null) {
            mc.player.setXRot(maceSavedPitch);
        }
        maceLaunchRequested = false;
        maceLaunchDeadline = 0L;
        maceWindSlot = -1;
    }

    private static float wrap(float deg) {
        deg = deg % 360.0f;
        if (deg >= 180.0f) deg -= 360.0f;
        if (deg < -180.0f) deg += 360.0f;
        return deg;
    }
    private static int countNearbyOrbs(Level level, Player player, double radius) {
        if (level == null || player == null) return 0;
        return level.getEntitiesOfClass(ExperienceOrb.class, player.getBoundingBox().inflate(radius)).size();
    }

    private static int crossColor() {
        if (chColor == 1) return 0xFF55FF55;
        if (chColor == 2) return 0xFFFF5555;
        if (chColor == 3) return 0xFFFFFFFF;
        if (chColor == 4) return 0xFFFFFF55;
        return 0xFF55FFFF;
    }

    private static void drawCross(GuiGraphics g, int w, int h) {
        int cx = w / 2;
        int cy = h / 2;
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

    private static void drawSwing(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null || !mc.player.swinging) return;
        int cx = w / 2, cy = h / 2;
        float progress = mc.player.getAttackAnim(0.0f);
        double phase = (1.0 - progress) * 0.75;
        int radius = Math.max(22, swingSize * 2);
        int color = (visualColor & 0x00FFFFFF) | 0xD9000000;
        int previousX = 0, previousY = 0;
        boolean first = true;
        for (int i=0;i<=24;i++) {
            double a = Math.toRadians(-145 + i * 7.5 + phase * 70.0);
            int x = cx + (int)(Math.cos(a)*radius);
            int y = cy + (int)(Math.sin(a)*radius);
            if (!first) {
                drawLine(g, previousX, previousY, x, y, color);
                drawLine(g, previousX+1, previousY+1, x+1, y+1, (color & 0x00FFFFFF) | 0x88000000);
            }
            previousX=x; previousY=y; first=false;
        }
    }

    private static void drawLine(GuiGraphics g, int x1, int y1, int x2, int y2, int col) {
        // Fast paths for the overwhelmingly common HUD box edges.
        if (y1 == y2) {
            if (y1 < 0 || y1 >= renderHeight) return;
            int left = Math.max(0, Math.min(x1, x2));
            int right = Math.min(renderWidth, Math.max(x1, x2) + 1);
            if (right > left) g.fill(left, y1, right, y1 + 1, col);
            return;
        }
        if (x1 == x2) {
            if (x1 < 0 || x1 >= renderWidth) return;
            int top = Math.max(0, Math.min(y1, y2));
            int bottom = Math.min(renderHeight, Math.max(y1, y2) + 1);
            if (bottom > top) g.fill(x1, top, x1 + 1, bottom, col);
            return;
        }

        // Liang-Barsky clipping prevents off-screen entities from causing
        // thousands of pointless per-pixel GUI calls.
        double dx = x2 - x1, dy = y2 - y1;
        double t0 = 0.0, t1 = 1.0;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {x1, renderWidth - 1.0 - x1, y1, renderHeight - 1.0 - y1};
        for (int i = 0; i < 4; i++) {
            if (Math.abs(p[i]) < 1.0E-9) {
                if (q[i] < 0.0) return;
            } else {
                double r = q[i] / p[i];
                if (p[i] < 0.0) t0 = Math.max(t0, r);
                else t1 = Math.min(t1, r);
                if (t0 > t1) return;
            }
        }
        int ax = (int)Math.round(x1 + t0 * dx);
        int ay = (int)Math.round(y1 + t0 * dy);
        int bx = (int)Math.round(x1 + t1 * dx);
        int by = (int)Math.round(y1 + t1 * dy);
        int steps = Math.max(Math.abs(bx - ax), Math.abs(by - ay));
        if (steps == 0) {
            g.fill(ax, ay, ax + 1, ay + 1, col);
            return;
        }
        int sx = Math.abs(bx - ax), sy = Math.abs(by - ay);
        int err = sx - sy;
        int x = ax, y = ay;
        while (true) {
            g.fill(x, y, x + 1, y + 1, col);
            if (x == bx && y == by) break;
            int e2 = err << 1;
            if (e2 > -sy) { err -= sy; x += ax < bx ? 1 : -1; }
            if (e2 < sx) { err += sx; y += ay < by ? 1 : -1; }
        }
    }

    private static void drawTracers(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null) return;
        if (mc.level == null) return;
        int cx = w / 2;
        int cy = h / 2;
        for (LivingEntity e : cachedVisualEntities) {
            if (e == mc.player) continue;
            if (!e.isAlive()) continue;
            if (e instanceof Player && !espPlayers) continue;
            if (!(e instanceof Player) && !espMobs) continue;
            int[] pos = screenPos(mc, e.getX(), e.getY() + e.getBbHeight() / 2.0, e.getZ(), w, h);
            if (pos == null) continue;
            double dx = pos[0] - cx;
            double dy = pos[1] - cy;
            double len = Math.sqrt(dx * dx + dy * dy);
            if (len < 10.0) continue;
            double nx = dx / len;
            double ny = dy / len;
            int x1 = (int) (cx + nx * 14);
            int y1 = (int) (cy + ny * 14);
            int x2 = (int) (cx + nx * 42);
            int y2 = (int) (cy + ny * 42);
            drawLine(g, x1, y1, x2, y2, visualColor);
            double px = -ny;
            double py = nx;
            drawLine(g, (int) (x2 + nx * 6), (int) (y2 + ny * 6), (int) (x2 + px * 5), (int) (y2 + py * 5), visualColor);
            drawLine(g, (int) (x2 + nx * 6), (int) (y2 + ny * 6), (int) (x2 - px * 5), (int) (y2 - py * 5), visualColor);
        }
    }

    private static void drawArrows(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null || mc.level == null) return;
        final int cx = w / 2, cy = h / 2;
        final int radius = Math.max(28, Math.min(arrowsDistance, Math.min(w, h) / 2 - 18));
        final int size = Math.max(5, Math.min(16, arrowsSize));
        for (LivingEntity candidate : cachedVisualEntities) {
            if (!(candidate instanceof Player p)) continue;
            if (p == mc.player || !p.isAlive() || p.isSpectator()) continue;
            int[] projected = screenPos(mc, p.getX(), p.getY() + p.getBbHeight() * 0.55, p.getZ(), w, h);
            if (projected != null && projected[0] >= 8 && projected[0] < w - 8 && projected[1] >= 8 && projected[1] < h - 8) continue;
            double dx = p.getX() - mc.player.getX();
            double dz = p.getZ() - mc.player.getZ();
            double relative = Math.atan2(-dx, dz) - Math.toRadians(mc.player.getYRot());
            // Clamp the marker to an inset ellipse so it stays close to the crosshair and never clips.
            int x = cx + (int)(Math.sin(relative) * radius);
            int y = cy - (int)(Math.cos(relative) * radius);
            int color = isFriend(p) ? 0xFF55FF88 : 0xFFFF596B;
            double a = relative;
            double ux = Math.sin(a), uy = -Math.cos(a);
            double px = Math.cos(a), py = Math.sin(a);
            int tipX = x + (int)(ux * size), tipY = y + (int)(uy * size);
            int baseX = x - (int)(ux * size * 0.65), baseY = y - (int)(uy * size * 0.65);
            int lX = baseX + (int)(px * size * 0.72), lY = baseY + (int)(py * size * 0.72);
            int rX = baseX - (int)(px * size * 0.72), rY = baseY - (int)(py * size * 0.72);
            // Filled, outlined arrow with a small distance label.
            fillTriangle(g, tipX, tipY, lX, lY, rX, rY, color);
            drawLine(g, tipX, tipY, lX, lY, 0xFF10131A);
            drawLine(g, tipX, tipY, rX, rY, 0xFF10131A);
            drawLine(g, lX, lY, rX, rY, 0xFF10131A);
            String distance = Integer.toString((int)mc.player.distanceTo(p));
            int labelW = mc.font.width(distance) + 6;
            g.fill(x - labelW / 2, y + size + 1, x + labelW / 2, y + size + 12, 0xAA10131A);
            g.drawCenteredString(mc.font, distance, x, y + size + 2, 0xFFFFFFFF);
        }
    }

    private static void fillTriangle(GuiGraphics g, int x1, int y1, int x2, int y2, int x3, int y3, int color) {
        int minY = Math.min(y1, Math.min(y2, y3));
        int maxY = Math.max(y1, Math.max(y2, y3));
        for (int y = minY; y <= maxY; y++) {
            double[] xs = new double[3];
            int count = 0;
            int[] xx = {x1, x2, x3}, yy = {y1, y2, y3};
            for (int i = 0; i < 3; i++) {
                int j = (i + 1) % 3;
                if ((yy[i] <= y && yy[j] > y) || (yy[j] <= y && yy[i] > y)) {
                    xs[count++] = xx[i] + (double)(y - yy[i]) * (xx[j] - xx[i]) / (yy[j] - yy[i]);
                }
            }
            if (count == 2) g.fill((int)Math.floor(Math.min(xs[0], xs[1])), y,
                    (int)Math.ceil(Math.max(xs[0], xs[1])) + 1, y + 1, color);
        }
    }

    private static void drawRadar(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null) return;
        if (mc.level == null) return;
        int rx = 68;
        int ry = h - 68;
        int r = 52;
        // Один фон вместо ~8 500 отдельных fill-вызовов каждый кадр.
        // Старый пиксельный круг радара был серьёзным источником просадки FPS.
        g.fill(rx - r - 5, ry - r - 18, rx + r + 5, ry + r + 5, 0xAA0B1019);
        g.fill(rx - r, ry - r, rx + r, ry + r, 0x99101722);
        g.drawCenteredString(mc.font, "РАДАР  " + (int)radarRange + "м", rx, ry - r - 14, 0xFFE5EAF5);
        // Редкая точечная сетка: 60 точек на окружность вместо 120.
        for (int ring : RADAR_RINGS) {
            for (int a = 0; a < 360; a += 12) {
                double rad = Math.toRadians(a);
                int px = rx + (int) (Math.cos(rad) * ring);
                int py = ry + (int) (Math.sin(rad) * ring);
                g.fill(px, py, px + 1, py + 1, 0x557FA8D8);
            }
        }
        g.fill(rx - 1, ry - r, rx + 1, ry + r, 0x44FFFFFF);
        g.fill(rx - r, ry - 1, rx + r, ry + 1, 0x44FFFFFF);
        g.drawCenteredString(mc.font, "N", rx, ry-r-8, 0xFFFFFFFF);
        g.fill(rx - 2, ry - 2, rx + 2, ry + 2, 0xFF65B8FF);
        for (LivingEntity entity : cachedVisualEntities) {
            if (entity == mc.player || !entity.isAlive()) continue;
            if (entity instanceof Player player) {
                if (!player.isSpectator()) {
                    drawRadarDot(g, mc, player.getX(), player.getZ(), rx, ry, r,
                            isFriend(player) ? 0xFF55FF88 : 0xFFFF5555, 2);
                }
            } else {
                drawRadarDot(g, mc, entity.getX(), entity.getZ(), rx, ry, r, 0xFFFFAA55, 1);
            }
        }
    }

    private static void drawRadarDot(GuiGraphics g, Minecraft mc, double wx, double wz, int rx, int ry, int r, int col, int size) {
        double dx = wx - mc.player.getX();
        double dz = wz - mc.player.getZ();
        if (Math.hypot(dx, dz) > radarRange) return;
        float yaw = (float) Math.toRadians(mc.player.getYRot());
        float sin = (float) Math.sin(yaw);
        float cos = (float) Math.cos(yaw);
        int px = rx + (int) ((-dx * cos - dz * sin) / radarRange * r);
        int py = ry + (int) ((-dx * sin + dz * cos) / radarRange * r);
        g.fill(px - size, py - size, px + size, py + size, col);
    }

    private static void prepareProjection(Minecraft mc, int width, int height) {
        renderWidth = Math.max(1, width);
        renderHeight = Math.max(1, height);
        if (mc.player == null || mc.options == null) {
            projectionScale = 0.0;
            return;
        }
        Vec3 eye = mc.player.getEyePosition();
        Vec3 forward = mc.player.getViewVector(1.0f).normalize();
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-4) right = new Vec3(1.0, 0.0, 0.0);
        else right = right.normalize();
        Vec3 up = right.cross(forward).normalize();
        cameraX = eye.x; cameraY = eye.y; cameraZ = eye.z;
        forwardX = forward.x; forwardY = forward.y; forwardZ = forward.z;
        rightX = right.x; rightY = right.y; rightZ = right.z;
        upX = up.x; upY = up.y; upZ = up.z;
        projectionScale = (height / 2.0) / Math.tan(Math.toRadians(mc.options.fov().get()) / 2.0);
    }

    private static int[] screenPos(Minecraft mc, double wx, double wy, double wz, int width, int height) {
        if (mc.player == null || projectionScale <= 0.0) return null;
        double dx = wx - cameraX, dy = wy - cameraY, dz = wz - cameraZ;
        double depth = dx * forwardX + dy * forwardY + dz * forwardZ;
        if (depth <= 0.1) return null;
        int sx = (int)(width / 2.0 + ((dx * rightX + dy * rightY + dz * rightZ) / depth) * projectionScale);
        int sy = (int)(height / 2.0 - ((dx * upX + dy * upY + dz * upZ) / depth) * projectionScale);
        return new int[]{sx, sy};
    }

    private static void drawKeystrokes(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.getWindow() == null) return;
        int x = w - 76, y = h - 78, size = 21, gap = 3;
        drawKey(g, mc, x + size + gap, y, size, size, GLFW.GLFW_KEY_W, "W");
        drawKey(g, mc, x, y + size + gap, size, size, GLFW.GLFW_KEY_A, "A");
        drawKey(g, mc, x + size + gap, y + size + gap, size, size, GLFW.GLFW_KEY_S, "S");
        drawKey(g, mc, x + (size + gap) * 2, y + size + gap, size, size, GLFW.GLFW_KEY_D, "D");
        drawKey(g, mc, x, y + (size + gap) * 2, size * 3 + gap * 2, 13, GLFW.GLFW_KEY_SPACE, "SPACE");
    }

    private static void drawKey(GuiGraphics g, Minecraft mc, int x, int y, int width, int height, int key, String label) {
        boolean down = GLFW.glfwGetKey(mc.getWindow().handle(), key) == GLFW.GLFW_PRESS;
        g.fill(x, y, x + width, y + height, down ? 0xDD367FB5 : 0xBB151B26);
        g.fill(x, y, x + width, y + 1, down ? 0xFF9AD8FF : 0xFF53647A);
        g.drawCenteredString(mc.font, label, x + width / 2, y + (height - 8) / 2, 0xFFFFFFFF);
    }

    private static void drawEntityCounter(GuiGraphics g, Minecraft mc, int width) {
        if (mc.level == null || mc.player == null) return;
        String label = "Entities  P: " + cachedEntityPlayers + "  M: " + cachedEntityMobs;
        int x = width - mc.font.width(label) - 8;
        g.fill(x - 4, 25, width - 4, 39, 0xAA151B26);
        g.drawString(mc.font, label, x, 28, 0xFFFFFFFF, true);
    }

    private static void drawAimGuide(GuiGraphics g, Minecraft mc, int w, int h) {
        if (!aimGuideVisible || aimGuideTarget == null || !aimGuideTarget.isAlive()) {
            aimGuideX = -1.0f;
            aimGuideY = -1.0f;
            return;
        }
        int[] point = screenPos(mc, aimGuideTarget.getX(),
                aimGuideTarget.getY() + aimGuideTarget.getBbHeight() * 0.62,
                aimGuideTarget.getZ(), w, h);
        if (point == null || point[0] < 2 || point[0] >= w - 2 || point[1] < 2 || point[1] >= h - 2) {
            aimGuideX = -1.0f;
            aimGuideY = -1.0f;
            return;
        }
        if (aimGuideX < 0.0f || aimGuideY < 0.0f) {
            aimGuideX = point[0];
            aimGuideY = point[1];
        } else {
            // Low-pass interpolation makes the visual cue glide instead of jumping.
            // Gentle low-pass interpolation: lower values glide more smoothly.
            float markerSmoothing = 0.18f;
            aimGuideX += (point[0] - aimGuideX) * markerSmoothing;
            aimGuideY += (point[1] - aimGuideY) * markerSmoothing;
        }
        drawTargetBrackets(g, mc, aimGuideTarget, w, h, 0xEFFFFFFF);
    }

    private static void drawTargetBrackets(GuiGraphics g, Minecraft mc, LivingEntity entity, int w, int h, int color) {
        int[] top = screenPos(mc, entity.getX(), entity.getY() + entity.getBbHeight() + 0.12, entity.getZ(), w, h);
        int[] bottom = screenPos(mc, entity.getX(), entity.getY() + 0.05, entity.getZ(), w, h);
        if (top == null || bottom == null) return;
        int height = Math.max(12, Math.abs(bottom[1] - top[1]));
        int width = Math.max(10, (int)(height * 0.42));
        int x1 = top[0] - width/2, x2 = top[0] + width/2;
        int y1 = Math.min(top[1], bottom[1]), y2 = Math.max(top[1], bottom[1]);
        int c = Math.max(5, Math.min(14, width/3));
        drawLine(g,x1,y1,x1+c,y1,color); drawLine(g,x1,y1,x1,y1+c,color);
        drawLine(g,x2-c,y1,x2,y1,color); drawLine(g,x2,y1,x2,y1+c,color);
        drawLine(g,x1,y2-c,x1,y2,color); drawLine(g,x1,y2,x1+c,y2,color);
        drawLine(g,x2,y2-c,x2,y2,color); drawLine(g,x2-c,y2,x2,y2,color);
    }

    private static void drawTargetHud(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null) return;
        if (mc.level == null) return;
        if (target == null || !target.isAlive()) return;
        drawTargetBrackets(g, mc, target, w, h, 0xFFFFFFFF);
        int[] head = screenPos(mc, target.getX(), target.getY() + target.getBbHeight() + 0.12, target.getZ(), w, h);
        int[] feet = screenPos(mc, target.getX(), target.getY() + 0.05, target.getZ(), w, h);
        if (head != null && feet != null) {
            int top = Math.min(head[1], feet[1]), bottom = Math.max(head[1], feet[1]);
            int half = Math.max(9, Math.abs(bottom - top) / 4);
            int left = head[0] - half, right = head[0] + half;
            int midY = (top + bottom) / 2;
            int c = 0xFFFFD65A;
            // Four outward arrow notches make the target square clearly visible.
            drawLine(g, left - 5, midY, left, midY, c); drawLine(g, right, midY, right + 5, midY, c);
            drawLine(g, head[0], top - 5, head[0], top, c); drawLine(g, head[0], bottom, head[0], bottom + 5, c);
        }
        double dist = mc.player.distanceTo(target);
        int tx = w - 160;
        int ty = h - 64;
        g.fill(tx, ty, tx + 150, ty + 50, 0xCC15151A);
        g.fill(tx, ty, tx + 150, ty + 1, 0xFFB65CFF);
        g.fill(tx, ty + 49, tx + 150, ty + 50, 0xFFB65CFF);
        g.fill(tx, ty, tx + 3, ty + 50, 0xFFFF5555);
        g.drawString(mc.font, target.getName().getString(), tx + 8, ty + 6, 0xFFFFFFFF, true);
        g.drawString(mc.font, String.format(Locale.ROOT, "Здоровье: %.1f Дистанция: %.1fм", target.getHealth(), dist), tx + 8, ty + 18, 0xFFAAAAAA, true);
        float ratio = target.getHealth() / Math.max(1.0f, target.getMaxHealth());
        g.fill(tx + 8, ty + 34, tx + 142, ty + 40, 0xFF333333);
        g.fill(tx + 8, ty + 34, tx + 8 + (int) (134 * ratio), ty + 40, 0xFF55FF55);
    }

    private static void drawEsp(GuiGraphics g, Minecraft mc, int w, int h) {
        if (mc.player == null) return;
        if (mc.level == null) return;
        for (LivingEntity e : cachedVisualEntities) {
            if (e == mc.player) continue;
            if (!e.isAlive()) continue;
            if (e instanceof Player && !espPlayers) continue;
            if (!(e instanceof Player) && !espMobs) continue;
            int[] hd = screenPos(mc, e.getX(), e.getY() + e.getBbHeight() + 0.15, e.getZ(), w, h);
            int[] ft = screenPos(mc, e.getX(), e.getY(), e.getZ(), w, h);
            if (hd == null) continue;
            if (ft == null) continue;
            int bh = Math.max(12, Math.abs(ft[1] - hd[1]));
            int bw = Math.max(10, bh / 2);
            int x1 = hd[0] - bw / 2;
            int x2 = hd[0] + bw / 2;
            int topY = Math.min(hd[1], ft[1]);
            int bottomY = Math.max(hd[1], ft[1]);
            drawLine(g, x1, topY, x2, topY, visualColor);
            drawLine(g, x1, bottomY, x2, bottomY, visualColor);
            drawLine(g, x1, topY, x1, bottomY, visualColor);
            drawLine(g, x2, topY, x2, bottomY, visualColor);
            float health = clamp(e.getHealth() / Math.max(1.0f, e.getMaxHealth()), 0.0f, 1.0f);
            int healthColor = health > 0.5f ? 0xFF55DD88 : health > 0.25f ? 0xFFFFC45C : 0xFFFF6666;
            g.fill(x1 - 3, topY, x1 - 1, bottomY, 0xAA202020);
            int healthHeight = (int) ((bottomY - topY) * health);
            g.fill(x1 - 3, bottomY - healthHeight, x1 - 1, bottomY, healthColor);
        }
    }

    /**
     * Minimal PupsVisual title screen inspired by the supplied reference:
     * dark navy background, restrained violet accents and a centered VP mark.
     */
    private static final class BrandMainMenu extends Screen {
        private static final int VIOLET = 0xFF9D7BFF;
        private static final int TEXT = 0xFFF2F0FF;
        private static final int MUTED = 0xFF85839E;
        private static final String[] LABELS = {
            "ОДИНОЧНЫЙ МИР", "СЕТЕВАЯ ИГРА", "АККАУНТЫ", "НАСТРОЙКИ", "ВЫХОД"
        };
        private static final String[] SUBS = {
            "Создать или продолжить игру", "Подключиться к серверу", "Локальные игровые профили",
            "Графика, звук и управление", "Закрыть Minecraft"
        };
        private static final String[] ICONS = {"S", "N", "A", "⚙", "×"};
        private long openedAt = System.currentTimeMillis();

        BrandMainMenu() { super(Component.literal("PupsVisual — Пупс-Победа")); }

        private int panelW() { return Math.min(390, Math.max(300, width - 36)); }
        private int panelX() { return (width - panelW()) / 2; }
        private int cardTop() { return Math.max(176, height / 2 - 76); }
        private int buttonY(int i) { return cardTop() + 18 + i * 49; }
        private int buttonH() { return 42; }

        private void drawGlow(GuiGraphics g, int cx, int cy, int radius, int color) {
            for (int i = 5; i >= 0; i--) {
                int r = radius + i * 17;
                int alpha = Math.max(3, 17 - i * 2);
                int c = (alpha << 24) | (color & 0x00FFFFFF);
                g.fill(cx - r, cy - r, cx + r, cy + r, c);
            }
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
            int cx = width / 2;
            // Layered midnight background and restrained violet atmosphere.
            g.fill(0, 0, width, height, 0xFF080912);
            g.fill(0, 0, width, height / 3, 0xFF0B0D1A);
            drawGlow(g, cx, height / 2 - 105, Math.max(70, Math.min(130, width / 5)), 0xFF6545C7);
            g.fill(0, height - 2, width, height, 0xFF17132B);
            // Fine decorative stars / particles, fixed positions for a calm premium look.
            for (int i = 0; i < 34; i++) {
                int sx = Math.floorMod(i * 97 + 31, Math.max(1, width));
                int sy = Math.floorMod(i * 53 + 17, Math.max(1, height));
                int a = 35 + (i % 4) * 13;
                g.fill(sx, sy, sx + 1, sy + 1, (a << 24) | 0x00B9A5FF);
            }

            int logoY = Math.max(26, height / 2 - 220);
            drawGlow(g, cx, logoY + 36, 34, 0xFF8060F0);
            // Framed, custom VP monogram.
            g.fill(cx - 47, logoY - 5, cx + 47, logoY + 83, 0x443F326F);
            g.fill(cx - 44, logoY - 2, cx + 44, logoY + 80, 0xFF111323);
            g.fill(cx - 43, logoY - 1, cx + 43, logoY, 0xFFB39BFF);
            g.fill(cx - 43, logoY + 79, cx + 43, logoY + 80, 0xFF5C4A9A);
            g.drawCenteredString(font, "V", cx - 13, logoY + 19, 0xFFF0EBFF);
            g.drawCenteredString(font, "P", cx + 15, logoY + 19, 0xFFB69AFF);
            g.fill(cx - 25, logoY + 54, cx + 25, logoY + 56, 0xFF7660C8);
            g.drawCenteredString(font, "ПУПС-ПОБЕДА", cx, logoY + 91, TEXT);
            g.drawCenteredString(font, "P U P S  V I S U A L", cx, logoY + 108, 0xFF9B91C4);
            g.drawCenteredString(font, "CLIENT  •  1.21.11", cx, logoY + 124, MUTED);

            int px = panelX(), py = cardTop();
            int pw = panelW(), bottom = py + 18 + LABELS.length * 49 + 8;
            g.fill(px - 1, py - 1, px + pw + 1, bottom + 1, 0x553F3670);
            g.fill(px, py, px + pw, bottom, 0xE6101220);
            g.fill(px, py, px + pw, py + 1, 0xFF514477);
            g.drawString(font, "ГЛАВНОЕ МЕНЮ", px + 18, py + 7, 0xFFB8ACDF, false);
            g.drawString(font, "●", px + pw - 27, py + 7, 0xFF8C76D9, false);

            for (int i = 0; i < LABELS.length; i++) {
                int x = px + 12, y = buttonY(i), w = pw - 24;
                boolean hover = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + buttonH();
                int bg = hover ? 0xFF29243E : 0xFF191B2B;
                g.fill(x, y, x + w, y + buttonH(), bg);
                g.fill(x, y, x + 3, y + buttonH(), hover ? 0xFFB49AFF : 0xFF5D4C91);
                g.fill(x + 12, y + 8, x + 38, y + 34, hover ? 0xFF514078 : 0xFF29243E);
                g.drawCenteredString(font, ICONS[i], x + 25, y + 16, i == 4 ? 0xFFFF8D9A : 0xFFD4C5FF);
                g.drawString(font, LABELS[i], x + 49, y + 8, i == 4 ? 0xFFFFA0AA : TEXT, false);
                g.drawString(font, SUBS[i], x + 49, y + 22, 0xFF8E8BA7, false);
                g.drawString(font, "›", x + w - 19, y + 13, hover ? 0xFFD5C5FF : 0xFF77718F, false);
                if (hover) g.fill(x + 4, y + buttonH() - 1, x + w, y + buttonH(), 0xFF8066C8);
            }
            g.drawCenteredString(font, "VP  •  ПУПС-ПОБЕДА", cx, bottom + 10, 0xFF66627D);
            super.render(g, mouseX, mouseY, delta);
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
            if (event.button() != 0) return super.mouseClicked(event, doubleClick);
            int mx = (int) event.x(), my = (int) event.y();
            int x = panelX() + 12, w = panelW() - 24;
            for (int i = 0; i < LABELS.length; i++) {
                int y = buttonY(i);
                if (mx < x || mx > x + w || my < y || my > y + buttonH()) continue;
                Minecraft mc = Minecraft.getInstance();
                switch (i) {
                    case 0 -> mc.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(this));
                    case 1 -> mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(this));
                    case 2 -> mc.setScreen(new LocalAccountsScreen(this));
                    case 3 -> mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(this, mc.options));
                    case 4 -> mc.stop();
                }
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }
        @Override public boolean isPauseScreen() { return false; }
    }

    private static final class LocalAccountsScreen extends Screen {
        private final Screen parent;
        private EditBox nameField;
        private String status = "Локальный offline-профиль — только для серверов без online-mode";
        private int profilePage = 0;
        private static final int PROFILES_PER_PAGE = 5;

        LocalAccountsScreen(Screen parent) {
            super(Component.literal("PupsVisual — Локальные аккаунты"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            clearWidgets();
            int cx = width / 2;
            nameField = new EditBox(font, cx - 112, height / 2 - 92, 224, 22, Component.literal("Ник профиля"));
            nameField.setMaxLength(16);
            nameField.setHint(Component.literal("Например, PupsPlayer"));
            addRenderableWidget(nameField);

            addRenderableWidget(Button.builder(Component.literal("Создать профиль"), b -> createProfile())
                .bounds(cx - 112, height / 2 - 62, 224, 22).build());
            addRenderableWidget(Button.builder(Component.literal("⚡ Автосоздать случайный ник"), b -> autoCreateProfile())
                .bounds(cx - 112, height / 2 - 35, 224, 22).build());

            int pageCount = Math.max(1, (LOCAL_PROFILES.size() + PROFILES_PER_PAGE - 1) / PROFILES_PER_PAGE);
            profilePage = Math.max(0, Math.min(profilePage, pageCount - 1));
            int start = profilePage * PROFILES_PER_PAGE;
            int visible = Math.min(PROFILES_PER_PAGE, Math.max(0, LOCAL_PROFILES.size() - start));
            for (int i = 0; i < visible; i++) {
                final String profile = LOCAL_PROFILES.get(start + i);
                String label = (profile.equals(activeLocalProfile) ? "✓  " : "    ") + profile;
                addRenderableWidget(Button.builder(Component.literal(label), b -> {
                    activeLocalProfile = profile;
                    saveLocalProfiles();
                    boolean applied = applyLocalProfile(profile);
                    status = applied ? "Активен ник: " + profile : "Выбран профиль, но сессию применить не удалось";
                    rebuildWidgets();
                }).bounds(cx - 112, height / 2 - 5 + i * 27, 224, 22).build());
            }

            int actionY = height / 2 - 5 + visible * 27;
            if (pageCount > 1) {
                addRenderableWidget(Button.builder(Component.literal("‹"), b -> { profilePage = Math.max(0, profilePage - 1); rebuildWidgets(); })
                    .bounds(cx - 112, actionY, 42, 20).build());
                addRenderableWidget(Button.builder(Component.literal((profilePage + 1) + " / " + pageCount), b -> {})
                    .bounds(cx - 65, actionY, 130, 20).build());
                addRenderableWidget(Button.builder(Component.literal("›"), b -> { profilePage = Math.min(pageCount - 1, profilePage + 1); rebuildWidgets(); })
                    .bounds(cx + 70, actionY, 42, 20).build());
                actionY += 24;
            }
            addRenderableWidget(Button.builder(Component.literal("Удалить выбранный"), b -> {
                if (activeLocalProfile.isEmpty()) { status = "Сначала выбери профиль"; return; }
                LOCAL_PROFILES.remove(activeLocalProfile);
                activeLocalProfile = LOCAL_PROFILES.isEmpty() ? "" : LOCAL_PROFILES.get(0);
                saveLocalProfiles();
                status = "Профиль удалён";
                rebuildWidgets();
            }).bounds(cx - 112, actionY, 224, 22).build());
            actionY += 26;
            addRenderableWidget(Button.builder(Component.literal("К списку серверов"), b ->
                    Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(this)))
                .bounds(cx - 112, actionY, 224, 22).build());
            addRenderableWidget(Button.builder(Component.literal("Назад"), b -> Minecraft.getInstance().setScreen(parent))
                .bounds(cx - 112, height - 34, 224, 20).build());
        }

        private void createProfile() {
            String name = nameField.getValue().trim();
            if (!name.matches("[A-Za-z0-9_]{3,16}")) {
                status = "Ник: 3–16 символов, только A-Z, 0-9 и _";
                return;
            }
            if (LOCAL_PROFILES.contains(name)) {
                status = "Такой профиль уже существует";
                return;
            }
            LOCAL_PROFILES.add(name);
            activeLocalProfile = name;
            saveLocalProfiles();
            boolean applied = applyLocalProfile(name);
            status = applied ? "Создан и применён ник: " + name : "Профиль создан; не удалось применить сессию";
            nameField.setValue("");
            rebuildWidgets();
        }

        private void autoCreateProfile() {
            String name = randomLocalName();
            LOCAL_PROFILES.add(name);
            activeLocalProfile = name;
            saveLocalProfiles();
            boolean applied = applyLocalProfile(name);
            status = applied ? "Автоник создан и применён: " + name : "Автоник создан, но сессия не применена";
            rebuildWidgets();
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
            g.fill(0, 0, width, height, 0xFF0B0E18);
            g.fill(width / 2 - 170, 0, width / 2 + 170, height, 0xFF101426);
            g.drawCenteredString(font, "VP  /  LOCAL PROFILES", width / 2, 28, 0xFFE7E5FF);
            g.drawCenteredString(font, "ПУПС-ПОБЕДА", width / 2, 44, 0xFFB9C1D8);
            g.drawCenteredString(font, "Локальные профили: " + LOCAL_PROFILES.size(), width / 2, height / 2 - 119, 0xFF9A8BFF);
            if (LOCAL_PROFILES.isEmpty()) g.drawCenteredString(font, "Пока нет профилей — создай первый", width / 2, height / 2 + 2, 0xFFB9C1D8);
            g.drawCenteredString(font, status, width / 2, height - 53, 0xFFB9C1D8);
            g.drawCenteredString(font, "Offline-профиль не является Microsoft-аккаунтом и не войдёт на online-mode сервер.", width / 2, height - 17, 0xFF78839D);
            super.render(g, mouseX, mouseY, delta);
        }

        @Override public boolean isPauseScreen() { return false; }
    }

    public static class Menu extends Screen {
        private static final int[][] GROUPS = {
            {11, 14, 15, 16},            // Combat
            {12},                         // Movement
            {0, 1, 2, 5, 6, 7, 8, 9, 10, 17, 18, 20, 21, 22, 23, 24, 25}, // Visuals
            {3, 4, 19},                   // Player
            {13}                          // Miscellaneous
        };
        private static final String[] GROUP_NAMES = {"COMBAT", "MOVEMENT", "VISUALS", "PLAYER", "MISC"};
        private static final int ACCENT = 0xFFA78BFA;
        private static final int PANEL = 0xEE171522;
        private static final int ROW = 34;
        private int selectedGroup = 0;
        private int scrollOffset = 0;
        private String searchText = "";
        private EditBox searchField;

        public Menu() { super(Component.literal("Pups Visual")); }

        private String moduleKey(int module) {
            return switch (module) {
                case 0 -> "hud"; case 1 -> "watermark"; case 2 -> "arraylist";
                case 3 -> "fullbright"; case 4 -> "fastexp"; case 5 -> "esp";
                case 6 -> "tracers"; case 7 -> "radar"; case 8 -> "targethud";
                case 9 -> "crosshair"; case 10 -> "swinganim"; case 11 -> "attackaura";
                case 12 -> "airstuck"; case 13 -> "serverhelper"; case 14 -> "triggerbot";
                case 15 -> "aimassist"; case 16 -> "macehelper"; case 17 -> "keystrokes"; case 18 -> "entitycounter"; case 19 -> "fastxp"; case 20 -> "tags"; case 21 -> "autoswap"; case 22 -> "arrows"; case 23 -> "optimizer"; case 24 -> "aspectratio"; case 25 -> "solarmanta"; default -> "";
            };
        }

        private String bindName(int module) {
            Integer code = binds.get(moduleKey(module));
            if (code == null) return "—";
            if (code >= 1000) {
                int button = code - 1000;
                return button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE ? "WHEEL" : "M" + (button + 1);
            }
            if (code >= GLFW.GLFW_KEY_A && code <= GLFW.GLFW_KEY_Z) return String.valueOf((char) ('A' + code - GLFW.GLFW_KEY_A));
            if (code >= GLFW.GLFW_KEY_0 && code <= GLFW.GLFW_KEY_9) return String.valueOf((char) ('0' + code - GLFW.GLFW_KEY_0));
            if (code == GLFW.GLFW_KEY_SPACE) return "SPACE";
            if (code == GLFW.GLFW_KEY_LEFT_SHIFT) return "L-SHIFT";
            if (code == GLFW.GLFW_KEY_RIGHT_SHIFT) return "R-SHIFT";
            if (code == GLFW.GLFW_KEY_LEFT_CONTROL) return "L-CTRL";
            if (code == GLFW.GLFW_KEY_RIGHT_CONTROL) return "R-CTRL";
            if (code == GLFW.GLFW_KEY_LEFT_ALT) return "L-ALT";
            if (code == GLFW.GLFW_KEY_RIGHT_ALT) return "R-ALT";
            if (code >= GLFW.GLFW_KEY_F1 && code <= GLFW.GLFW_KEY_F12) return "F" + (code - GLFW.GLFW_KEY_F1 + 1);
            return "KEY";
        }

        private int panelW() { return Math.min(620, Math.max(280, width - 310)); }
        private int panelX() { return Math.max(170, (width - panelW()) / 2 + 72); }
        private int panelTop() { return Math.max(54, (height - 430) / 2); }
        private int rowY(int row) { return panelTop() + 76 + (row - scrollOffset) * ROW; }
        private int sidebarX() { return panelX() - 166; }
        private boolean visibleModule(int index) { return SHORT_NAMES[index].toLowerCase(java.util.Locale.ROOT).contains(searchText.toLowerCase(java.util.Locale.ROOT)); }

        @Override
        protected void init() {
            clearWidgets();
            int x = panelX(), top = panelTop(), w = panelW();
            searchField = new EditBox(font, x + w - 178, top + 14, 158, 20, Component.literal("Поиск модулей"));
            searchField.setMaxLength(32);
            searchField.setHint(Component.literal("Поиск модулей..."));
            searchField.setValue(searchText);
            searchField.setResponder(value -> { searchText = value; scrollOffset = 0; });
            addRenderableWidget(searchField);
        }

        // Refresh entry point for sibling screens; Screen.rebuildWidgets() is protected.
        void refreshMenuWidgets() {
            rebuildWidgets();
        }

        private void finishBind(int code, String label) {
            if (waitingServerBindName != null) {
                String itemName = waitingServerBindName;
                waitingServerBindName = null;
                itemBinds.put(itemName, code);
                itemBindState.put(itemName, false);
                msg("Бинд серверного предмета " + itemName + ": " + label);
            } else if (waitingItemBindName != null) {
                String itemName = waitingItemBindName;
                waitingItemBindName = null;
                itemBinds.put(itemName, code);
                itemBindState.put(itemName, false);
                msg("Бинд предмета " + itemName + ": " + label);
            } else if (waitingBindIndex >= 0) {
                int module = waitingBindIndex;
                waitingBindIndex = -1;
                String key = moduleKey(module);
                binds.put(key, code);
                bindState.put(key, false);
                msg("Бинд " + SHORT_NAMES[module] + ": " + label);
            }
            rebuildWidgets();
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (waitingBindIndex >= 0 || waitingItemBindName != null || waitingServerBindName != null) {
                if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                    waitingBindIndex = -1;
                    waitingItemBindName = null;
                    waitingServerBindName = null;
                    rebuildWidgets();
                    return true;
                }
                int code = event.key();
                if (code != GLFW.GLFW_KEY_UNKNOWN) {
                    finishBind(code, keyLabel(code));
                    return true;
                }
            }
            return super.keyPressed(event);
        }

        @Override
        public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
            if (waitingBindIndex >= 0 || waitingItemBindName != null || waitingServerBindName != null) {
                int code = 1000 + event.button();
                String label = event.button() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE ? "WHEEL" : "MOUSE " + (event.button() + 1);
                finishBind(code, label);
                return true;
            }
            double mx = event.x(), my = event.y();
            int sx = sidebarX(), top = panelTop();
            for (int group = 0; group < GROUPS.length; group++) {
                int cy = top + 66 + group * 39;
                if (mx >= sx + 8 && mx <= sx + 158 && my >= cy && my < cy + 34 && event.button() == 0) { selectedGroup = group; scrollOffset = 0; return true; }
            }
            int x = panelX();
            int visibleRow = 0;
            for (int row = 0; row < GROUPS[selectedGroup].length; row++) {
                int index = GROUPS[selectedGroup][row];
                if (!visibleModule(index)) continue;
                int y = rowY(visibleRow++);
                if (mx < x + 12 || mx >= x + panelW() - 12 || my < y || my >= y + ROW - 3) continue;
                if (event.button() == 1 || (event.button() == 0 && mx >= x + panelW() - 92)) {
                    if (index == 12) Minecraft.getInstance().setScreen(new AirStuckSettings(this));
                    else if (index == 11) Minecraft.getInstance().setScreen(new AttackAuraSettings(this));
                    else if (index == 14) Minecraft.getInstance().setScreen(new TriggerBotSettings(this));
                    else if (index == 15) Minecraft.getInstance().setScreen(new AimAssistSettings(this));
                    else if (index == 16) Minecraft.getInstance().setScreen(new MaceHelperSettings(this));
                    else if (index == 13) Minecraft.getInstance().setScreen(new ServerHelperSettings(this));
                    else Minecraft.getInstance().setScreen(new ModuleSettings(this, index));
                } else if (event.button() == 2) waitingBindIndex = index;
                else if (event.button() == 0) flip(index);
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double hx, double vy) {
            int count = 0; for (int module : GROUPS[selectedGroup]) if (visibleModule(module)) count++;
            int max = Math.max(0, count - Math.max(1, (height - panelTop() - 150) / ROW));
            scrollOffset = Math.max(0, Math.min(max, scrollOffset - (int)Math.signum(vy) * 2));
            return true;
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xE9090B12);
            int x = panelX(), sx = sidebarX(), top = panelTop(), w = panelW();
            // Main window and sidebar
            g.fill(sx + 3, top + 4, x + w + 4, Math.min(height - 24, top + 470), 0x66000000);
            g.fill(sx, top, sx + 166, Math.min(height - 28, top + 470), 0xFF11141E);
            g.fill(x, top, x + w, Math.min(height - 28, top + 470), 0xFF11141E);
            g.fill(sx, top, sx + 166, top + 3, ACCENT);
            g.fill(x, top, x + w, top + 3, ACCENT);
            g.drawString(font, "PUPS", sx + 17, top + 17, 0xFFFFFFFF, true);
            g.drawString(font, "VISUAL CLIENT", sx + 17, top + 31, 0xFF9BA3B8, false);
            g.fill(sx + 12, top + 52, sx + 154, top + 53, 0xFF303747);
            for (int group = 0; group < GROUPS.length; group++) {
                int cy = top + 66 + group * 39;
                boolean active = selectedGroup == group;
                g.fill(sx + 8, cy, sx + 158, cy + 32, active ? 0xFF29243B : (mx >= sx + 8 && mx <= sx + 158 && my >= cy && my < cy + 32 ? 0xFF202635 : 0xFF151A26));
                if (active) g.fill(sx + 8, cy + 5, sx + 11, cy + 27, ACCENT);
                g.drawString(font, GROUP_NAMES[group], sx + 20, cy + 12, active ? 0xFFFFFFFF : 0xFF9AA4B8, false);
                int count = 0; for (int module : GROUPS[group]) if (visibleModule(module)) count++;
                g.drawString(font, String.valueOf(count), sx + 140, cy + 12, 0xFF727D92, false);
            }
            g.drawString(font, "v1.21.11  •  FABRIC", sx + 14, top + 440, 0xFF68748A, false);
            // Content header
            g.drawString(font, GROUP_NAMES[selectedGroup], x + 20, top + 17, 0xFFFFFFFF, true);
            g.drawString(font, "Управление модулями и настройками", x + 20, top + 34, 0xFF929DB2, false);
            g.fill(x + 18, top + 55, x + w - 18, top + 56, 0xFF303747);
            int shown = 0;
            for (int index : GROUPS[selectedGroup]) if (visibleModule(index)) shown++;
            g.drawString(font, "МОДУЛИ  /  " + shown, x + 20, top + 64, 0xFF7F8BA2, false);
            int row = 0;
            for (int index : GROUPS[selectedGroup]) {
                if (!visibleModule(index)) continue;
                int y = rowY(row++);
                if (y + ROW > height - 44) break;
                boolean hover = mx >= x + 12 && mx < x + w - 12 && my >= y && my < y + ROW - 3;
                boolean enabled = ON[index];
                g.fill(x + 12, y, x + w - 12, y + ROW - 3, hover ? 0xFF252D3D : 0xFF191F2B);
                g.fill(x + 22, y + 9, x + 24, y + ROW - 12, enabled ? ACCENT : 0xFF414B5E);
                g.drawString(font, SHORT_NAMES[index], x + 34, y + 7, enabled ? 0xFFF4F2FF : 0xFFD0D6E2, false);
                g.drawString(font, "BIND  " + bindName(index) + "   •   ПКМ: настройки   •   СКМ: бинд", x + 34, y + 19, 0xFF778399, false);
                int tx = x + w - 76, ty = y + 9;
                g.fill(tx, ty, tx + 48, ty + 16, enabled ? 0xFF51427A : 0xFF303949);
                g.fill(enabled ? tx + 34 : tx + 3, ty + 3, enabled ? tx + 45 : tx + 14, ty + 13, enabled ? 0xFFE9E1FF : 0xFF8A96AA);
            }
            if (shown == 0) g.drawCenteredString(font, "Ничего не найдено — измени запрос", x + w / 2, top + 112, 0xFF929DB2);
            String hint = waitingBindIndex >= 0 ? "НАЖМИ КЛАВИШУ ДЛЯ БИНДА  •  ESC — ОТМЕНА" : "ЛКМ — ВКЛ/ВЫКЛ     ПКМ — НАСТРОЙКИ     СКМ — БИНД     ESC — ВЫХОД";
            g.drawCenteredString(font, hint, width / 2, height - 18, 0xFF929DB2);
            super.render(g, mx, my, delta);
        }

        @Override public boolean isPauseScreen() { return false; }
    }

    private static class ModuleSettings extends Screen {
        protected final Screen parent;
        protected final int module;
        ModuleSettings(Screen parent, int module) { super(Component.literal("Настройки")); this.parent = parent; this.module = module; }
        private void addToggle(int x, int y, String label, java.util.function.BooleanSupplier get, java.util.function.Consumer<Boolean> set) {
            Button b = Button.builder(Component.literal(label + ": " + (get.getAsBoolean() ? "ВКЛ" : "ВЫКЛ")), btn -> {
                set.accept(!get.getAsBoolean()); btn.setMessage(Component.literal(label + ": " + (get.getAsBoolean() ? "ВКЛ" : "ВЫКЛ")));
            }).bounds(x, y, 290, 20).build(); addRenderableWidget(b);
        }
        private void addCycle(int x, int y, String label, java.util.function.Supplier<String> value, Runnable action) {
            Button b = Button.builder(Component.literal(label + ": " + value.get()), btn -> { action.run(); btn.setMessage(Component.literal(label + ": " + value.get())); }).bounds(x,y,290,20).build(); addRenderableWidget(b);
        }
        @Override protected void init() {
            int x=width/2-145, y=55;
            switch (module) {
                case 0 -> { addToggle(x,y,"Показывать ФПС",()->hudFps,v->hudFps=v); y+=25; addToggle(x,y,"Показывать время",()->hudTime,v->hudTime=v); y+=25; addToggle(x,y,"Показывать координаты",()->hudCoords,v->hudCoords=v); y+=25; addToggle(x,y,"Скорость",()->hudSpeed,v->hudSpeed=v); y+=25; addToggle(x,y,"Направление",()->hudDirection,v->hudDirection=v); }
                case 1 -> addCycle(x,y,"Цвет водяного знака",()->colName(),()->{chColor=(chColor+1)%5;visualColor=crossColor();});
                case 2 -> addCycle(x,y,"Цвет списка модулей",()->colName(),()->{chColor=(chColor+1)%5;visualColor=crossColor();});
                case 3 -> addCycle(x,y,"Яркость",()->fmt(gammaValue),()->gammaValue=gammaValue>=200?50:gammaValue+25);
                case 4 -> addCycle(x,y,"Радиус поиска опыта",()->fmt(fastExpRadius),()->fastExpRadius=fastExpRadius>=32?4:fastExpRadius+4);
                case 5,6 -> { addCycle(x,y,"Дальность",()->fmt(espRange),()->espRange=espRange>=120?20:espRange+20); y+=25; addToggle(x,y,"Игроки и мобы",()->espPlayers&&espMobs,v->{espPlayers=v;espMobs=v;}); y+=25; addCycle(x,y,"Цвет",()->colName(),()->{chColor=(chColor+1)%5;visualColor=crossColor();}); }
                case 7 -> { addCycle(x,y,"Радиус радара",()->fmt(radarRange),()->radarRange=radarRange>=100?20:radarRange+10); y+=25; addCycle(x,y,"Цвет точек",()->colName(),()->{chColor=(chColor+1)%5;visualColor=crossColor();}); }
                case 8 -> addCycle(x,y,"Положение HUD",()->"справа снизу",()->{});
                case 9 -> { addCycle(x,y,"Размер прицела",()->String.valueOf(chSize),()->chSize=chSize>=10?2:chSize+2); y+=25; addCycle(x,y,"Промежуток",()->String.valueOf(chGap),()->chGap=chGap>=10?0:chGap+2); y+=25; addCycle(x,y,"Цвет",()->colName(),()->{chColor=(chColor+1)%5;visualColor=crossColor();}); y+=25; addCycle(x,y,"Стиль",()->styleNameRu(),()->chStyle=(chStyle+1)%3); }
                case 10 -> { addCycle(x,y,"Размер анимации",()->String.valueOf(swingSize),()->swingSize=swingSize>=40?10:swingSize+5); y+=25; addCycle(x,y,"Цвет анимации",()->colName(),()->{chColor=(chColor+1)%5;visualColor=crossColor();}); }
                case 13 -> addCycle(x,y,"Помощник сервера",()->"бинды предметов",()->{});
                case 20 -> { addToggle(x,y,"Показывать Tags",()->tagsEnabled,v->{tagsEnabled=v;ON[20]=v;}); y+=25;
                    addCycle(x,y,"Дальность Tags",()->fmt(espRange),()->espRange=espRange>=120?20:espRange+20); }
                case 21 -> { addToggle(x,y,"Auto Swap",()->autoSwapEnabled,v->{autoSwapEnabled=v;ON[21]=v;}); y+=25;
                    addCycle(x,y,"Что пополнять",()->autoSwapModeName(),()->autoSwapMode=(autoSwapMode+1)%7); y+=25;
                    addCycle(x,y,"Быстрый выбор (G)",()->quickSwapMode==1?"Тотем":"Сфера",()->quickSwapMode=(quickSwapMode+1)%2); }
                case 22 -> { addCycle(x,y,"Дистанция стрелок",()->arrowsDistance+" px",()->arrowsDistance=arrowsDistance>=150?35:arrowsDistance+10); y+=25;
                    addCycle(x,y,"Размер стрелок",()->arrowsSize+" px",()->arrowsSize=arrowsSize>=14?5:arrowsSize+1); }
                case 24 -> { addCycle(x,y,"Пресет (Right Shift)",()->getAspectPresetName(),()->aspectPreset=(aspectPreset+1)%ASPECT_PRESET_NAMES.length); y+=25;
                    addCycle(x,y,"Custom ratio",()->String.format(Locale.ROOT,"%.2f",customAspectRatio),()->{aspectPreset=ASPECT_PRESET_NAMES.length-1;setCustomAspectRatio(customAspectRatio>=3.0f?0.5f:customAspectRatio+0.25f);}); }
                case 25 -> { addCycle(x,y,"Стиль взмаха",()->SolarMantaRenderer.getStyle()==0?"Плавный":"Энергичный",()->SolarMantaRenderer.setStyle(SolarMantaRenderer.getStyle()+1)); y+=25;
                    addToggle(x,y,"Частицы следа",()->SolarMantaRenderer.hasParticles(),SolarMantaRenderer::setParticles); }
                case 23 -> { addToggle(x,y,"Снижать частицы",()->optimizerParticles,v->{optimizerParticles=v;applyOptimizer(ON[23]);}); y+=25;
                    addToggle(x,y,"Убрать листву (нужен Mixin/resource pack)",()->optimizerFoliage,v->optimizerFoliage=v); y+=25;
                    addToggle(x,y,"Убрать траву (нужен Mixin/resource pack)",()->optimizerGrass,v->optimizerGrass=v); y+=25;
                    addToggle(x,y,"Убрать цветы (нужен Mixin/resource pack)",()->optimizerFlowers,v->optimizerFlowers=v); y+=25;
                    addToggle(x,y,"Убрать наросты (нужен Mixin/resource pack)",()->optimizerGrowth,v->optimizerGrowth=v); y+=25;
                    addCycle(x,y,"Применить оптимизацию",()->ON[23]?"ВКЛ":"ВЫКЛ",()->applyOptimizer(ON[23])); }
                default -> addCycle(x,y,"Нет дополнительных параметров",()->"—",()->{});
            }
            addRenderableWidget(Button.builder(Component.literal("Назад"),b->Minecraft.getInstance().setScreen(parent)).bounds(x,height-45,290,20).build());
        }
        @Override public void render(GuiGraphics g,int mx,int my,float delta) { drawSettingsFrame(g, width, height, font, "PUPS VISUAL  /  "+NAMES[module], "Настройки модуля"); super.render(g,mx,my,delta); }
        @Override public boolean isPauseScreen(){return false;}
    }

    private static class AttackAuraSettings extends Screen {
        private final Screen parent;
        AttackAuraSettings(Screen parent) { super(Component.literal("Настройки Attack Aura")); this.parent = parent; }
        @Override protected void init() {
            int x = width / 2 - 150, y = 72;
            addRenderableWidget(Button.builder(Component.literal("Только критические удары: " + (kaCritOnly ? "ВКЛ" : "ВЫКЛ")), b -> {
                kaCritOnly = !kaCritOnly;
                b.setMessage(Component.literal("Только критические удары: " + (kaCritOnly ? "ВКЛ" : "ВЫКЛ")));
            }).bounds(x, y, 300, 24).build()); y += 34;
            addRenderableWidget(Button.builder(Component.literal("Радиус поиска: " + fmt(kaRange)), b -> {
                kaRange = kaRange >= 6.0 ? 2.5 : Math.min(6.0, kaRange + 0.5);
                b.setMessage(Component.literal("Радиус поиска: " + fmt(kaRange)));
            }).bounds(x, y, 300, 24).build()); y += 34;
            addRenderableWidget(Button.builder(Component.literal("Режим: свободная автоатака (без наведения)"), b -> {})
                    .bounds(x, y, 300, 24).build()); y += 34;
            addRenderableWidget(Button.builder(Component.literal("Цель: ближайшая в радиусе"), b -> {})
                    .bounds(x, y, 300, 24).build()); y += 42;
            addRenderableWidget(Button.builder(Component.literal("Назад"), b -> Minecraft.getInstance().setScreen(parent))
                    .bounds(x, Math.min(y, height - 42), 300, 24).build());
        }
        @Override public void render(GuiGraphics g, int mx, int my, float delta) {
            drawSettingsFrame(g, width, height, font, "COMBAT  /  ATTACK AURA", "Свободная автоатака • камера не поворачивается");
            super.render(g, mx, my, delta);
        }
        @Override public boolean isPauseScreen() { return false; }
    }

    private static class ServerHelperSettings extends Screen {
        private final Screen parent;
        private int scrollOffset = 0;
        ServerHelperSettings(Screen parent) { super(Component.literal("Server Helper — бинды")); this.parent = parent; }

        @Override protected void init() {
            int x = width / 2 - 165;
            int rowHeight = 24;
            int visibleRows = Math.max(4, (height - 205) / rowHeight);
            int maxScroll = Math.max(0, SERVER_ITEMS.length - visibleRows);
            scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));
            int end = Math.min(SERVER_ITEMS.length, scrollOffset + visibleRows);
            int y = 68;
            for (int i = scrollOffset; i < end; i++) {
                String item = SERVER_ITEMS[i];
                Integer code = itemBinds.get(item);
                String label = waitingServerBindName != null && waitingServerBindName.equals(item)
                        ? "НАЖМИ КЛАВИШУ..." : code == null ? "нет" : keyLabel(code);
                addRenderableWidget(Button.builder(Component.literal(item + "  ·  " + label), b -> {
                    waitingBindIndex = -1;
                    waitingItemBindName = null;
                    waitingServerBindName = item;
                    b.setMessage(Component.literal(item + "  ·  НАЖМИ КЛАВИШУ..."));
                    msg("Нажми клавишу или кнопку мыши для «" + item + "». ESC отменяет.");
                }).bounds(x, y, 250, 20).build());
                addRenderableWidget(Button.builder(Component.literal("×"), b -> {
                    itemBinds.remove(item); itemBindState.remove(item);
                    rebuildWidgets(); msg("Бинд снят: " + item);
                }).bounds(x + 255, y, 35, 20).build());
                y += rowHeight;
            }
            addRenderableWidget(Button.builder(Component.literal("Добавить игрока под прицелом в друзья"), b -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Player p && p != mc.player) {
                    String name = p.getName().getString().toLowerCase(Locale.ROOT);
                    FRIENDS.add(name); saveFriends(); msg("Друг добавлен: " + name);
                } else msg("Наведи прицел на игрока и нажми кнопку");
            }).bounds(x, height - 102, 290, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Друзья: " + FRIENDS.size()), b ->
                    msg(FRIENDS.isEmpty() ? "Список друзей пуст" : "Друзья: " + String.join(", ", FRIENDS)))
                    .bounds(x, height - 76, 290, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Назад"), b -> Minecraft.getInstance().setScreen(parent))
                    .bounds(x, height - 48, 290, 20).build());
        }

        @Override public boolean keyPressed(KeyEvent event) {
            if (waitingServerBindName != null) {
                if (event.key() == GLFW.GLFW_KEY_ESCAPE) { waitingServerBindName = null; rebuildWidgets(); return true; }
                if (event.key() != GLFW.GLFW_KEY_UNKNOWN) {
                    String item = waitingServerBindName; waitingServerBindName = null;
                    itemBinds.put(item, event.key()); itemBindState.put(item, false);
                    rebuildWidgets(); msg("Бинд " + item + ": " + keyLabel(event.key())); return true;
                }
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) { Minecraft.getInstance().setScreen(parent); return true; }
            return super.keyPressed(event);
        }
        @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
            if (waitingServerBindName != null) {
                String item = waitingServerBindName; waitingServerBindName = null;
                int code = 1000 + event.button(); itemBinds.put(item, code); itemBindState.put(item, false);
                rebuildWidgets(); msg("Бинд " + item + ": MOUSE " + (event.button()+1)); return true;
            }
            return super.mouseClicked(event, doubleClick);
        }
        @Override public boolean mouseScrolled(double mx, double my, double hx, double vy) {
            int visibleRows = Math.max(4, (height - 205) / 24);
            int maxScroll = Math.max(0, SERVER_ITEMS.length - visibleRows);
            int next = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(vy) * 2));
            if (next != scrollOffset) { scrollOffset = next; rebuildWidgets(); }
            return true;
        }
        @Override public void render(GuiGraphics g, int mx, int my, float delta) {
            drawSettingsFrame(g, width, height, font, "SERVER HELPER  /  ITEM BINDS", "Бинды предметов • друзья • прокрутка списка");
            g.drawCenteredString(font, "Предмет ищется по всему инвентарю; если он не на панели, слот будет обменян.", width / 2, height - 25, 0xFFB8C5D8);
            super.render(g, mx, my, delta);
        }
        @Override public boolean isPauseScreen() { return false; }
    }

    private static class TriggerBotSettings extends Screen {
        private final Screen parent;
        TriggerBotSettings(Screen parent) { super(Component.literal("Настройки Trigger Trainer")); this.parent = parent; }
        @Override protected void init() {
            int x = width / 2 - 145, y = 85;
            addRenderableWidget(Button.builder(Component.literal("Радиус атаки: 3 блока (по прицелу)"), b -> {})
                    .bounds(x, y, 290, 20).build()); y += 28;
            addRenderableWidget(Button.builder(Component.literal("Автоатака: " + (triggerAutoAttack ? "ВКЛ" : "ВЫКЛ")), b -> {
                triggerAutoAttack = !triggerAutoAttack;
                b.setMessage(Component.literal("Автоатака: " + (triggerAutoAttack ? "ВКЛ" : "ВЫКЛ")));
            }).bounds(x, y, 290, 20).build()); y += 28;
            addRenderableWidget(Button.builder(Component.literal("Назад"), b -> Minecraft.getInstance().setScreen(parent))
                    .bounds(x, y, 290, 20).build());
        }
        @Override public void render(GuiGraphics g, int mx, int my, float d) {
            drawSettingsFrame(g, width, height, font, "COMBAT  /  TRIGGER BOT", "Автоматизация атаки цели под прицелом");
            super.render(g, mx, my, d);
        }
        @Override public boolean isPauseScreen() { return false; }
    }

    private static class AimAssistSettings extends Screen {
        private final Screen parent;
        AimAssistSettings(Screen parent) { super(Component.literal("Настройки Aim Assist")); this.parent = parent; }
        @Override protected void init() {
            int x = width / 2 - 145, y = 85;
            addRenderableWidget(Button.builder(Component.literal("Дальность: 3 блока"), b -> {}).bounds(x, y, 290, 20).build()); y += 28;
            addRenderableWidget(Button.builder(Component.literal("Скорость наведения: высокая, без рывков"), b -> {}).bounds(x, y, 290, 20).build()); y += 28;
            addRenderableWidget(Button.builder(Component.literal("Наведение на ближайшего игрока"), b -> {}).bounds(x, y, 290, 20).build()); y += 28;
            addRenderableWidget(Button.builder(Component.literal("Назад"), b -> Minecraft.getInstance().setScreen(parent)).bounds(x, y, 290, 20).build());
        }
        @Override public void render(GuiGraphics g, int mx, int my, float d) {
            drawSettingsFrame(g, width, height, font, "COMBAT  /  AIM ASSIST", "Параметры наведения");
            super.render(g, mx, my, d);
        }
        @Override public boolean isPauseScreen() { return false; }
    }

    private static class AirStuckSettings extends Screen {
        private final Screen parent;
        AirStuckSettings(Screen parent) { super(Component.literal("Настройки аир-стака")); this.parent=parent; }
        @Override protected void init() {
            addRenderableWidget(Button.builder(Component.literal("Состояние: " + (ON[12] ? "ВКЛ" : "ВЫКЛ")), b -> {
                flip(12); b.setMessage(Component.literal("Состояние: " + (ON[12] ? "ВКЛ" : "ВЫКЛ")));
            }).bounds(width/2-140, height/2-10, 280, 20).build());
            addRenderableWidget(Button.builder(Component.literal("Назад"), b -> Minecraft.getInstance().setScreen(parent))
                .bounds(width/2-140,height/2+20,280,20).build());
        }
        @Override public void render(GuiGraphics g,int mx,int my,float delta) {
            drawSettingsFrame(g, width, height, font, "MOVEMENT  /  AIR STUCK", "Управление заморозкой движения и гравитации");
            super.render(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen() { return false; }
    }

    private static class MaceHelperSettings extends Screen {
        private final Screen parent;
        MaceHelperSettings(Screen parent) { super(Component.literal("Настройки Mace Helper")); this.parent = parent; }
        @Override protected void init() {
            int x = width / 2 - 150, y = 68;
            Integer current = itemBinds.get("windcharge");
            String bindLabel = current == null ? "нет" : current >= 1000 ? "MOUSE " + (current - 999) : keyLabel(current);
            addRenderableWidget(Button.builder(Component.literal("Бинд запуска зарядом ветра: " + bindLabel), b -> {
                waitingBindIndex = -1; waitingServerBindName = null; waitingItemBindName = "windcharge";
                Minecraft.getInstance().setScreen(parent);
                if (parent instanceof Menu menu) menu.refreshMenuWidgets();
                msg("Нажми клавишу или кнопку мыши для запуска. ESC отменяет.");
            }).bounds(x, y, 300, 22).build()); y += 29;
            addMaceToggle(x, y, "Усиление урона / ожидание падения", 0); y += 27;
            addMaceToggle(x, y, "Автоматически брать булаву", 1); y += 27;
            addMaceToggle(x, y, "Оставлять булаву после приземления", 2); y += 27;
            addMaceToggle(x, y, "Помощь наведению Attack Aura", 3); y += 27;
            addMaceToggle(x, y, "Проверять препятствие сверху", 4); y += 30;
            addRenderableWidget(Button.builder(Component.literal("Назад"), b -> Minecraft.getInstance().setScreen(parent))
                    .bounds(x, Math.min(y, height - 42), 300, 22).build());
        }
        private void addMaceToggle(int x, int y, String label, int which) {
            boolean value = switch (which) { case 0 -> maceDamageBoost; case 1 -> maceAutoEquip; case 2 -> maceKeepAfterFall; case 3 -> maceAssistAuraAim; default -> maceClearObstacles; };
            addRenderableWidget(Button.builder(Component.literal(label + ": " + (value ? "ВКЛ" : "ВЫКЛ")), b -> {
                switch (which) {
                    case 0 -> { maceDamageBoost = !maceDamageBoost; maxMaceDamage = maceDamageBoost; }
                    case 1 -> maceAutoEquip = !maceAutoEquip;
                    case 2 -> maceKeepAfterFall = !maceKeepAfterFall;
                    case 3 -> maceAssistAuraAim = !maceAssistAuraAim;
                    default -> maceClearObstacles = !maceClearObstacles;
                }
                boolean now = switch (which) { case 0 -> maceDamageBoost; case 1 -> maceAutoEquip; case 2 -> maceKeepAfterFall; case 3 -> maceAssistAuraAim; default -> maceClearObstacles; };
                b.setMessage(Component.literal(label + ": " + (now ? "ВКЛ" : "ВЫКЛ")));
            }).bounds(x, y, 300, 22).build());
        }
        @Override public void render(GuiGraphics g, int mx, int my, float delta) {
            drawSettingsFrame(g, width, height, font, "COMBAT  /  MACE HELPER", "Wind Charge • автосмена булавы • контроль падения");
            super.render(g, mx, my, delta);
        }
        @Override public boolean isPauseScreen() { return false; }
    }

    private static void drawSettingsFrame(GuiGraphics g, int width, int height, net.minecraft.client.gui.Font font, String title, String subtitle) {
        g.fill(0, 0, width, height, 0xE9090B12);
        int left = width / 2 - 190, right = width / 2 + 190;
        int top = 22, bottom = height - 18;
        g.fill(left + 4, top + 4, right + 4, bottom + 4, 0x66000000);
        g.fill(left, top, right, bottom, 0xFF11141E);
        g.fill(left, top, right, top + 3, 0xFFA78BFA);
        g.drawCenteredString(font, title, width / 2, 34, 0xFFFFFFFF);
        g.drawCenteredString(font, subtitle, width / 2, 48, 0xFF929DB2);
        g.fill(left + 18, 64, right - 18, 65, 0xFF303747);
    }

    private static String autoSwapModeName() { return switch(autoSwapMode) { case 1 -> "Мечи"; case 2 -> "Тотемы"; case 3 -> "Эндер-жемчуг"; case 4 -> "Щиты"; case 5 -> "Талисманы/сферы"; case 6 -> "Любой предмет"; default -> "Тот же тип предмета"; }; }
    private static String fmt(double v) { return String.format(Locale.ROOT, "%.1f", v); }
        private static String colName() { return switch(chColor) { case 1 -> "Зелёный"; case 2 -> "Красный"; case 3 -> "Белый"; case 4 -> "Жёлтый"; default -> "Голубой"; }; }
    private static String styleName() { return chStyle == 1 ? "Точка" : chStyle == 2 ? "Круг" : "Крест"; }
    private static String styleNameRu() { return styleName(); }

}

/* -------------------------------------------------------------------------
 * PupsVisual single-file compatibility layer.
 * These classes replace the original Nebula-bound classes with small helpers
 * that use only Java primitives and the existing PupsVisualClient settings.
 * Nebula event buses, settings framework, mixins and packet queues are not
 * present in this project, so those framework-specific hooks are intentionally
 * not faked here.
 * ------------------------------------------------------------------------- */

final class PupsModuleRewrites {
    private PupsModuleRewrites() {}
    static void initialize() { /* No Nebula chat-rewrite subsystem is installed. */ }
    static boolean handleChat(String message) { return true; }
}

final class AutoSprint {
    private static final AutoSprint INSTANCE = new AutoSprint();
    private boolean enabled;
    private boolean keepSprint;
    private boolean ignoreBlindness;
    private AutoSprint() {}
    static AutoSprint getInstance() { return INSTANCE; }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean value) { enabled = value; }
    void setKeepSprint(boolean value) { keepSprint = value; }
    void setIgnoreBlindness(boolean value) { ignoreBlindness = value; }
    boolean preservesAttackSprint() { return enabled && keepSprint; }
    boolean ignoresBlindness() { return enabled && ignoreBlindness; }
}

final class MaceHelper {
    private static final MaceHelper INSTANCE = new MaceHelper();
    private boolean enabled;
    private MaceHelper() {}
    static MaceHelper getInstance() { return INSTANCE; }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean value) {
        enabled = value;
        PupsVisualClient.autoMace = value;
        PupsVisualClient.maceAutoEquip = value;
    }
    boolean isMaxDamageEnabled() { return PupsVisualClient.maxMaceDamage; }
    void setMaxDamageEnabled(boolean value) { PupsVisualClient.maxMaceDamage = value; }
}

final class SwordAnimations {
    private static final SwordAnimations INSTANCE = new SwordAnimations();
    private boolean enabled;
    private float swingStrength = 1.0f;
    private SwordAnimations() {}
    static SwordAnimations getInstance() { return INSTANCE; }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean value) { enabled = value; }
    float getSwingStrength() { return swingStrength; }
    void setSwingStrength(float value) { swingStrength = Math.max(0.0f, Math.min(20.0f, value)); }
    boolean shouldOverrideSwingDuration() { return enabled; }
}

final class AspectRatio {
    private static final AspectRatio INSTANCE = new AspectRatio();
    private float aspectRatio = 16.0f / 9.0f;
    private AspectRatio() {}
    static AspectRatio getInstance() { return INSTANCE; }
    float getAspectRatio() { return aspectRatio; }
    void setAspectRatio(float value) {
        if (Float.isFinite(value) && value >= 0.25f && value <= 4.0f) aspectRatio = value;
    }
    int projectionWidth(int framebufferHeight, int originalWidth) {
        if (framebufferHeight <= 0) return originalWidth;
        return Math.max(1, Math.round(framebufferHeight * aspectRatio));
    }
}

final class HolyTimeRotationController {
    private HolyTimeRotationController() {}
    static float wrapDegrees(float angle) {
        angle %= 360.0f;
        if (angle >= 180.0f) angle -= 360.0f;
        if (angle < -180.0f) angle += 360.0f;
        return angle;
    }
    static float approach(float current, float target, float maxStep) {
        float delta = wrapDegrees(target - current);
        float step = Math.max(0.0f, Math.min(Math.abs(delta), Math.abs(maxStep)));
        return wrapDegrees(current + Math.copySign(step, delta));
    }
    static float approachPitch(float current, float target, float maxStep) {
        float delta = target - current;
        return current + Math.copySign(Math.min(Math.abs(delta), Math.abs(maxStep)), delta);
    }
    static void rotate(Player player, LivingEntity entity, boolean maceAssist) {
        if (player == null || entity == null || !entity.isAlive()) return;
        net.minecraft.world.phys.AABB box = entity.getBoundingBox();
        double contractXZ = Math.min(entity.getBbWidth() * 0.16, 0.09);
        double contractY = Math.min(entity.getBbHeight() * 0.10, 0.15);
        double minX = box.minX + contractXZ, maxX = box.maxX - contractXZ;
        double minY = box.minY + contractY, maxY = box.maxY - contractY;
        double minZ = box.minZ + contractXZ, maxZ = box.maxZ - contractXZ;
        Vec3 eyes = player.getEyePosition();
        Vec3 velocity = entity.getDeltaMovement().scale(0.15);
        double tx = clamp(entity.getX() + velocity.x, minX, maxX);
        double aimHeight = maceAssist ? 0.52 : 0.66;
        double ty = clamp(entity.getY() + entity.getBbHeight() * aimHeight + velocity.y, minY, maxY);
        double tz = clamp(entity.getZ() + velocity.z, minZ, maxZ);
        double dx = tx - eyes.x, dy = ty - eyes.y, dz = tz - eyes.z;
        if (dx * dx + dy * dy + dz * dz < 1.0E-8) return;
        float targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        // Speeds are adapted from the supplied HolyTime controller to 20 client ticks/sec.
        player.setYRot(approach(player.getYRot(), targetYaw, 6.0f));
        player.setXRot(Math.max(-89.0f, Math.min(89.0f, approachPitch(player.getXRot(), targetPitch, 4.5f))));
    }
    static float yawTo(double fromX, double fromZ, double toX, double toZ) {
        return wrapDegrees((float)(Math.toDegrees(Math.atan2(toZ - fromZ, toX - fromX)) - 90.0));
    }
    static float pitchTo(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        double dx = toX - fromX, dy = toY - fromY, dz = toZ - fromZ;
        return (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
    }
    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }
}

final class NoRender {
    private static final NoRender INSTANCE = new NoRender();
    private boolean enabled;
    private NoRender() {}
    static NoRender getInstance() { return INSTANCE; }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean value) { enabled = value; }
    boolean isOverlayDisabled(String overlayName) {
        // Overlay suppression must be connected to a Fabric render mixin to
        // affect Minecraft rendering; this method only reports module state.
        return enabled && overlayName != null && !overlayName.isBlank();
    }
}

final class ShulkerPreview {
    private static final ShulkerPreview INSTANCE = new ShulkerPreview();
    private boolean enabled;
    private ShulkerPreview() {}
    static ShulkerPreview getInstance() { return INSTANCE; }
    boolean isEnabled() { return enabled; }
    void setEnabled(boolean value) { enabled = value; }
    // Rendering item-container previews needs a dedicated GUI render callback
    // and version-specific container component handling; no Nebula hooks remain.
}

// Solar Manta world renderer is embedded here so the feature ships in this single Java file.
package com.pups.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Shader-free world renderer for the Solar Manta visual.
 * Uses Minecraft's built-in debug quad pipeline; no custom shader or texture is loaded.
 * Geometry, flight path, wing deformation, horns, tail, wake history and dust
 * follow the supplied SolarManta implementation.
 */
final class SolarMantaRenderer {
    private SolarMantaRenderer() {}

    private static final int HIST = 256;
    private static final double[] hx = new double[HIST], hy = new double[HIST], hz = new double[HIST], ht = new double[HIST];
    private static int head, used;
    private static Object owner;
    private static long epoch, last;
    private static double ax, ay, az, t, fade;
    private static Vec3 cameraPos;
    private static Camera camera;
    private static VertexConsumer out;
    private static Matrix4f pose;
    private static final Vector3f[] mesh = new Vector3f[4096];
    private static final Vector3f at = new Vector3f(), next = new Vector3f(), right = new Vector3f(), up = new Vector3f(), delta = new Vector3f();
    private static double dx, dy, dz, cx, cy, cz, sa, ca, bank, pitch, beat;
    private static boolean particles = true;
    private static int style;

    static { for (int i = 0; i < mesh.length; i++) mesh[i] = new Vector3f(); }

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(SolarMantaRenderer::render);
    }

    public static void setStyle(int value) { style = Math.floorMod(value, 2); }
    public static int getStyle() { return style; }
    public static void setParticles(boolean value) { particles = value; }
    public static boolean hasParticles() { return particles; }

    private static void render(WorldRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !PupsVisualClient.ON[25]) {
            owner = null; used = 0; return;
        }
        PoseStack matrices = context.matrixStack();
        if (matrices == null || context.consumers() == null) return;
        var player = mc.player;
        long now = System.nanoTime();
        double x = player.getX(), y = player.getY(), z = player.getZ();
        if (owner != player || now < last || now - last > 3_500_000_000L || Math.hypot(ax - x, az - z) > 18 || Math.abs(ay - y) > 12) {
            owner = player; used = 0; epoch = last = now; ax = x; ay = y; az = z;
        }
        double k = 1.0 - Math.exp(-5.0 * (now - last) * 1.0e-9);
        ax += (x - ax) * k; ay += (y - ay) * k; az += (z - az) * k;
        t = (now - epoch) * 1.0e-9; last = now;
        remember(); fade = ease(t / 1.35);
        if (t < 0.01) return;

        camera = context.camera();
        cameraPos = camera.position();
        matrices.pushPose();
        try {
            pose = matrices.last().pose();
            // Vanilla position/color debug pipeline; deliberately no custom shader.
            out = context.consumers().getBuffer(RenderType.debugQuads());
            // WorldRenderContext supplies a camera-translated pose stack. Keep vertices in world coordinates.
            dx = ax; dy = ay; dz = az;
            pose(t); skin(1); skin(-1); horn(1); horn(-1); tail();
            wake();
            if (particles) dust();
        } finally {
            matrices.popPose(); out = null; pose = null; cameraPos = null; camera = null;
        }
    }

    private static double ease(double a) { a = Math.max(0, Math.min(1, a)); return a * a * (3 - 2 * a); }
    private static void remember() {
        if (used == 0 || t - ht[head] >= 1.0 / 48.0) {
            head = (head + 1) % HIST; used = Math.min(HIST, used + 1);
            hx[head] = ax; hy[head] = ay; hz[head] = az; ht[head] = t;
        }
    }
    private static void history(double time, Vector3f p) {
        if (used == 0 || time >= t) return;
        int i = head; double x = ax, y = ay, z = az, stamp = t;
        for (int n = 0; n < used; n++) {
            if (time >= ht[i] || n == used - 1) {
                double den = Math.max(1.0e-8, stamp - ht[i]);
                double k = Math.max(0, Math.min(1, (stamp - time) / den));
                p.add((float)(x - ax + k * (hx[i] - x)), (float)(y - ay + k * (hy[i] - y)), (float)(z - az + k * (hz[i] - z)));
                return;
            }
            stamp = ht[i]; x = hx[i]; y = hy[i]; z = hz[i]; i = (i + HIST - 1) % HIST;
        }
    }
    private static double heading(double u) { return 3.64 + u * 0.635 + 0.22 * Math.sin(0.79 * u); }
    private static double reach(double u) { return 4.35 + 0.66 * Math.sin(0.85 * u - 0.48); }
    private static double height(double u) { return 4.18 + 1.18 * Math.cos(u * 0.96) + 0.25 * Math.sin(u * 1.94); }
    private static void pose(double u) {
        double a = heading(u), r = reach(u); sa = Math.sin(a); ca = Math.cos(a);
        cx = dx + sa * r; cz = dz + ca * r; cy = dy + height(u);
        bank = 0.39 + 0.28 * Math.sin(0.89 * u - 0.32) + 0.16 * Math.cos(u * 1.46);
        pitch = 0.29 * (-Math.sin(0.96 * u) + 0.33 * Math.cos(1.94 * u));
        beat = (style == 0 ? 2.37 : 3.4) * u + 0.32 * Math.sin(u * 0.94);
    }
    private static Vector3f local(Vector3f p, double span, double h, double f) {
        double r = span * Math.cos(bank) - h * Math.sin(bank), v = span * Math.sin(bank) + h * Math.cos(bank);
        double front = f * Math.cos(pitch) - v * Math.sin(pitch);
        return p.set((float)(cx + r * sa + front * ca), (float)(cy + v * Math.cos(pitch) + f * Math.sin(pitch)), (float)(cz + r * ca - front * sa));
    }
    private static void vertex(Vector3f p, int kind) {
        int[] c = color(kind);
        int alpha = (int)Math.round(c[3] * fade);
        out.addVertex(pose, p.x, p.y, p.z).setColor(c[0], c[1], c[2], alpha);
    }
    private static int[] color(int kind) {
        return switch (kind) {
            case 1 -> new int[]{95, 220, 255, 220};
            case 2 -> new int[]{35, 115, 205, 190};
            case 3 -> new int[]{210, 250, 255, 245};
            case 4 -> new int[]{90, 195, 255, 220};
            case 5 -> new int[]{65, 205, 255, 105};
            case 6 -> new int[]{90, 235, 255, 80};
            case 7 -> new int[]{145, 245, 255, 65};
            case 8 -> new int[]{65, 205, 255, 60};
            case 9 -> new int[]{120, 225, 255, 95};
            case 10 -> new int[]{205, 250, 255, 155};
            default -> new int[]{75, 190, 255, 120};
        };
    }
    private static void grid(int w, int h, int kind) {
        for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) {
            int a = i * (h + 1) + j, b = a + h + 1;
            // One quad per cell; the vanilla debug pipeline triangulates it.
            vertex(mesh[a], kind); vertex(mesh[b], kind); vertex(mesh[b + 1], kind); vertex(mesh[a + 1], kind);
        }
    }
    private static Vector3f wing(Vector3f p, double u, double v, int side) {
        double r = Math.abs(u), dist = r * 3.48, phi = beat - 2.61 * r - 0.60 * v * (1.0 - Math.pow(r, 6));
        double bend = (0.42 * Math.sin(phi) + 0.115) * r;
        double x = dist * (1.0 - bend * bend * 0.61);
        double fore = 1.36 - 1.95 * Math.pow(r, 1.43) - 0.14 * Math.pow(r, 9);
        double aft = -0.73 - 1.03 * Math.exp(-r * 6.8) + 0.24 * Math.sin(Math.PI * r) - 0.22 * Math.sin(Math.PI * r * 2.0);
        double chord = (fore - aft) * (1.0 - Math.pow(r, 24)), f = fore - v * chord;
        double keel = Math.exp(-r * r * 23), foil = Math.sqrt(Math.max(0, 4 * v * (1 - v)));
        double thick = (0.067 + 0.35 * keel) * (1 - r * r) * foil * (1.17 - 0.52 * v);
        double h = dist * Math.sin(bend) + 0.17 * foil * (1 - r) + 0.19 * r * Math.sin(4 * Math.PI * r + beat) * v * (1 - r) + side * thick;
        return local(p, Math.copySign(x, u), h, f);
    }
    private static void skin(int side) {
        for (int i = 0; i <= 96; i++) for (int j = 0; j <= 30; j++) wing(mesh[i * 31 + j], i / 48.0 - 1, j / 30.0, side);
        grid(96, 30, side == 1 ? 1 : 2);
    }
    private static void horn(int sign) {
        for (int i = 0; i <= 26; i++) for (int j = 0; j <= 12; j++) {
            double u = i / 26.0, a = j * Math.PI / 6.0, r = (0.152 - 0.088 * u) * Math.sqrt(1 - u * u);
            local(mesh[i * 13 + j], sign * (0.39 + 0.135 * Math.sin(4 * u) + r * Math.cos(a)), 0.03 + 0.132 * Math.sin(u * 5) + 0.13 * u * Math.sin(beat) + r * Math.sin(a), 1.01 + 0.84 * u);
        }
        grid(26, 12, 3);
    }
    private static void tail() {
        for (int i = 0; i <= 58; i++) for (int j = 0; j <= 8; j++) {
            double u = i / 58.0, a = j * Math.PI / 4.0, r = (0.105 * Math.exp(-u * 9) + 0.039) * (1 - u * u);
            local(mesh[i * 9 + j], r * Math.cos(a) - 1.75 * u * u + 0.34 * u * Math.sin(t * 2 - u * 7), r * Math.sin(a) + u * (0.29 * Math.sin(beat - 6 * u) + 0.25), -1.32 - 3.78 * u);
        }
        grid(58, 8, 4);
    }
    private static void quad(Vector3f p, double radius, int type) {
        // Camera-facing billboards for the wake glow and drifting motes.
        right.set(camera.leftVector()).mul((float)radius); up.set(camera.upVector()).mul((float)radius);
        mesh[0].set(p).sub(right).sub(up); mesh[1].set(p).sub(right).add(up);
        mesh[2].set(p).add(right).add(up); mesh[3].set(p).add(right).sub(up);
        vertex(mesh[0], type); vertex(mesh[1], type); vertex(mesh[2], type); vertex(mesh[3], type);
    }
    private static void wake() {
        pose(t); local(at, 0, 0.1, 0); quad(at, 2.4, 8);
        for (int sign : new int[]{-1, 1}) {
            pose(t); wing(at, sign, 1, 1); quad(at, 0.56, 8);
            local(at, sign * 0.515, 0.045, 1.22); quad(at, 0.32, 9);
            for (int line = 0; line < 3; line++) {
                for (int i = 0; i <= 152; i++) {
                    double u = i / 152.0, age = Math.min(3.55, t) * u;
                    pose(t - age); wing(at, sign * (1 - line * 0.067), 1, 1); history(t - age, at);
                    at.y += (float)(0.36 * age + u * 0.42 * Math.sin(u * 11 + sign + line));
                    at.x += u * 0.31 * Math.cos(9 * u + line + t); at.z += u * 0.34 * Math.sin(9 * u + line + t);
                    if (i > 0) {
                        delta.set(at).sub(next); right.set(at).cross(delta);
                        if (right.lengthSquared() < 1.0e-12) right.set(camera.upVector()); else right.normalize();
                        right.mul((float)((line == 0 ? 0.30 : 0.092) * (1 - u * 0.85)));
                        if (i == 1) { mesh[0].set(next).fma(0.72f, right); mesh[1].set(next).fma(-0.72f, right); }
                        mesh[i * 2].set(at).add(right); mesh[i * 2 + 1].set(at).sub(right);
                    } else { mesh[0].set(at); mesh[1].set(at); }
                    next.set(at);
                }
                // The original strip is represented as a ribbon of small quads.
                for (int i = 0; i < 152; i++) {
                    vertex(mesh[i * 2], 5 + line); vertex(mesh[i * 2 + 1], 5 + line);
                    vertex(mesh[(i + 1) * 2 + 1], 5 + line); vertex(mesh[(i + 1) * 2], 5 + line);
                }
            }
        }
    }
    private static void dust() {
        for (int i = 0; i < 315; i++) {
            double u = (i * 0.61803398875 + t * 0.25) % 1, age = u * Math.min(t, 4.0);
            pose(t - age); wing(at, (i % 2 == 0 ? 1 : -1) * (0.68 + 0.32 * Math.cos(i * 57.17)), 0.98, 1);
            history(t - age, at); at.y += age * (0.07 + 0.4 * Math.sin(i * 65.3)) + 0.09 * Math.sin(i + t);
            at.x += u * Math.cos(i * 12.98); at.z += u * Math.sin(i * 17.3);
            double r = (0.036 + 0.09 * Math.pow(0.5 + 0.5 * Math.sin(i * 24 + 3 * t), 5)) * (1 - u * u);
            quad(at, r, i % 11 == 0 ? 10 : 9);
        }
    }
}
