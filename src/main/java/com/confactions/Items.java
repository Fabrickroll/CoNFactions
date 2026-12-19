package com.confactions;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

import static com.confactions.CoNFactions.c;

public class Items {
    public record SDef(String id, String name, Material icon, Material drop, int yield, int cost) {}

    /** Virtual spawners: yield = items produced per spawner every 20 seconds. cost = shards. */
    public static final LinkedHashMap<String, SDef> SPAWNERS = new LinkedHashMap<>();
    static {
        add("pig", "Pig", Material.PORKCHOP, Material.PORKCHOP, 3, 100);
        add("cow", "Cow", Material.BEEF, Material.BEEF, 3, 100);
        add("zombie", "Zombie", Material.ZOMBIE_HEAD, Material.ROTTEN_FLESH, 4, 150);
        add("skeleton", "Skeleton", Material.SKELETON_SKULL, Material.BONE, 3, 200);
        add("creeper", "Creeper", Material.CREEPER_HEAD, Material.GUNPOWDER, 3, 300);
        add("blaze", "Blaze", Material.BLAZE_ROD, Material.BLAZE_ROD, 2, 450);
        add("enderman", "Enderman", Material.ENDER_PEARL, Material.ENDER_PEARL, 1, 600);
        add("iron_golem", "Iron Golem", Material.IRON_INGOT, Material.IRON_INGOT, 3, 800);
    }
    private static void add(String id, String n, Material icon, Material drop, int y, int cost) {
        SPAWNERS.put(id, new SDef(id, n, icon, drop, y, cost));
    }

    /** Shard-shop-only tools. id -> cost in shards. */
    public static final LinkedHashMap<String, Integer> SHARD_TOOLS = new LinkedHashMap<>();
    static {
        SHARD_TOOLS.put("sell_axe", 500);
        SHARD_TOOLS.put("sell_pick", 800);
        SHARD_TOOLS.put("shard_pick", 1200);
    }

    public static NamespacedKey key(String k) { return new NamespacedKey(CoNFactions.I, k); }

    public static String type(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        return it.getItemMeta().getPersistentDataContainer().get(key("type"), PersistentDataType.STRING);
    }
    public static String spawnerType(ItemStack it) {
        if (!"spawner".equals(type(it))) return null;
        return it.getItemMeta().getPersistentDataContainer().get(key("stype"), PersistentDataType.STRING);
    }
    public static double mult(ItemStack it) {
        Double d = it.getItemMeta().getPersistentDataContainer().get(key("mult"), PersistentDataType.DOUBLE);
        return d == null ? 1.0 : d;
    }

    private static ItemStack make(Material m, String name, String type, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.displayName(c(name));
        im.lore(lore.stream().map(CoNFactions::c).toList());
        im.getPersistentDataContainer().set(key("type"), PersistentDataType.STRING, type);
        it.setItemMeta(im);
        return it;
    }

    public static ItemStack tool(String id) {
        ItemStack it;
        switch (id) {
            case "sell_axe" -> {
                it = make(Material.DIAMOND_AXE, "&6&lSell Axe", id, List.of("&7Logs you chop are sold instantly.", "&7Uses your sell boosters."));
                it.editMeta(m -> { m.addEnchant(Enchantment.EFFICIENCY, 5, true); m.setUnbreakable(true); });
            }
            case "sell_pick" -> {
                it = make(Material.NETHERITE_PICKAXE, "&6&lSell Pickaxe", id, List.of("&7Everything you mine is sold instantly.", "&7Uses your sell boosters."));
                it.editMeta(m -> { m.addEnchant(Enchantment.EFFICIENCY, 5, true); m.setUnbreakable(true); });
            }
            default -> {
                it = make(Material.DIAMOND_PICKAXE, "&b&lShard Pickaxe", "shard_pick", List.of("&7Mines a 3x3 area.", "&7Small chance for a shard per break."));
                it.editMeta(m -> { m.addEnchant(Enchantment.EFFICIENCY, 5, true); m.setUnbreakable(true); });
            }
        }
        return it;
    }

