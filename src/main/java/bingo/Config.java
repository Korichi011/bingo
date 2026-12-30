package bingo;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Config {
    public enum Modo { ITEMS, LOGROS, MOBS, MIXTO }
    public enum Dificultad { FACIL, NORMAL, DIFICIL }
    public enum Victoria { LINEA, CARTILLA, PUNTOS }

    public Modo modo = Modo.MIXTO;
    public Dificultad dificultad = Dificultad.NORMAL;
    public Victoria victoria = Victoria.LINEA;
    public int tamano = 5;               // 3 a 6
    public int tiempoMinutos = 45;       // 0 = sin limite
    public int lineas = 1;               // lineas necesarias en modo LINEA
    public int equipos = 0;              // 0 = individual, 1 = cooperativo, 2-4 equipos
    public boolean lockout = false;      // una casilla solo la puede conseguir un equipo
    public boolean limpiarInventario = false;
    public boolean reiniciarLogros = false;
    public boolean keepInventory = true;
    public boolean visionNocturna = false;
    public boolean dispersar = false;
    public int radioDispersion = 1000;
    public List<String> excluidos = new ArrayList<>(); // ids, p. ej. "minecraft:diamond"

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("bingo.json");
    }

    public static Config load() {
        Config c = new Config();
        try {
            if (Files.exists(path())) {
                Config read = GSON.fromJson(Files.readString(path()), Config.class);
                if (read != null) c = read;
            }
        } catch (Exception e) {
            System.err.println("[Bingo] No se pudo leer bingo.json: " + e.getMessage());
            return c.sanear(); // no se sobrescribe un archivo con errores
        }
        c.sanear().save();
        return c;
    }

    public Config sanear() {
        if (modo == null) modo = Modo.MIXTO;
        if (dificultad == null) dificultad = Dificultad.NORMAL;
        if (victoria == null) victoria = Victoria.LINEA;
        if (excluidos == null) excluidos = new ArrayList<>();
        tamano = Math.max(3, Math.min(6, tamano));
        tiempoMinutos = Math.max(0, Math.min(600, tiempoMinutos));
        lineas = Math.max(1, Math.min(tamano, lineas));
        equipos = Math.max(0, Math.min(4, equipos));
        radioDispersion = Math.max(100, Math.min(10000, radioDispersion));
        return this;
    }

    public void save() {
        try {
            Files.writeString(path(), GSON.toJson(this));
        } catch (Exception e) {
            System.err.println("[Bingo] No se pudo guardar bingo.json: " + e.getMessage());
        }
    }
}
