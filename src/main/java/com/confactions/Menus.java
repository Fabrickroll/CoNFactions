package com.confactions;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

import static com.confactions.CoNFactions.c;
import static com.confactions.CoNFactions.fmt;

public class Menus {
    public static class Holder implements InventoryHolder {
        public final String type; public int page; public String filter; public Inventory inv;
        public Holder(String type) { this.type = type; }
        @Override public Inventory getInventory() { return inv; }
    }

    static ItemStack icon(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.displayName(c(name));
        im.lore(Arrays.stream(lore).map(CoNFactions::c).toList());
        it.setItemMeta(im);
        return it;
    }

    // ---- infinite shop (all items, paginated, searchable with /shop <text>) ----
    public static void openShop(Player p, int page, String filter) {
        List<Material> l = Prices.list(filter);
        int pages = Math.max(1, (l.size() + 44) / 45);
        page = Math.max(0, Math.min(page, pages - 1));
        Holder h = new Holder("SHOP"); h.page = page; h.filter = filter;
        Inventory inv = Bukkit.createInventory(h, 54, c("&8Shop &7(" + (page + 1) + "/" + pages + ")"));
        h.inv = inv;
        double mult = CoNFactions.I.pd(p).sellMult();
        for (int i = 0; i < 45; i++) {
            int idx = page * 45 + i;
            if (idx >= l.size()) break;
            Material m = l.get(idx);
            ItemStack it = new ItemStack(m);
            ItemMeta im = it.getItemMeta();
            im.lore(List.of(c("&7Buy: &a$" + fmt(Prices.buy(m))), c("&7Sell: &e$" + fmt(Prices.sell(m, mult))),
                    c("&8Left: x1  Right: x16  Shift: x64")));
            it.setItemMeta(im);
            inv.setItem(i, it);
        }
        inv.setItem(45, icon(Material.ARROW, "&ePrevious"));
        inv.setItem(47, icon(Material.FIREWORK_ROCKET, "&cWarfare", "&7War rockets and TNT eggs"));
        inv.setItem(49, icon(Material.NETHER_STAR, "&bSpecials", "&7Shards, shard boosters,", "&7shard books, sell boosters"));
        inv.setItem(53, icon(Material.ARROW, "&eNext"));
        p.openInventory(inv);
    }

    public static void openSpecials(Player p) {
        var cfg = CoNFactions.I.getConfig();
        Holder h = new Holder("SPECIAL");
        Inventory inv = Bukkit.createInventory(h, 27, c("&8Specials"));
        h.inv = inv;
        long sp = cfg.getLong("shard-price-money", 10000);
        inv.setItem(10, icon(Material.PRISMARINE_SHARD, "&bBuy 1 Shard", "&7Price: &a$" + fmt(sp)));
        inv.setItem(11, icon(Material.PRISMARINE_SHARD, "&bBuy 10 Shards", "&7Price: &a$" + fmt(sp * 10)));
        inv.setItem(12, icon(Material.PRISMARINE_SHARD, "&bBuy 100 Shards", "&7Price: &a$" + fmt(sp * 100)));
        ItemStack b = Items.shardBooster(); b.editMeta(m -> { var l = new ArrayList<>(m.lore()); l.add(c("&7Price: &a$" + fmt(cfg.getLong("shard-booster-price")))); m.lore(l); });
        inv.setItem(14, b);
        ItemStack k = Items.shardBook(); k.editMeta(m -> { var l = new ArrayList<>(m.lore()); l.add(c("&7Price: &a$" + fmt(cfg.getLong("shard-book-price")))); m.lore(l); });
        inv.setItem(15, k);
        int s = 19;
        for (String key : List.of("1.5", "2.0", "3.0")) {
            double mult = Double.parseDouble(key);
            ItemStack sb = Items.sellBooster(mult);
            sb.editMeta(m -> { var l = new ArrayList<>(m.lore()); l.add(c("&7Price: &a$" + fmt(cfg.getLong("sell-booster-prices." + key)))); m.lore(l); });
            inv.setItem(s++, sb);
        }
        inv.setItem(26, icon(Material.BARRIER, "&cBack"));
        p.openInventory(inv);
    }

    public static void openWarfare(Player p) {
        Holder h = new Holder("WARFARE");
        Inventory inv = Bukkit.createInventory(h, 36, c("&8Warfare"));
        h.inv = inv;
        int s = 10;
        for (Items.RocketDef d : Items.ROCKETS) {
            ItemStack it = Items.warRocket(d.tier());
            it.editMeta(m -> { var l = new ArrayList<>(m.lore()); l.add(c("&7Price: &a$" + fmt(d.price()))); m.lore(l); });
            inv.setItem(s++, it);
        }
        s = 19;
        for (Items.TntDef d : Items.TNT_EGGS) {
            ItemStack it = Items.tntEgg(d.tier());
            it.editMeta(m -> { var l = new ArrayList<>(m.lore()); l.add(c("&7Price: &a$" + fmt(d.price()))); m.lore(l); });
            inv.setItem(s++, it);
        }
        inv.setItem(35, icon(Material.BARRIER, "&cBack"));
        p.openInventory(inv);
    }

    // ---- shard shop: the ONLY place to get spawners and shard tools ----
    public static void openShardShop(Player p) {
        Holder h = new Holder("SHARD");
        Inventory inv = Bukkit.createInventory(h, 36, c("&8Shard Shop &b(" + CoNFactions.I.pd(p).shards + " shards)"));
        h.inv = inv;
        int s = 1;
        for (var e : Items.SHARD_TOOLS.entrySet()) {
            ItemStack it = Items.tool(e.getKey());
            it.editMeta(m -> { var l = new ArrayList<>(m.lore()); l.add(c("&7Price: &b" + e.getValue() + " shards")); m.lore(l); });
            inv.setItem(s++, it);
        }
        s = 9;
        for (Items.SDef d : Items.SPAWNERS.values()) {
            ItemStack it = Items.spawner(d.id());
            it.editMeta(m -> { var l = new ArrayList<>(m.lore());
                l.add(c("&7Makes: &f" + d.yield() + "x " + d.drop().name().toLowerCase() + " / 20s"));
                l.add(c("&7Price: &b" + d.cost() + " shards")); m.lore(l); });
            inv.setItem(s++, it);
        }
        p.openInventory(inv);
    }

    // ---- virtual spawners ----
    public static void openSpawners(Player p) {
        PlayerData d = CoNFactions.I.pd(p);
        Holder h = new Holder("SPAWNERS");
        Inventory inv = Bukkit.createInventory(h, 27, c("&8Your Spawners"));
        h.inv = inv;
        int s = 0;
        double mult = d.sellMult();
        for (var e : d.spawners.entrySet()) {
            Items.SDef def = Items.SPAWNERS.get(e.getKey());
            if (def == null || e.getValue() <= 0 || s >= 27) continue;
            long st = d.stored.getOrDefault(e.getKey(), 0L);
            double val = st * Prices.sell(def.drop(), mult);
            inv.setItem(s++, icon(def.icon(), "&d" + def.name() + " Spawner &7x" + e.getValue(),
                    "&7Stored: &f" + st + " " + def.drop().name().toLowerCase(),
                    "&7Worth: &e$" + fmt(val),
                    "&aLeft-click: sell all", "&eRight-click: take items"));
        }
        p.openInventory(inv);
    }
}