    public static ItemStack spawner(String id) {
        SDef d = SPAWNERS.get(id);
        ItemStack it = make(Material.SPAWNER, "&d" + d.name() + " Spawner", "spawner",
                List.of("&7Right-click a block to add it to your", "&7virtual spawners. Open them with /spawners."));
        it.editMeta(m -> m.getPersistentDataContainer().set(key("stype"), PersistentDataType.STRING, id));
        return it;
    }

    // ---------- Warfare ----------
    /** radius 0 = the whole chunk it detonates in ("one-shot territory"). */
    public record RocketDef(int tier, String name, int stars, int radius, long price, int cooldown) {}
    public record TntDef(int tier, String name, Material egg, int yield, long price) {}

    public static final List<RocketDef> ROCKETS = List.of(
            new RocketDef(1, "Rocket I", 2, 1, 25_000L, 3),
            new RocketDef(2, "Rocket II", 4, 2, 100_000L, 5),
            new RocketDef(3, "Rocket III", 8, 4, 400_000L, 8),
            new RocketDef(4, "Rocket IV", 16, 6, 1_500_000L, 15),
            new RocketDef(5, "Territory Rocket", 32, 0, 10_000_000L, 120));
    public static final List<TntDef> TNT_EGGS = List.of(
            new TntDef(1, "Boom Egg I", Material.CREEPER_SPAWN_EGG, 6, 30_000L),
            new TntDef(2, "Boom Egg II", Material.SKELETON_SPAWN_EGG, 9, 120_000L),
            new TntDef(3, "Boom Egg III", Material.BLAZE_SPAWN_EGG, 13, 500_000L),
            new TntDef(4, "Boom Egg IV", Material.GHAST_SPAWN_EGG, 18, 2_000_000L),
            new TntDef(5, "Boom Egg V", Material.WITHER_SKELETON_SPAWN_EGG, 25, 8_000_000L));

    public static int tier(ItemStack it) {
        Integer t = it.getItemMeta().getPersistentDataContainer().get(key("tier"), PersistentDataType.INTEGER);
        return t == null ? 1 : Math.max(1, Math.min(t, 5));
    }

    public static ItemStack warRocket(int tier) {
        RocketDef d = ROCKETS.get(tier - 1);
        ItemStack it = make(Material.FIREWORK_ROCKET, "&c&l" + d.name(), "war_rocket", List.of(
                "&7Firework stars: &f" + d.stars(),
                d.radius() == 0 ? "&7Blast: &4the entire chunk it hits" : "&7Blast radius: &f" + d.radius() + " blocks",
                "&7Cooldown: &f" + d.cooldown() + "s", "&7Right-click to fire."));
        it.editMeta(m -> m.getPersistentDataContainer().set(key("tier"), PersistentDataType.INTEGER, tier));
        return it;
    }

    public static ItemStack tntEgg(int tier) {
        TntDef d = TNT_EGGS.get(tier - 1);
        ItemStack it = make(d.egg(), "&6&l" + d.name(), "tnt_egg", List.of(
                "&7TNT power: &f" + d.yield() + " &7(normal TNT is 4)", "&7Right-click to place lit TNT."));
        it.editMeta(m -> m.getPersistentDataContainer().set(key("tier"), PersistentDataType.INTEGER, tier));
        return it;
    }

    public static ItemStack shardBooster() {
        double mult = CoNFactions.I.getConfig().getDouble("shard-booster-mult", 3);
        int min = CoNFactions.I.getConfig().getInt("shard-booster-minutes", 30);
        return make(Material.NETHER_STAR, "&b&lShard Booster", "shard_booster",
                List.of("&7Right-click: shard rate x" + mult + " for " + min + " min."));
    }

    public static ItemStack shardBook() {
        int n = CoNFactions.I.getConfig().getInt("shard-book-shards", 50);
        return make(Material.ENCHANTED_BOOK, "&b&lShard Book", "shard_book", List.of("&7Right-click: gain " + n + " shards."));
    }

    public static ItemStack sellBooster(double mult) {
        int min = CoNFactions.I.getConfig().getInt("sell-booster-minutes", 30);
        ItemStack it = make(Material.EMERALD, "&a&lSell Booster &7(x" + mult + ")", "sell_booster",
                List.of("&7Right-click: sell prices x" + mult + " for " + min + " min."));
        it.editMeta(m -> m.getPersistentDataContainer().set(key("mult"), PersistentDataType.DOUBLE, mult));
        return it;
    }
}
