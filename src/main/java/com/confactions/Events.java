package com.confactions;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.entity.FireworkExplodeEvent;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.*;

import static com.confactions.CoNFactions.c;
import static com.confactions.CoNFactions.fmt;

public class Events implements Listener {
    private final CoNFactions pl;
    private final Map<UUID, String> lastOwner = new HashMap<>();
    private final Random rnd = new Random();

    public Events(CoNFactions pl) { this.pl = pl; }

    // ---------- protection ----------
    private boolean canBuild(Player p, Location l) {
        if (p.hasPermission("conf.admin.bypass")) return true;
        String o = pl.claims.get(pl.ck(l));
        if (o == null) return true;
        if (o.startsWith("@")) return false;
        Faction f = pl.factions.get(o);
        if (f == null || pl.overclaimed(f)) return true;
        return f == pl.factionOf(p.getUniqueId());
    }
    private boolean canInteract(Player p, Location l) {
        String o = pl.claims.get(pl.ck(l));
        if (o != null && o.startsWith("@")) return true;
        return canBuild(p, l);
    }
    private void deny(Player p, Location l) {
        String o = pl.claims.get(pl.ck(l));
        String who = o == null ? "" : o.startsWith("@") ? o.substring(1).toLowerCase() : pl.factions.get(o).name;
        p.sendActionBar(c("&cYou can't do that in &f" + who + "&c's land."));
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) { pl.pd(e.getPlayer()); }
    @EventHandler public void onQuit(PlayerQuitEvent e) { lastOwner.remove(e.getPlayer().getUniqueId()); }

