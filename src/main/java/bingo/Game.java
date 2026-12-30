package bingo;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.item.ItemStack;

import java.util.*;

public class Game {
    public enum Estado { PARADO, CUENTA, JUGANDO, TERMINADO }

    public static final String[] NOMBRES = {"rojo", "azul", "verde", "amarillo"};
    private static final int[] COLORES = {0xFF5555, 0x5599FF, 0x55FF55, 0xFFFF55};

    public static class Equipo {
        public final String nombre;
        public final int color;
        public final Set<Integer> hechas = new HashSet<>();
        Equipo(String nombre, int color) { this.nombre = nombre; this.color = color; }
    }

    public Config config = Config.load();
    public Estado estado = Estado.PARADO;
    public List<Goal> cartilla = new ArrayList<>();
    public Config reglas = config; // copia fija durante la partida
    public final Map<UUID, Equipo> jugadores = new HashMap<>();
    public final List<Equipo> equipos = new ArrayList<>();
    public final Map<UUID, Integer> eleccion = new HashMap<>();
    private final Map<UUID, Set<String>> logrosPrevios = new HashMap<>();
    private final ServerBossEvent barra = new ServerBossEvent(UUID.randomUUID(), Component.literal("Bingo"),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
    private int ticks;

    public static MutableComponent color(String texto, int rgb) {
        return Component.literal(texto).withStyle(s -> s.withColor(rgb).withItalic(false));
    }

    private static void comando(MinecraftServer server, String cmd) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
    }

