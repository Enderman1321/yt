package com.myvisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.sound.SoundEvents;

/**
 * Logika i rysowanie efektow. Kolory to ARGB.
 * Stan liczony w tick(), a render() tylko rysuje (bez alokacji tekstow co klatke).
 */
public final class Effects {
    // Aktualny motyw (ustawiany przez applyTheme)
    public static int PURPLE, PURPLE_LIGHT, PURPLE_DEEP, MAGENTA;

    public static final String[] THEME_NAMES = {"Fiolet", "Niebieski", "Roznowy", "Zielony"};
    private static final int[][] THEMES = {
            {0xA855F7, 0xD8B4FE, 0x5B21B6, 0xD946EF},
            {0x3B82F6, 0xBFDBFE, 0x1E3A8A, 0x22D3EE},
            {0xEC4899, 0xFBCFE8, 0x9D174D, 0xF43F5E},
            {0x22C55E, 0xBBF7D0, 0x14532D, 0xA3E635},
    };

    static {
        applyTheme(0);
    }

    private static final long HIT_MS = 300;
    private static final long KILL_MS = 1700;

    private static long lastHit = 0;
    private static int combo = 0;

    // CPS: kolo ostatnich klikniec
    private static final long[] clicks = new long[64];
    private static int clickHead = 0;
    private static boolean prevAttackDown = false;

    // Cel, ktorego smierc sprawdzamy
    private static LivingEntity killTarget = null;
    private static long killTargetTime = 0;

    // Animacja zabojstwa
    private static long killStart = -1;
    private static String killName = "";

    // Teksty HUD liczone rzadko
    private static String infoText = "";
    private static int infoTextWidth = 0;
    private static int tickCounter = 0;

    private Effects() {}

    public static void applyTheme(int index) {
        int i = Math.floorMod(index, THEMES.length);
        PURPLE = THEMES[i][0];
        PURPLE_LIGHT = THEMES[i][1];
        PURPLE_DEEP = THEMES[i][2];
        MAGENTA = THEMES[i][3];
    }

    // ---------------------------------------------------------------- zdarzenia