    @EventHandler public void onMove(PlayerMoveEvent e) {
        Location a = e.getFrom(), b = e.getTo();
        if ((a.getBlockX() >> 4) == (b.getBlockX() >> 4) && (a.getBlockZ() >> 4) == (b.getBlockZ() >> 4)
                && a.getWorld() == b.getWorld()) return;
        Player p = e.getPlayer();
        String o = pl.claims.get(pl.ck(b));
        String prev = lastOwner.getOrDefault(p.getUniqueId(), "");
        String now = o == null ? "" : o;
        if (prev.equals(now)) return;
        lastOwner.put(p.getUniqueId(), now);
        Title.Times t = Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(1800), Duration.ofMillis(400));
        if (o == null) { p.sendActionBar(c("&7Wilderness")); return; }
        if (o.equals("@WARZONE")) { p.showTitle(Title.title(c("&c&lWarzone"), c("&7PvP is on, building is disabled"), t)); return; }
        if (o.equals("@SAFEZONE")) { p.showTitle(Title.title(c("&a&lSafezone"), c("&7No damage here"), t)); return; }
        Faction f = pl.factions.get(o);
        if (f == null) return;
        p.showTitle(Title.title(c("&e&l" + f.name), c("&7" + f.description), t));
    }

    @EventHandler public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer(); Block b = e.getBlock();
        if (!canBuild(p, b.getLocation())) { e.setCancelled(true); deny(p, b.getLocation()); return; }
        ItemStack tool = p.getInventory().getItemInMainHand();
        String t = Items.type(tool);
        if (t == null) return;
        PlayerData d = pl.pd(p);
        switch (t) {
            case "sell_axe" -> { if (Tag.LOGS.isTagged(b.getType())) sellDrops(p, d, b, tool, e); }
            case "sell_pick" -> sellDrops(p, d, b, tool, e);
            case "shard_pick" -> {
                if (rnd.nextInt(100) == 0) { d.shards++; p.sendActionBar(c("&b+1 shard")); }
                BlockFace face = p.getTargetBlockFace(8);
                if (face == null) face = BlockFace.UP;
                for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                    if (i == 0 && j == 0) continue;
                    Block n = switch (face) {
                        case UP, DOWN -> b.getRelative(i, 0, j);
                        case NORTH, SOUTH -> b.getRelative(i, j, 0);
                        default -> b.getRelative(0, i, j);
                    };
                    Material m = n.getType();
                    if (m.isAir() || m.getHardness() < 0 || m == Material.SPAWNER || m == Material.BEDROCK) continue;
                    if (!canBuild(p, n.getLocation())) continue;
                    n.breakNaturally(tool);
                }
            }
            default -> {}
        }
    }

    private void sellDrops(Player p, PlayerData d, Block b, ItemStack tool, BlockBreakEvent e) {
        Collection<ItemStack> drops = b.getDrops(tool, p);
        e.setDropItems(false);
        double total = 0, mult = d.sellMult();
        for (ItemStack it : drops) {
            if (Prices.sellable(it.getType())) total += Prices.sell(it.getType(), mult) * it.getAmount();
            else p.getInventory().addItem(it).values().forEach(r -> p.getWorld().dropItemNaturally(p.getLocation(), r));
        }
        d.money += total;
        if (total > 0) p.sendActionBar(c("&a+$" + fmt(total)));
    }

    @EventHandler public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (!canBuild(p, e.getBlock().getLocation())) { e.setCancelled(true); deny(p, e.getBlock().getLocation()); return; }
        String st = Items.spawnerType(e.getItemInHand());
        if (st == null) return;
        e.setCancelled(true);
        ItemStack hand = p.getInventory().getItem(e.getHand());
        hand.setAmount(hand.getAmount() - 1);
        pl.pd(p).spawners.merge(st, 1, Integer::sum);
        p.sendMessage(c("&dAdded a &f" + Items.SPAWNERS.get(st).name() + " &dspawner. Use &f/spawners&d."));
    }

    @EventHandler public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        boolean right = e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (right && e.getHand() == EquipmentSlot.HAND) {
            ItemStack it = p.getInventory().getItemInMainHand();
            String t = Items.type(it);
            if (t != null && !t.equals("spawner") && !t.endsWith("axe") && !t.endsWith("pick")) {
                PlayerData d = pl.pd(p);
                var cfg = pl.getConfig();
                switch (t) {
                    case "war_rocket" -> {
                        Items.RocketDef def = Items.ROCKETS.get(Items.tier(it) - 1);
                        if (inSafezone(p) || cooling(p, "rocket" + def.tier(), def.cooldown())) { e.setCancelled(true); return; }
                        launchRocket(p, def);
                    }
                    case "tnt_egg" -> {
                        Items.TntDef def = Items.TNT_EGGS.get(Items.tier(it) - 1);
                        if (inSafezone(p) || cooling(p, "tnt", 2)) { e.setCancelled(true); return; }
                        spawnTnt(p, def, e);
                    }
                    case "shard_booster" -> {
                        d.shardBoostMult = cfg.getDouble("shard-booster-mult", 3);
                        d.shardBoostUntil = System.currentTimeMillis() + cfg.getInt("shard-booster-minutes", 30) * 60_000L;
                        p.sendMessage(c("&bShard booster active: x" + d.shardBoostMult));
                    }
                    case "shard_book" -> {
                        int n = cfg.getInt("shard-book-shards", 50);
                        d.shards += n; p.sendMessage(c("&bYou gained &f" + n + " &bshards."));
                    }
                    case "sell_booster" -> {
                        double m = Math.min(Items.mult(it), cfg.getDouble("max-sell-multiplier", 3.0));
                        d.sellBoostMult = m;
                        d.sellBoostUntil = System.currentTimeMillis() + cfg.getInt("sell-booster-minutes", 30) * 60_000L;
                        p.sendMessage(c("&aSell booster active: x" + m));
                    }
                    default -> { return; }
                }
                it.setAmount(it.getAmount() - 1);
                e.setCancelled(true);
                return;
            }
        }
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && !canInteract(p, e.getClickedBlock().getLocation())) {
            e.setCancelled(true); deny(p, e.getClickedBlock().getLocation());
        }
    }

    // ---------- combat / death ----------
    @EventHandler public void onDeath(PlayerDeathEvent e) {
        PlayerData d = pl.pd(e.getEntity());
        double loss = d.power * pl.getConfig().getDouble("power-loss-on-death", 0.10);
        d.power -= loss;
        e.getEntity().sendMessage(c("&cYou lost &f" + String.format("%.2f", loss) + " &cpower. Now: &f" + String.format("%.2f", d.power)));
    }

    @EventHandler public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && "@SAFEZONE".equals(pl.claims.get(pl.ck(p.getLocation())))) e.setCancelled(true);
    }

    @EventHandler public void onPvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim) || !(e.getDamager() instanceof Player hitter)) return;
        Faction a = pl.factionOf(hitter.getUniqueId()), b = pl.factionOf(victim.getUniqueId());
        if (a != null && (a == b || pl.allied(a, b))) { e.setCancelled(true); hitter.sendActionBar(c("&cThat's a friend.")); }
    }

    // ---------- warfare ----------
    private final Map<String, Long> cooldowns = new HashMap<>();

    private boolean inSafezone(Player p) {
        if ("@SAFEZONE".equals(pl.claims.get(pl.ck(p.getLocation())))) { p.sendActionBar(c("&cNo warfare in the safezone.")); return true; }
        return false;
    }

    private boolean cooling(Player p, String id, int seconds) {
        String k = p.getUniqueId() + id;
        long now = System.currentTimeMillis(), until = cooldowns.getOrDefault(k, 0L);
        if (now < until) { p.sendActionBar(c("&cCooldown: " + ((until - now) / 1000 + 1) + "s")); return true; }
        cooldowns.put(k, now + seconds * 1000L);
        return false;
    }

    private void launchRocket(Player p, Items.RocketDef def) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        Color[] cols = {Color.RED, Color.ORANGE, Color.YELLOW, Color.WHITE};
        p.getWorld().spawn(eye.clone().add(dir.clone().multiply(1.5)), Firework.class, fw -> {
            FireworkMeta m = fw.getFireworkMeta();
            m.setPower(pl.getConfig().getInt("warfare.rocket-power", 2));
            for (int i = 0; i < def.stars(); i++)
                m.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.LARGE_BALL).withColor(cols[i % cols.length])
                        .withFade(Color.BLACK).flicker(i % 2 == 0).build());
            fw.setFireworkMeta(m);
            fw.setShooter(p);
            fw.setShotAtAngle(true);
            fw.setVelocity(dir.clone().multiply(1.2));
            fw.getPersistentDataContainer().set(Items.key("tier"), PersistentDataType.INTEGER, def.tier());
        });
    }

    private void spawnTnt(Player p, Items.TntDef def, PlayerInteractEvent e) {
        Location loc;
        if (e.getClickedBlock() != null) loc = e.getClickedBlock().getRelative(e.getBlockFace()).getLocation().add(0.5, 0, 0.5);
        else loc = p.getEyeLocation().add(p.getEyeLocation().getDirection().multiply(2));
        float power = Math.min(def.yield(), pl.getConfig().getInt("warfare.max-tnt-yield", 25));
        p.getWorld().spawn(loc, TNTPrimed.class, t -> {
            t.setFuseTicks(60); t.setYield(power); t.setSource(p);
            t.getPersistentDataContainer().set(Items.key("wtnt"), PersistentDataType.INTEGER, 1);
        });
    }

    /** Warfare never touches safezone/warzone, or the shooter's own / allied land. */
    private boolean warBlocked(Player src, Block b) {
        String o = pl.claims.get(pl.ck(b.getLocation()));
        if (o == null) return false;
        if (o.startsWith("@")) return true;
        Faction f = pl.factions.get(o);
        if (f == null || src == null) return false;
        Faction mine = pl.factionOf(src.getUniqueId());
        return mine != null && (mine == f || pl.allied(mine, f));
    }

    @EventHandler public void onFirework(FireworkExplodeEvent e) {
        Firework fw = e.getEntity();
        Integer tier = fw.getPersistentDataContainer().get(Items.key("tier"), PersistentDataType.INTEGER);
        if (tier == null) return;
        Items.RocketDef def = Items.ROCKETS.get(Math.max(1, Math.min(tier, 5)) - 1);
        Player src = fw.getShooter() instanceof Player pp ? pp : null;
        Location c = fw.getLocation();
        World w = c.getWorld();
        int r = def.radius(), vert = pl.getConfig().getInt("warfare.territory-vertical", 20);
        int x0, x1, z0, z1, y0, y1;
        if (r == 0) {
            x0 = (c.getBlockX() >> 4) << 4; x1 = x0 + 15; z0 = (c.getBlockZ() >> 4) << 4; z1 = z0 + 15;
            y0 = c.getBlockY() - vert; y1 = c.getBlockY() + vert;
        } else {
            x0 = c.getBlockX() - r; x1 = c.getBlockX() + r; z0 = c.getBlockZ() - r; z1 = c.getBlockZ() + r;
            y0 = c.getBlockY() - r; y1 = c.getBlockY() + r;
        }
        y0 = Math.max(y0, w.getMinHeight()); y1 = Math.min(y1, w.getMaxHeight() - 1);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = y0; y <= y1; y++) {
            if (r > 0) {
                double dx = x + 0.5 - c.getX(), dy = y + 0.5 - c.getY(), dz = z + 0.5 - c.getZ();
                if (dx * dx + dy * dy + dz * dz > r * r) continue;
            }
            Block b = w.getBlockAt(x, y, z);
            Material m = b.getType();
            if (m.isAir() || m.getHardness() < 0 || m == Material.SPAWNER) continue;
            if (warBlocked(src, b)) continue;
            b.setType(Material.AIR, false);
        }
    }

    @EventHandler public void onExplode(EntityExplodeEvent e) {
        if (e.getEntity() instanceof TNTPrimed t && t.getPersistentDataContainer().has(Items.key("wtnt"), PersistentDataType.INTEGER)) {
            Player src = t.getSource() instanceof Player pp ? pp : null;
            e.blockList().removeIf(b -> warBlocked(src, b));
            return;
        }
        e.blockList().removeIf(b -> {
            String o = pl.claims.get(pl.ck(b.getLocation()));
            if (o == null) return false;
            if (o.startsWith("@")) return true;
            Faction f = pl.factions.get(o);
            return f != null && !pl.overclaimed(f);
        });
    }

    // ---------- menus ----------
    @EventHandler public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Menus.Holder) e.setCancelled(true);
    }

    @EventHandler public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Menus.Holder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getInventory()) return;
        ItemStack cur = e.getCurrentItem();
        if (cur == null || cur.getType().isAir()) return;
        PlayerData d = pl.pd(p);
        int slot = e.getSlot();
        ClickType ct = e.getClick();
        var cfg = pl.getConfig();
        switch (h.type) {
            case "SHOP" -> {
                if (slot == 45) { Menus.openShop(p, h.page - 1, h.filter); return; }
                if (slot == 53) { Menus.openShop(p, h.page + 1, h.filter); return; }
                if (slot == 49) { Menus.openSpecials(p); return; }
                if (slot == 47) { Menus.openWarfare(p); return; }
                if (slot >= 45) return;
                Material m = cur.getType();
                int amt = ct.isShiftClick() ? 64 : ct.isRightClick() ? 16 : 1;
                amt = Math.min(amt, m.getMaxStackSize());
                double cost = Prices.buy(m) * amt;
                if (d.money < cost) { p.sendActionBar(c("&cNot enough money.")); return; }
                d.money -= cost;
                give(p, new ItemStack(m, amt));
                p.sendActionBar(c("&aBought " + amt + "x " + m.name().toLowerCase() + " for $" + fmt(cost)));
            }
            case "SPECIAL" -> {
                long sp = cfg.getLong("shard-price-money", 10000);
                switch (slot) {
                    case 10 -> buyShards(p, d, 1, sp);
                    case 11 -> buyShards(p, d, 10, sp);
                    case 12 -> buyShards(p, d, 100, sp);
                    case 14 -> buyItem(p, d, Items.shardBooster(), cfg.getLong("shard-booster-price"));
                    case 15 -> buyItem(p, d, Items.shardBook(), cfg.getLong("shard-book-price"));
                    case 19 -> buyItem(p, d, Items.sellBooster(1.5), cfg.getLong("sell-booster-prices.1.5"));
                    case 20 -> buyItem(p, d, Items.sellBooster(2.0), cfg.getLong("sell-booster-prices.2.0"));
                    case 21 -> buyItem(p, d, Items.sellBooster(3.0), cfg.getLong("sell-booster-prices.3.0"));
                    case 26 -> Menus.openShop(p, 0, null);
                    default -> {}
                }
            }
            case "SHARD" -> {
                String t = Items.type(cur);
                if (t == null) return;
                int cost; ItemStack give;
                if (t.equals("spawner")) {
                    String st = Items.spawnerType(cur);
                    cost = Items.SPAWNERS.get(st).cost(); give = Items.spawner(st);
                } else if (Items.SHARD_TOOLS.containsKey(t)) {
                    cost = Items.SHARD_TOOLS.get(t); give = Items.tool(t);
                } else return;
                if (d.shards < cost) { p.sendActionBar(c("&cNot enough shards (" + cost + " needed).")); return; }
                d.shards -= cost;
                give(p, give);
                p.sendActionBar(c("&bPurchased for " + cost + " shards."));
                Menus.openShardShop(p);
            }
            case "WARFARE" -> {
                if (slot == 35) { Menus.openShop(p, 0, null); return; }
                String t = Items.type(cur);
                if (t == null) return;
                int tier = Items.tier(cur);
                long cost; ItemStack give;
                if (t.equals("war_rocket")) { cost = Items.ROCKETS.get(tier - 1).price(); give = Items.warRocket(tier); }
                else if (t.equals("tnt_egg")) { cost = Items.TNT_EGGS.get(tier - 1).price(); give = Items.tntEgg(tier); }
                else return;
                buyItem(p, d, give, cost);
            }
            case "SPAWNERS" -> {
                String id = null; int i = 0;
                for (var en : d.spawners.entrySet()) {
                    if (en.getValue() <= 0) continue;
                    if (i++ == slot) { id = en.getKey(); break; }
                }
                if (id == null) return;
                Items.SDef def = Items.SPAWNERS.get(id);
                long st = d.stored.getOrDefault(id, 0L);
                if (st <= 0) return;
                if (ct.isRightClick()) {
                    long take = Math.min(st, 2304);
                    d.stored.put(id, st - take);
                    long left = take;
                    while (left > 0) { int n = (int) Math.min(left, def.drop().getMaxStackSize()); give(p, new ItemStack(def.drop(), n)); left -= n; }
                } else {
                    double v = st * Prices.sell(def.drop(), d.sellMult());
                    d.money += v; d.stored.put(id, 0L);
                    p.sendActionBar(c("&aSold for $" + fmt(v)));
                }
                Menus.openSpawners(p);
            }
            default -> {}
        }
    }

    private void buyShards(Player p, PlayerData d, int n, long each) {
        double cost = (double) n * each;
        if (d.money < cost) { p.sendActionBar(c("&cNot enough money.")); return; }
        d.money -= cost; d.shards += n;
        p.sendActionBar(c("&bBought " + n + " shard(s)."));
    }
    private void buyItem(Player p, PlayerData d, ItemStack it, long cost) {
        if (d.money < cost) { p.sendActionBar(c("&cNot enough money.")); return; }
        d.money -= cost; give(p, it);
        p.sendActionBar(c("&aPurchased."));
    }
    private void give(Player p, ItemStack it) {
        p.getInventory().addItem(it).values().forEach(r -> p.getWorld().dropItemNaturally(p.getLocation(), r));
    }
}
