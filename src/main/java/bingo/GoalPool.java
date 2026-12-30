package bingo;

import java.util.*;

/** Listas de retos por dificultad. Edita aqui para anadir mas. */
public final class GoalPool {
    private static final String[] ITEMS = {
        // facil
        "oak_log birch_log spruce_log cobblestone coal charcoal torch crafting_table furnace chest ladder bread apple wheat " +
        "wheat_seeds egg leather beef porkchop chicken mutton white_wool feather bone string arrow gunpowder rotten_flesh flint " +
        "stick bowl paper sugar_cane sand gravel clay_ball glass iron_ingot copper_ingot bucket shears stone_pickaxe " +
        "dandelion poppy oak_boat oak_door white_bed cooked_beef glass_bottle",
        // normal
        "gold_ingot redstone lapis_lazuli diamond emerald obsidian water_bucket lava_bucket milk_bucket compass clock shield " +
        "bow crossbow fishing_rod book bookshelf cake cookie pumpkin_pie golden_apple ender_pearl slime_ball honey_bottle " +
        "painting item_frame rail minecart piston tnt jukebox note_block lantern campfire flint_and_steel amethyst_shard " +
        "spyglass brush netherrack quartz glowstone_dust",
        // dificil
        "blaze_rod ghast_tear magma_cream nether_wart ancient_debris netherite_scrap crying_obsidian ender_eye " +
        "diamond_block golden_carrot enchanting_table anvil brewing_stand name_tag saddle nautilus_shell " +
        "wither_skeleton_skull sea_lantern observer powered_rail"
    };
    private static final String[] MOBS = {
        "zombie skeleton creeper spider cow pig sheep chicken squid salmon cod drowned",
        "enderman witch slime bat glow_squid husk stray cave_spider pillager wolf rabbit zombie_villager " +
        "blaze ghast magma_cube piglin zombified_piglin hoglin silverfish",
        "wither_skeleton guardian phantom breeze bogged shulker evoker vindicator ravager piglin_brute elder_guardian"
    };
    // ruta del logro = icono
    private static final String[] LOGROS = {
        "story/mine_stone=wooden_pickaxe story/upgrade_tools=stone_pickaxe story/smelt_iron=iron_ingot " +
        "story/obtain_armor=iron_chestplate story/lava_bucket=lava_bucket story/iron_tools=iron_pickaxe " +
        "adventure/sleep_in_bed=red_bed adventure/kill_a_mob=iron_sword adventure/trade=emerald " +
        "adventure/shoot_arrow=bow husbandry/plant_seed=wheat husbandry/breed_an_animal=hay_block " +
        "husbandry/tame_an_animal=lead husbandry/fishy_business=fishing_rod husbandry/tactical_fishing=pufferfish_bucket",
        "story/form_obsidian=obsidian story/mine_diamond=diamond story/enter_the_nether=flint_and_steel " +
        "story/shiny_gear=diamond_chestplate story/enchant_item=enchanted_book story/deflect_arrow=shield " +
        "nether/find_fortress=nether_bricks nether/obtain_blaze_rod=blaze_rod nether/distract_piglin=gold_ingot " +
        "nether/brew_potion=potion nether/ride_strider=warped_fungus_on_a_stick adventure/ol_betsy=crossbow " +
        "husbandry/safely_harvest_honey=honey_bottle husbandry/make_a_sign_glow=glow_ink_sac husbandry/wax_on=honeycomb " +
        "husbandry/tadpole_in_a_bucket=tadpole_bucket husbandry/axolotl_in_a_bucket=axolotl_bucket",
        "story/cure_zombie_villager=golden_apple story/follow_ender_eye=ender_eye story/enter_the_end=end_stone " +
        "end/kill_dragon=dragon_head nether/get_wither_skull=wither_skeleton_skull nether/find_bastion=polished_blackstone_bricks " +
        "nether/obtain_ancient_debris=ancient_debris nether/return_to_sender=fire_charge adventure/totem_of_undying=totem_of_undying " +
        "adventure/sniper_duel=arrow adventure/throw_trident=trident adventure/spyglass_at_parrot=spyglass"
    };

    private static List<Goal> nivel(Goal.Type type, int n) {
        String[] src = type == Goal.Type.ITEM ? ITEMS : type == Goal.Type.MOB ? MOBS : LOGROS;
        List<Goal> out = new ArrayList<>();
        for (String entry : src[n].trim().split("\\s+")) {
            String[] p = entry.split("=");
            String id = "minecraft:" + p[0];
            String icon = switch (type) {
                case ITEM -> id;
                case MOB -> id + "_spawn_egg";
                case LOGRO -> "minecraft:" + p[1];
            };
            out.add(new Goal(type, id, icon));
        }
        return out;
    }

    static List<Goal> todosLosLogros() {
        List<Goal> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) out.addAll(nivel(Goal.Type.LOGRO, i));
        return out;
    }

    /** Retos barajados: primero los de la dificultad elegida y, si faltan, los de niveles superiores. */
    private static Deque<Goal> mazo(Goal.Type type, Config c, Set<String> vetados, Random r, int minimo) {
        int max = c.dificultad.ordinal();
        // un mob comparte id con su carne (pollo, salmon...): los vetos no se aplican a mobs
        if (type == Goal.Type.MOB) vetados = Set.of();
        final Set<String> fuera = vetados;
        List<Goal> base = new ArrayList<>();
        for (int i = 0; i <= max; i++) base.addAll(nivel(type, i));
        base.removeIf(g -> fuera.contains(g.id()) || c.excluidos.contains(g.id()));
        Collections.shuffle(base, r);
        for (int i = max + 1; i < 3 && base.size() < minimo; i++) {
            List<Goal> extra = nivel(type, i);
            extra.removeIf(g -> fuera.contains(g.id()) || c.excluidos.contains(g.id()));
            Collections.shuffle(extra, r);
            base.addAll(extra);
        }
        return new ArrayDeque<>(base);
    }

    public static List<Goal> generar(Config c, Set<String> vetados, Random r) {
        int total = c.tamano * c.tamano;
        List<Goal.Type> tipos = switch (c.modo) {
            case ITEMS -> List.of(Goal.Type.ITEM);
            case MOBS -> List.of(Goal.Type.MOB);
            case LOGROS -> List.of(Goal.Type.LOGRO);
            case MIXTO -> List.of(Goal.Type.ITEM, Goal.Type.LOGRO, Goal.Type.MOB);
        };
        List<Deque<Goal>> mazos = new ArrayList<>();
        for (Goal.Type t : tipos) mazos.add(mazo(t, c, vetados, r, total / tipos.size() + 1));
        List<Goal> card = new ArrayList<>();
        while (card.size() < total && mazos.stream().anyMatch(d -> !d.isEmpty())) {
            for (Deque<Goal> d : mazos) if (card.size() < total && !d.isEmpty()) card.add(d.pop());
        }
        Collections.shuffle(card, r);
        return card;
    }
}
