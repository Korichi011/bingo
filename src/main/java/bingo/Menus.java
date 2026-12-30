package bingo;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Cofres virtuales: funcionan en un cliente sin el mod. */
public final class Menus {

    static class Menu extends ChestMenu {
        final Consumer<SimpleContainer> pintar;
        final BiConsumer<Integer, Integer> alPulsar;
        final SimpleContainer caja;

        Menu(MenuType<?> tipo, int id, Inventory inv, SimpleContainer caja, int filas,
             Consumer<SimpleContainer> pintar, BiConsumer<Integer, Integer> alPulsar) {
            super(tipo, id, inv, caja, filas);
            this.caja = caja;
            this.pintar = pintar;
            this.alPulsar = alPulsar;
        }

        void refrescar() {
            pintar.accept(caja);
            broadcastChanges();
        }

        @Override
        public void clicked(int slot, int button, ContainerInput input, Player player) {
            // nunca se mueve nada; se reenvia el inventario para corregir al cliente
            if (slot >= 0 && slot < caja.getContainerSize() && input == ContainerInput.PICKUP) {
                alPulsar.accept(slot, button);
                pintar.accept(caja);
            }
            sendAllDataToRemote();
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return ItemStack.EMPTY;
        }
    }

    private static void abrir(ServerPlayer p, String titulo, int filas,
                              Consumer<SimpleContainer> pintar, BiConsumer<Integer, Integer> alPulsar) {
        MenuType<?> tipo = switch (filas) {
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> {
            SimpleContainer caja = new SimpleContainer(filas * 9);
            pintar.accept(caja);
            return new Menu(tipo, id, inv, caja, filas, pintar, alPulsar);
        }, Component.literal(titulo)));
    }

    private static ItemStack boton(String item, String nombre, int rgb, String... lineas) {
        ItemStack s = Goal.stack("minecraft:" + item);
        Goal.renombrar(s, Game.color(nombre, rgb));
        List<Component> lore = new ArrayList<>();
        for (String l : lineas) lore.add(Game.color(l, 0xAAAAAA));
        s.set(DataComponents.LORE, new ItemLore(lore));
        return s;
    }

    public static void cartilla(ServerPlayer p, Game game) {
        if (game.cartilla.isEmpty()) {
            p.sendSystemMessage(Component.literal("No hay ninguna partida. El anfitrión puede usar /bingo menu"));
            return;
        }
        int n = game.reglas.tamano;
        abrir(p, "Cartilla de Bingo", n, caja -> {
            caja.clearContent();
            if (game.cartilla.size() != n * n) return;
            Game.Equipo mio = game.jugadores.get(p.getUUID());
            for (int i = 0; i < n * n; i++) {
                Goal g = game.cartilla.get(i);
                boolean hecha = mio != null && mio.hechas.contains(i);
                List<Component> lore = new ArrayList<>();
                if (g.descripcion() != null) lore.add(g.descripcion());
                boolean ajena = false;
                for (Game.Equipo e : game.equipos) {
                    if (!e.hechas.contains(i)) continue;
                    lore.add(Game.color("✔ " + e.nombre, e.color));
                    if (e != mio) ajena = true;
                }
                String icono = hecha ? "minecraft:lime_stained_glass_pane"
                        : (ajena && game.reglas.lockout) ? "minecraft:red_stained_glass_pane" : g.icon();
                ItemStack s = Goal.stack(icono);
                Goal.renombrar(s, g.nombre());
                s.set(DataComponents.LORE, new ItemLore(lore));
                caja.setItem((i / n) * 9 + (9 - n) / 2 + i % n, s);
            }
            if (mio != null) caja.setItem(8, boton("book", "Tu progreso", 0xFFFF55,
                    "Equipo: " + mio.nombre, "Casillas: " + mio.hechas.size() + "/" + n * n,
                    "Líneas: " + game.lineas(mio), "Victoria: " + game.reglas.victoria));
        }, (slot, button) -> { });
    }

    private static <E extends Enum<E>> E girar(E actual, E[] todos, int dir) {
        return todos[Math.floorMod(actual.ordinal() + dir, todos.length)];
    }

    private static String si(boolean b) { return b ? "Sí" : "No"; }

    public static void ajustes(ServerPlayer p, Game game) {
        Config c = game.config;
        String ayuda = "Clic: siguiente · Clic derecho: anterior";
        abrir(p, "Ajustes del Bingo", 3, caja -> {
            caja.setItem(0, boton("compass", "Modo: " + c.modo, 0x55FFFF, ayuda));
            caja.setItem(1, boton("iron_sword", "Dificultad: " + c.dificultad, 0x55FFFF, ayuda));
            caja.setItem(2, boton("map", "Tamaño: " + c.tamano + "x" + c.tamano, 0x55FFFF, ayuda));
            caja.setItem(3, boton("clock", "Tiempo: " + (c.tiempoMinutos == 0 ? "sin límite" : c.tiempoMinutos + " min"),
                    0x55FFFF, ayuda, "Valor exacto: /bingo tiempo <min>"));
            caja.setItem(4, boton("gold_ingot", "Victoria: " + c.victoria, 0x55FFFF, ayuda,
                    "PUNTOS: gana quien más tenga al acabar"));
            caja.setItem(5, boton("paper", "Líneas para ganar: " + c.lineas, 0x55FFFF, ayuda));
            caja.setItem(6, boton("white_banner", "Equipos: " + (c.equipos == 0 ? "individual"
                    : c.equipos == 1 ? "cooperativo" : c.equipos), 0x55FFFF, ayuda));
            caja.setItem(7, boton("iron_door", "Lockout: " + si(c.lockout), 0x55FFFF, "Cada casilla es del primero"));
            caja.setItem(9, boton("lava_bucket", "Limpiar inventario: " + si(c.limpiarInventario), 0xFF5555,
                    "¡Borra los objetos de todos al empezar!"));
            caja.setItem(10, boton("knowledge_book", "Reiniciar logros: " + si(c.reiniciarLogros), 0xFF5555,
                    "¡Quita a todos los logros de la cartilla!"));
            caja.setItem(11, boton("chest", "Keep inventory: " + si(c.keepInventory), 0x55FFFF));
            caja.setItem(12, boton("golden_carrot", "Visión nocturna: " + si(c.visionNocturna), 0x55FFFF));
            caja.setItem(13, boton("ender_pearl", "Dispersar jugadores: " + si(c.dispersar), 0x55FFFF,
                    "Radio: " + c.radioDispersion));
            caja.setItem(22, boton("emerald_block", "¡EMPEZAR!", 0x55FF55));
        }, (slot, button) -> {
            if (!BingoMod.puedeMandar(p)) return;
            int d = button == 1 ? -1 : 1;
            switch (slot) {
                case 0 -> c.modo = girar(c.modo, Config.Modo.values(), d);
                case 1 -> c.dificultad = girar(c.dificultad, Config.Dificultad.values(), d);
                case 2 -> c.tamano = 3 + Math.floorMod(c.tamano - 3 + d, 4);
                case 3 -> c.tiempoMinutos = Math.floorMod(c.tiempoMinutos / 15 * 15 + 15 * d, 195);
                case 4 -> c.victoria = girar(c.victoria, Config.Victoria.values(), d);
                case 5 -> c.lineas = 1 + Math.floorMod(c.lineas - 1 + d, c.tamano);
                case 6 -> c.equipos = Math.floorMod(c.equipos + d, 5);
                case 7 -> c.lockout = !c.lockout;
                case 9 -> c.limpiarInventario = !c.limpiarInventario;
                case 10 -> c.reiniciarLogros = !c.reiniciarLogros;
                case 11 -> c.keepInventory = !c.keepInventory;
                case 12 -> c.visionNocturna = !c.visionNocturna;
                case 13 -> c.dispersar = !c.dispersar;
                case 22 -> {
                    p.closeContainer();
                    BingoMod.iniciar(p.level().getServer(), p);
                }
                default -> { }
            }
            c.sanear().save();
        });
    }
}