    public static void onAttack(LivingEntity target) {
        long now = System.currentTimeMillis();
        lastHit = now;
        combo++;
        killTarget = target;
        killTargetTime = now;
        if (Config.get().hitSound) {
            MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(
                    SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 0.8f));
        }
    }

    private static void onKill(MinecraftClient mc, LivingEntity target) {
        Config cfg = Config.get();
        if (cfg.killEffect) {
            killStart = System.currentTimeMillis();
            killName = target.getName().getString();
            mc.getSoundManager().play(PositionedSoundInstance.master(
                    SoundEvents.ENTITY_PLAYER_LEVELUP, 0.6f, 0.9f));
        }
        if (cfg.lightning && mc.world != null) {
            LightningEntity bolt = new LightningEntity(EntityType.LIGHTNING_BOLT, mc.world);
            bolt.setPosition(target.getX(), target.getY(), target.getZ());
            bolt.setCosmetic(true); // tylko wizualnie, bez ognia
            mc.world.addEntity(bolt);
        }
    }

    // ---------------------------------------------------------------- tick

    public static void tick(MinecraftClient mc) {
        if (mc.player == null) return;
        long now = System.currentTimeMillis();

        // CPS: zliczamy wcisniecia lewego przycisku
        boolean down = mc.options.attackKey.isPressed();
        if (down && !prevAttackDown) {
            clicks[clickHead] = now;
            clickHead = (clickHead + 1) & 63;
        }
        prevAttackDown = down;

        // combo wygasa po 3 s bez trafienia albo gdy dostaniemy obrazenia
        if (combo > 0 && (now - lastHit > 3000 || mc.player.hurtTime > 0)) {
            combo = 0;
        }

        // wykrywanie zabojstwa
        if (killTarget != null) {
            if (now - killTargetTime > 4000) {
                killTarget = null;
            } else if (killTarget.isDead() || killTarget.getHealth() <= 0f) {
                onKill(mc, killTarget);
                killTarget = null;
            }
        }

        // tekst panelu odswiezamy co 5 tickow
        if (++tickCounter % 5 == 0 || infoText.isEmpty()) {
            infoText = buildInfo(mc, now);
            infoTextWidth = mc.textRenderer.getWidth(infoText);
        }
    }

    private static String buildInfo(MinecraftClient mc, long now) {
        String ping = "-- ms";
        if (mc.getNetworkHandler() != null) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null && entry.getLatency() > 0) ping = entry.getLatency() + " ms";
        }
        int cps = 0;
        for (long c : clicks) if (c != 0 && now - c <= 1000) cps++;
        return mc.getCurrentFps() + " FPS  |  " + ping + "  |  " + cps + " CPS  |  "
                + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
    }

    // ---------------------------------------------------------------- render

    public static void render(DrawContext ctx, MinecraftClient mc) {
        Config cfg = Config.get();
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        long now = System.currentTimeMillis();

        if (cfg.vignette) {
            drawVignette(ctx, w, h, PURPLE_DEEP, 0.55f * cfg.intensity);
        }
        if (cfg.hurtFlash && mc.player.hurtTime > 0) {
            float t = mc.player.hurtTime / (float) Math.max(1, mc.player.maxHurtTime);
            drawVignette(ctx, w, h, MAGENTA, Math.min(1f, 0.9f * t * cfg.intensity + 0.1f * t));
        }
        if (cfg.infoHud) {
            drawInfoHud(ctx, mc, w);
        }
        if (cfg.keystrokes) {
            drawKeystrokes(ctx, mc, h);
        }
        if (cfg.hitMarker) {
            long age = now - lastHit;
            if (age >= 0 && age < HIT_MS) {
                drawHitMarker(ctx, w / 2, h / 2, 1f - age / (float) HIT_MS);
            }
        }
        if (cfg.combo && combo >= 2) {
            String t = "x" + combo + " COMBO";
            TextRenderer tr = mc.textRenderer;
            ctx.drawTextWithShadow(tr, t, (w - tr.getWidth(t)) / 2, h / 2 + 16, argb(PURPLE_LIGHT, 1f));
        }
        if (cfg.killEffect && killStart > 0) {
            long age = now - killStart;
            if (age < KILL_MS) drawKill(ctx, mc, w, h, age);
            else killStart = -1;
        }
    }

    /** Animacja zabojstwa: blysk, napis wskakuje i gasnie. */
    private static void drawKill(DrawContext ctx, MinecraftClient mc, int w, int h, long age) {
        // blysk ekranu przez pierwsze 250 ms
        if (age < 250) {
            float a = (1f - age / 250f) * 0.35f * Config.get().intensity / 0.6f;
            ctx.fill(0, 0, w, h, argb(PURPLE, Math.min(0.5f, a)));
        }
        // skala: 2.2 -> 1.0 w 220 ms, potem stale
        float s = age < 220 ? 2.2f - 1.2f * (age / 220f) : 1.0f;
        // zanikanie przez ostatnie 500 ms
        float alpha = age > KILL_MS - 500 ? (KILL_MS - age) / 500f : 1f;
        if (alpha < 0.06f) return;

        TextRenderer tr = mc.textRenderer;
        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(w / 2f, h * 0.30f, 0f);
        m.scale(s * 2f, s * 2f, 1f);
        String title = "ELIMINATED";
        ctx.drawTextWithShadow(tr, title, -tr.getWidth(title) / 2, -4, argb(PURPLE_LIGHT, alpha));
        m.pop();

        m.push();
        m.translate(w / 2f, h * 0.30f + 22f, 0f);
        ctx.drawTextWithShadow(tr, killName, -tr.getWidth(killName) / 2, 0, argb(0xFFFFFF, alpha));
        m.pop();
    }

    /** Zaokraglona pastylka na srodku gory. */
    private static void drawInfoHud(DrawContext ctx, MinecraftClient mc, int screenW) {
        int padX = 10, h = 18, r = 7;
        int w = infoTextWidth + padX * 2;
        int x = (screenW - w) / 2;
        int y = 6;
        roundedFill(ctx, x - 1, y - 1, w + 2, h + 2, r + 1, argb(PURPLE, 0.55f));
        roundedFill(ctx, x, y, w, h, r, argb(0x150B26, 0.85f));
        ctx.drawTextWithShadow(mc.textRenderer, infoText, x + padX, y + (h - 8) / 2, argb(PURPLE_LIGHT, 1f));
    }

    /** Prostokat z zaokraglonymi rogami (rzad po rzedzie). */
    private static void roundedFill(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        for (int row = 0; row < h; row++) {
            int inset = 0;
            if (row < r) {
                double dy = r - row - 0.5;
                inset = (int) Math.ceil(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            } else if (row >= h - r) {
                double dy = row - (h - r) + 0.5;
                inset = (int) Math.ceil(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
            }
            ctx.fill(x + inset, y + row, x + w - inset, y + row + 1, color);
        }
    }

    private static void drawKeystrokes(DrawContext ctx, MinecraftClient mc, int h) {
        int s = 18, g = 2;
        int x0 = 6, y0 = h - 6 - (s * 2 + g);
        drawKey(ctx, mc, mc.options.forwardKey, "W", x0 + s + g, y0, s);
        drawKey(ctx, mc, mc.options.leftKey, "A", x0, y0 + s + g, s);
        drawKey(ctx, mc, mc.options.backKey, "S", x0 + s + g, y0 + s + g, s);
        drawKey(ctx, mc, mc.options.rightKey, "D", x0 + (s + g) * 2, y0 + s + g, s);
    }

    private static void drawKey(DrawContext ctx, MinecraftClient mc, KeyBinding key, String label,
                                int x, int y, int s) {
        boolean down = key.isPressed();
        ctx.fill(x, y, x + s, y + s, down ? argb(PURPLE, 0.85f) : argb(0x150B26, 0.7f));
        ctx.drawBorder(x, y, s, s, argb(down ? PURPLE_LIGHT : PURPLE_DEEP, 1f));
        int tx = x + (s - mc.textRenderer.getWidth(label)) / 2;
        ctx.drawTextWithShadow(mc.textRenderer, label, tx, y + (s - 8) / 2, 0xFFFFFFFF);
    }

    /** Gradienty od krawedzi ekranu do srodka (6 krokow po bokach zamiast 10 dla wydajnosci). */
    private static void drawVignette(DrawContext ctx, int w, int h, int rgb, float alpha) {
        int edge = argb(rgb, alpha);
        int clear = argb(rgb, 0f);
        int bw = Math.max(24, w / 6);
        int bh = Math.max(24, h / 6);
        ctx.fillGradient(0, 0, w, bh, edge, clear);
        ctx.fillGradient(0, h - bh, w, h, clear, edge);
        int steps = 6;
        for (int i = 0; i < steps; i++) {
            float k = 1f - i / (float) steps;
            int c = argb(rgb, alpha * k * k);
            int x0 = i * bw / steps;
            int x1 = (i + 1) * bw / steps;
            ctx.fill(x0, bh, x1, h - bh, c);
            ctx.fill(w - x1, bh, w - x0, h - bh, c);
        }
    }

    private static void drawHitMarker(DrawContext ctx, int cx, int cy, float t) {
        int color = argb(PURPLE_LIGHT, Math.max(0.15f, t));
        int glow = argb(PURPLE, Math.max(0.1f, t * 0.6f));
        int gap = 3 + Math.round((1f - t) * 4f);
        int len = 5;
        for (int i = 0; i < len; i++) {
            int o = gap + i;
            ctx.fill(cx - o - 2, cy - o - 2, cx - o + 1, cy - o + 1, glow);
            ctx.fill(cx + o - 1, cy - o - 2, cx + o + 2, cy - o + 1, glow);
            ctx.fill(cx - o - 2, cy + o - 1, cx - o + 1, cy + o + 2, glow);
            ctx.fill(cx + o - 1, cy + o - 1, cx + o + 2, cy + o + 2, glow);
            ctx.fill(cx - o - 1, cy - o - 1, cx - o, cy - o, color);
            ctx.fill(cx + o, cy - o - 1, cx + o + 1, cy - o, color);
            ctx.fill(cx - o - 1, cy + o, cx - o, cy + o + 1, color);
            ctx.fill(cx + o, cy + o, cx + o + 1, cy + o + 1, color);
        }
    }

    public static int argb(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return (a << 24) | (rgb & 0xFFFFFF);
    }
}
