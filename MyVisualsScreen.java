package com.myvisuals;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Menu ustawien rysowane recznie: przelaczniki, wybor motywu i suwak. */
public class MyVisualsScreen extends Screen {
    private static final int PW = 250;
    private static final int HEADER = 30;
    private static final int ROW = 20;
    private static final String[] LABELS = {
            "Hitmarker", "Wignieta", "Blysk po obrazeniach", "Dzwiek trafienia",
            "HUD: FPS, ping, CPS, pozycja", "Klawisze WASD", "Licznik combo",
            "Animacja zabojstwa", "Piorun po zabojstwie"
    };
    private static final int N = LABELS.length;
    private static final int THEME_ROW = N;
    private static final int SLIDER_ROW = N + 1;

    private final Screen parent;
    private int px, py, ph;
    private boolean dragging;

    public MyVisualsScreen(Screen parent) {
        super(Text.literal("MyVisuals"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ph = HEADER + ROW * (N + 2) + 14;
        px = (this.width - PW) / 2;
        py = Math.max(2, (this.height - ph) / 2);
    }

    private boolean get(int i) {
        Config c = Config.get();
        switch (i) {
            case 0: return c.hitMarker;
            case 1: return c.vignette;
            case 2: return c.hurtFlash;
            case 3: return c.hitSound;
            case 4: return c.infoHud;
            case 5: return c.keystrokes;
            case 6: return c.combo;
            case 7: return c.killEffect;
            default: return c.lightning;
        }
    }

    private void set(int i, boolean v) {
        Config c = Config.get();
        switch (i) {
            case 0: c.hitMarker = v; break;
            case 1: c.vignette = v; break;
            case 2: c.hurtFlash = v; break;
            case 3: c.hitSound = v; break;
            case 4: c.infoHud = v; break;
            case 5: c.keystrokes = v; break;
            case 6: c.combo = v; break;
            case 7: c.killEffect = v; break;
            default: c.lightning = v; break;
        }
    }

    private int rowY(int i) {
        return py + HEADER + i * ROW;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        Config cfg = Config.get();

        ctx.fill(px, py, px + PW, py + ph, 0xF0150B26);
        ctx.drawBorder(px, py, PW, ph, Effects.argb(Effects.PURPLE_DEEP, 1f));
        ctx.fill(px, py, px + PW, py + 2, Effects.argb(Effects.PURPLE, 1f));
        ctx.drawTextWithShadow(this.textRenderer, "MyVisuals", px + 12, py + 11,
                Effects.argb(Effects.PURPLE_LIGHT, 1f));

        for (int i = 0; i < N; i++) {
            int y = rowY(i);
            boolean hover = mouseX >= px && mouseX < px + PW && mouseY >= y && mouseY < y + ROW;
            if (hover) ctx.fill(px + 2, y, px + PW - 2, y + ROW, Effects.argb(Effects.PURPLE, 0.19f));
            ctx.drawTextWithShadow(this.textRenderer, LABELS[i], px + 12, y + 6, 0xFFEDE4FB);

            boolean on = get(i);
            int tx = px + PW - 12 - 28;
            int ty = y + 4;
            ctx.fill(tx, ty, tx + 28, ty + 12, on ? Effects.argb(Effects.PURPLE, 1f) : 0xFF3A2A52);
            int kx = on ? tx + 28 - 11 : tx + 1;
            ctx.fill(kx, ty + 1, kx + 10, ty + 11, 0xFFFFFFFF);
        }

        // wybor motywu
        int ty = rowY(THEME_ROW);
        boolean hoverT = mouseX >= px && mouseX < px + PW && mouseY >= ty && mouseY < ty + ROW;
        if (hoverT) ctx.fill(px + 2, ty, px + PW - 2, ty + ROW, Effects.argb(Effects.PURPLE, 0.19f));
        ctx.drawTextWithShadow(this.textRenderer, "Motyw kolorow (klik)", px + 12, ty + 6, 0xFFEDE4FB);
        String name = Effects.THEME_NAMES[Math.floorMod(cfg.theme, Effects.THEME_NAMES.length)];
        ctx.fill(px + PW - 12 - 8, ty + 6, px + PW - 12, ty + 14, Effects.argb(Effects.PURPLE, 1f));
        ctx.drawTextWithShadow(this.textRenderer, name,
                px + PW - 12 - 12 - this.textRenderer.getWidth(name), ty + 6,
                Effects.argb(Effects.PURPLE_LIGHT, 1f));

        // suwak sily
        int y = rowY(SLIDER_ROW);
        ctx.drawTextWithShadow(this.textRenderer, "Sila efektow", px + 12, y + 3, 0xFFEDE4FB);
        String pct = Math.round(cfg.intensity * 100) + "%";
        ctx.drawTextWithShadow(this.textRenderer, pct,
                px + PW - 12 - this.textRenderer.getWidth(pct), y + 3, Effects.argb(Effects.PURPLE_LIGHT, 1f));
        int sx = px + 12, sw = PW - 24, sy = y + 16;
        ctx.fill(sx, sy, sx + sw, sy + 4, 0xFF3A2A52);
        int filled = Math.round(sw * (cfg.intensity - 0.1f) / 0.9f);
        ctx.fill(sx, sy, sx + filled, sy + 4, Effects.argb(Effects.PURPLE, 1f));
        ctx.fill(sx + filled - 2, sy - 3, sx + filled + 3, sy + 7, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (int i = 0; i < N; i++) {
                int y = rowY(i);
                if (mouseX >= px && mouseX < px + PW && mouseY >= y && mouseY < y + ROW) {
                    set(i, !get(i));
                    return true;
                }
            }
            int ty = rowY(THEME_ROW);
            if (mouseX >= px && mouseX < px + PW && mouseY >= ty && mouseY < ty + ROW) {
                Config c = Config.get();
                c.theme = (c.theme + 1) % Effects.THEME_NAMES.length;
                Effects.applyTheme(c.theme);
                return true;
            }
            int y = rowY(SLIDER_ROW);
            if (mouseX >= px + 8 && mouseX < px + PW - 8 && mouseY >= y + 10 && mouseY < y + ROW + 4) {
                dragging = true;
                updateSlider(mouseX);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging) {
            updateSlider(mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void updateSlider(double mouseX) {
        double v = (mouseX - (px + 12)) / (PW - 24);
        v = Math.max(0.0, Math.min(1.0, v));
        float val = 0.1f + (float) v * 0.9f;
        Config.get().intensity = Math.round(val * 20f) / 20f;
    }

    @Override
    public void close() {
        Config.save();
        if (this.client != null) this.client.setScreen(parent);
    }
}