    private void anunciar(MinecraftServer server, Component c) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.sendSystemMessage(c);
    }

    private void titulo(MinecraftServer server, Component c) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) p.connection.send(new ClientboundSetTitleTextPacket(c));
    }

    private void sonido(MinecraftServer server, String id) {
        comando(server, "execute as @a at @s run playsound " + id + " master @s");
    }

    public boolean iniciar(MinecraftServer server) {
        if (estado == Estado.CUENTA || estado == Estado.JUGANDO) return false;
        config.sanear().save();
        reglas = copia(config);
        List<ServerPlayer> online = server.getPlayerList().getPlayers();

        // Se evitan retos que alguien ya tiene cumplidos
        Set<String> vetados = new HashSet<>();
        for (ServerPlayer p : online) {
            if (!reglas.limpiarInventario) vetados.addAll(objetos(p));
            if (!reglas.reiniciarLogros) vetados.addAll(logrosHechos(server, p));
        }
        cartilla = GoalPool.generar(reglas, vetados, new Random());
        if (cartilla.size() < reglas.tamano * reglas.tamano) return false;

        equipos.clear();
        jugadores.clear();
        logrosPrevios.clear();
        if (reglas.equipos == 1) equipos.add(new Equipo("todos", COLORES[2]));
        else for (int i = 0; i < reglas.equipos; i++) equipos.add(new Equipo(NOMBRES[i], COLORES[i]));
        // primero quienes eligieron equipo, despues el resto
        online.stream().sorted(Comparator.comparing((ServerPlayer p) -> !eleccion.containsKey(p.getUUID())))
                .forEach(this::unir);

        estado = Estado.CUENTA;
        ticks = 100;
        return true;
    }

    private static Config copia(Config c) {
        var gson = new com.google.gson.Gson();
        return gson.fromJson(gson.toJson(c), Config.class);
    }

    public void unir(ServerPlayer p) {
        if (jugadores.containsKey(p.getUUID())) return;
        Equipo e;
        if (reglas.equipos == 0) {
            e = new Equipo(p.getScoreboardName(), COLORES[equipos.size() % COLORES.length]);
            equipos.add(e);
        } else {
            Integer elegido = eleccion.get(p.getUUID());
            if (elegido != null && elegido < equipos.size()) e = equipos.get(elegido);
            else e = equipos.stream().min(Comparator.comparingLong(
                    (Equipo q) -> jugadores.values().stream().filter(v -> v == q).count())).orElseThrow();
        }
        jugadores.put(p.getUUID(), e);
        p.sendSystemMessage(color("Juegas en: " + e.nombre + ". Escribe /bingo para ver la cartilla.", e.color));
    }

    public void entra(ServerPlayer p) {
        if (estado == Estado.PARADO) return;
        boolean nuevo = !jugadores.containsKey(p.getUUID());
        barra.addPlayer(p);
        if (estado == Estado.TERMINADO) return;
        unir(p);
        if (nuevo && estado == Estado.JUGANDO) preparar(p.level().getServer(), p);
    }

    private void preparar(MinecraftServer server, ServerPlayer p) {
        if (reglas.limpiarInventario) p.getInventory().clearContent();
        if (reglas.reiniciarLogros) {
            for (Goal g : cartilla) {
                if (g.type() != Goal.Type.LOGRO) continue;
                AdvancementHolder a = server.getAdvancements().get(Identifier.parse(g.id()));
                if (a == null) continue;
                AdvancementProgress pr = p.getAdvancements().getOrStartProgress(a);
                List<String> criterios = new ArrayList<>();
                pr.getCompletedCriteria().forEach(criterios::add);
                criterios.forEach(cr -> p.getAdvancements().revoke(a, cr));
            }
        }
        logrosPrevios.put(p.getUUID(), logrosHechos(server, p));
        if (reglas.visionNocturna)
            comando(server, "effect give " + p.getScoreboardName() + " minecraft:night_vision infinite 0 true");
    }

    private Set<String> logrosHechos(MinecraftServer server, ServerPlayer p) {
        Set<String> out = new HashSet<>();
        for (Goal g : GoalPool.todosLosLogros()) {
            AdvancementHolder a = server.getAdvancements().get(Identifier.parse(g.id()));
            if (a != null && p.getAdvancements().getOrStartProgress(a).isDone()) out.add(g.id());
        }
        return out;
    }

    private static Set<String> objetos(ServerPlayer p) {
        Set<String> out = new HashSet<>();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) out.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        }
        return out;
    }

    public void tick(MinecraftServer server) {
        if (estado == Estado.CUENTA) {
            if (ticks % 20 == 0 && ticks > 0) {
                titulo(server, color(String.valueOf(ticks / 20), 0xFFFF55));
                sonido(server, "minecraft:block.note_block.hat");
            }
            if (ticks-- <= 0) comenzar(server);
            return;
        }
        if (estado != Estado.JUGANDO) return;
        ticks++;
        if (ticks % 10 == 0) revisar(server);
        if (estado != Estado.JUGANDO) return;
        if (ticks % 20 == 0) {
            actualizarBarra();
            if (reglas.tiempoMinutos > 0 && ticks >= reglas.tiempoMinutos * 1200) porPuntos(server, "¡Se acabó el tiempo!");
        }
    }

    private void comenzar(MinecraftServer server) {
        estado = Estado.JUGANDO;
        ticks = 0;
        comando(server, "gamerule minecraft:keep_inventory " + reglas.keepInventory);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            unir(p);
            preparar(server, p);
            barra.addPlayer(p);
        }
        if (reglas.dispersar)
            comando(server, "spreadplayers 0 0 100 " + reglas.radioDispersion + " false @a");
        titulo(server, color("¡BINGO!", 0x55FF55));
        sonido(server, "minecraft:entity.player.levelup");
        actualizarBarra();
    }

    private void actualizarBarra() {
        int seg = ticks / 20;
        boolean limite = reglas.tiempoMinutos > 0;
        if (limite) seg = Math.max(0, reglas.tiempoMinutos * 60 - seg);
        String reloj = String.format("%d:%02d", seg / 60, seg % 60);
        barra.setName(Component.literal("Bingo " + reglas.modo + " · " + reloj + "  (/bingo)"));
        barra.setProgress(limite ? Math.min(1f, seg / (reglas.tiempoMinutos * 60f)) : 1f);
    }

    private void revisar(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (estado != Estado.JUGANDO) return;
            if (p.isSpectator() || !jugadores.containsKey(p.getUUID())) continue;
            Set<String> inv = objetos(p);
            for (int i = 0; i < cartilla.size(); i++) {
                Goal g = cartilla.get(i);
                if (g.type() == Goal.Type.ITEM && inv.contains(g.id())) marcar(server, p, i);
                if (g.type() == Goal.Type.LOGRO) {
                    if (logrosPrevios.getOrDefault(p.getUUID(), Set.of()).contains(g.id())) continue;
                    AdvancementHolder a = server.getAdvancements().get(Identifier.parse(g.id()));
                    if (a != null && p.getAdvancements().getOrStartProgress(a).isDone()) marcar(server, p, i);
                }
            }
        }
    }

    public void muerte(ServerPlayer p, String mobId) {
        if (estado != Estado.JUGANDO || p.isSpectator() || !jugadores.containsKey(p.getUUID())) return;
        for (int i = 0; i < cartilla.size(); i++) {
            Goal g = cartilla.get(i);
            if (g.type() == Goal.Type.MOB && g.id().equals(mobId)) marcar(p.level().getServer(), p, i);
        }
    }

    private void marcar(MinecraftServer server, ServerPlayer p, int i) {
        if (estado != Estado.JUGANDO) return;
        Equipo e = jugadores.get(p.getUUID());
        if (e.hechas.contains(i)) return;
        if (reglas.lockout && equipos.stream().anyMatch(q -> q.hechas.contains(i))) return;
        e.hechas.add(i);
        anunciar(server, color("[Bingo] " + p.getScoreboardName() + " (" + e.nombre + ") ", e.color)
                .append(cartilla.get(i).nombre()));
        sonido(server, "minecraft:entity.experience_orb.pickup");

        if (reglas.victoria == Config.Victoria.LINEA && lineas(e) >= reglas.lineas) ganar(server, e, "¡Bingo!");
        else if (e.hechas.size() == cartilla.size()) ganar(server, e, "¡Cartilla completa!");
        else if (reglas.lockout && equipos.stream().mapToInt(q -> q.hechas.size()).sum() == cartilla.size())
            porPuntos(server, "No quedan casillas.");
    }

    public int lineas(Equipo e) {
        int n = reglas.tamano, total = 0;
        boolean d1 = true, d2 = true;
        for (int a = 0; a < n; a++) {
            boolean fila = true, col = true;
            for (int b = 0; b < n; b++) {
                fila &= e.hechas.contains(a * n + b);
                col &= e.hechas.contains(b * n + a);
            }
            if (fila) total++;
            if (col) total++;
            d1 &= e.hechas.contains(a * n + a);
            d2 &= e.hechas.contains(a * n + n - 1 - a);
        }
        return total + (d1 ? 1 : 0) + (d2 ? 1 : 0);
    }

    private void porPuntos(MinecraftServer server, String motivo) {
        Comparator<Equipo> orden = Comparator.<Equipo>comparingInt(e -> e.hechas.size()).thenComparingInt(this::lineas);
        Equipo mejor = equipos.stream().max(orden).orElse(null);
        boolean empate = mejor != null && equipos.stream().filter(e -> orden.compare(e, mejor) == 0).count() > 1;
        ganar(server, empate ? null : mejor, motivo);
    }

    private void ganar(MinecraftServer server, Equipo e, String motivo) {
        estado = Estado.TERMINADO;
        Component fin = e == null ? color("Empate", 0xFFFFFF) : color("Gana " + e.nombre, e.color);
        titulo(server, fin);
        anunciar(server, Component.literal("[Bingo] " + motivo + " ").append(fin));
        for (Equipo q : equipos)
            anunciar(server, color("  " + q.nombre + ": " + q.hechas.size() + " casillas, " + lineas(q) + " líneas", q.color));
        sonido(server, "minecraft:ui.toast.challenge_complete");
        barra.setName(fin);
    }

    public void parar() {
        estado = Estado.PARADO;
        barra.removeAllPlayers();
        cartilla = new ArrayList<>();
        jugadores.clear();
        equipos.clear();
        logrosPrevios.clear();
    }
}
