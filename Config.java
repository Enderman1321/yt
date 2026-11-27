package com.myvisuals;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Ustawienia moda, zapisywane w config/myvisuals.json (mozna tez edytowac recznie). */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("myvisuals.json");

    public boolean hitMarker = true;
    public boolean vignette = true;
    public boolean hurtFlash = true;
    public boolean hitSound = true;
    public boolean infoHud = true;
    public boolean keystrokes = true;
    public boolean combo = true;
    public boolean killEffect = true;
    public boolean lightning = true;
    /** Motyw kolorystyczny: 0 fiolet, 1 niebieski, 2 roznowy, 3 zielony */
    public int theme = 0;
    /** Sila efektow 0.1 - 1.0 */
    public float intensity = 0.6f;

    private static Config instance = new Config();

    public static Config get() {
        return instance;
    }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null) instance = c;
            }
        } catch (Exception e) {
            MyVisualsClient.LOGGER.warn("Nie udalo sie wczytac configu, uzywam domyslnego", e);
        }
        instance.intensity = Math.max(0.1f, Math.min(1.0f, instance.intensity));
        Effects.applyTheme(instance.theme);
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(instance));
        } catch (IOException e) {
            MyVisualsClient.LOGGER.warn("Nie udalo sie zapisac configu", e);
        }
    }
}
