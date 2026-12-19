package com.confactions;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.*;

/** Every obtainable item is in the shop. Selling is always worth less than buying (see config caps). */
public class Prices {
    private static final Map<String, Double> overrides = new HashMap<>();
    private static List<Material> all = new ArrayList<>();
    private static CoNFactions pl;
    private static final Map<String, Double> caps = new HashMap<>();

    public static void init(CoNFactions plugin) {
        pl = plugin;
        ConfigurationSection o = plugin.getConfig().getConfigurationSection("price-overrides");
        if (o != null) for (String k : o.getKeys(false)) overrides.put(k.toUpperCase(), o.getDouble(k));
        caps.clear();
        caps.put("DRAGON_EGG", 25000.0);
        ConfigurationSection cs = plugin.getConfig().getConfigurationSection("sell-caps");
        if (cs != null) for (String k : cs.getKeys(false)) caps.put(k.toUpperCase(), cs.getDouble(k));
        all = new ArrayList<>();
        for (Material m : Material.values()) if (inShop(m)) all.add(m);
        all.sort(Comparator.comparing(Material::name));
    }

    public static boolean inShop(Material m) {
        if (m.isLegacy() || !m.isItem() || m.isAir()) return false;
        String n = m.name();
        // spawners are shard-shop only; admin/technical items are never sold
        if (n.equals("SPAWNER") || n.equals("TRIAL_SPAWNER") || n.equals("BEDROCK") || n.equals("BARRIER") || n.equals("LIGHT")
                || n.contains("COMMAND_BLOCK") || n.equals("STRUCTURE_BLOCK") || n.equals("STRUCTURE_VOID") || n.equals("JIGSAW")
                || n.equals("DEBUG_STICK") || n.equals("KNOWLEDGE_BOOK") || n.equals("END_PORTAL_FRAME") || n.equals("REINFORCED_DEEPSLATE")
                || n.equals("PETRIFIED_OAK_SLAB") || n.equals("TEST_BLOCK") || n.equals("TEST_INSTANCE_BLOCK") || n.equals("VAULT")
                || n.equals("OMINOUS_TRIAL_KEY") || n.equals("TRIAL_KEY") || n.equals("FROGSPAWN") && false) return false;
        return true;
    }

    public static List<Material> list(String filter) {
        if (filter == null || filter.isBlank()) return all;
        String f = filter.toUpperCase().replace(' ', '_');
        List<Material> r = new ArrayList<>();
        for (Material m : all) if (m.name().contains(f)) r.add(m);
        return r;
    }

    public static double buy(Material m) { return Math.max(1, Math.round(base(m))); }

    /** Sell price with booster; can never exceed max-sell-vs-buy of the buy price, so no buy-low/sell-high loops. */
    public static double sell(Material m, double mult) {
        double b = buy(m);
        mult = Math.min(mult, pl.getConfig().getDouble("max-sell-multiplier", 3.0));
        double s = b * pl.getConfig().getDouble("sell-ratio", 0.25) * mult;
        s = Math.min(s, b * pl.getConfig().getDouble("max-sell-vs-buy", 0.9));
        Double cap = caps.get(m.name());
        return cap == null ? s : Math.min(s, cap);
    }

    public static boolean sellable(Material m) { return inShop(m); }

    private static double base(Material m) {
        String n = m.name();
        Double o = overrides.get(n);
        if (o != null) return o;
        switch (n) {
            case "NETHER_STAR": return 80000; case "ELYTRA": return 100000; case "BEACON": return 150000;
            case "DRAGON_EGG": return 500000; case "TOTEM_OF_UNDYING": return 50000; case "ENCHANTED_GOLDEN_APPLE": return 50000;
            case "HEART_OF_THE_SEA": return 30000; case "ANCIENT_DEBRIS": return 8000; case "TRIDENT": return 20000;
            case "WITHER_SKELETON_SKULL": return 15000; case "DRAGON_HEAD": return 20000; case "CONDUIT": return 40000;
            case "ENCHANTING_TABLE": return 5000; case "ANVIL": return 1500; case "GOLDEN_APPLE": return 3000;
            default: break;
        }
        double v; boolean tier = true;
        if (n.contains("NETHERITE")) v = 20000;
        else if (n.contains("DIAMOND")) v = 2500;
        else if (n.contains("EMERALD")) v = 1500;
        else if (n.contains("GOLD")) v = 600;
        else if (n.contains("IRON")) v = 250;
        else if (n.contains("COPPER")) v = 50;
        else if (n.contains("LAPIS")) v = 100;
        else if (n.contains("REDSTONE")) v = 60;
        else if (n.contains("QUARTZ")) v = 80;
        else if (n.contains("AMETHYST")) v = 60;
        else if (n.contains("COAL")) v = 40;
        else {
            tier = false;
            if (n.endsWith("_SPAWN_EGG")) v = 5000;
            else if (n.endsWith("_LOG") || n.endsWith("_WOOD") || n.endsWith("_STEM") || n.endsWith("_HYPHAE")) v = 20;
            else if (n.endsWith("_PLANKS")) v = 6;
            else if (n.contains("STONE") || n.contains("DEEPSLATE") || n.contains("COBBLE") || n.contains("DIRT")
                    || n.contains("SAND") || n.contains("GRAVEL") || n.contains("NETHERRACK")) v = 4;
            else v = 30;
        }
        if (tier) {
            if (n.endsWith("_BLOCK")) v *= 9;
            else if (n.endsWith("_NUGGET")) v /= 9.0;
            else if (n.endsWith("_SWORD") || n.endsWith("_HOE")) v *= 2;
            else if (n.endsWith("_PICKAXE") || n.endsWith("_AXE")) v *= 3;
            else if (n.endsWith("_HELMET")) v *= 5;
            else if (n.endsWith("_CHESTPLATE")) v *= 8;
            else if (n.endsWith("_LEGGINGS")) v *= 7;
            else if (n.endsWith("_BOOTS")) v *= 4;
            else if (n.endsWith("_HORSE_ARMOR")) v *= 3;
        }
        return v;
    }
}
