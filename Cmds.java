package com.confactions;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.*;

import static com.confactions.CoNFactions.c;
import static com.confactions.CoNFactions.fmt;

public class Cmds implements CommandExecutor {
    private final CoNFactions pl;
    private final Map<UUID, Set<String>> invites = new HashMap<>();
    private final Map<String, Set<String>> allyReqs = new HashMap<>();

    public Cmds(CoNFactions pl) { this.pl = pl; }

    private void msg(CommandSender s, String m) { s.sendMessage(c(m)); }

    @Override public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) { msg(s, "Players only."); return true; }
        PlayerData d = pl.pd(p);
        switch (cmd.getName().toLowerCase()) {
            case "f" -> faction(p, d, a);
            case "shop" -> Menus.openShop(p, 0, a.length > 0 ? String.join(" ", a) : null);
            case "shardshop" -> Menus.openShardShop(p);
            case "spawners" -> Menus.openSpawners(p);
            case "shards" -> msg(p, "&bShards: &f" + d.shards + " &7(next in ~" + String.format("%.1f", Math.max(0, pl.getConfig().getDouble("minutes-per-shard", 10) - d.shardProgress)) + " min)");
            case "bal" -> {
                if (a.length > 0) {
                    Player t = Bukkit.getPlayerExact(a[0]);
                    if (t == null) { msg(p, "&cPlayer not online."); return true; }
                    msg(p, "&a" + t.getName() + "'s balance: $" + fmt(pl.pd(t).money));
                } else msg(p, "&aBalance: $" + fmt(d.money));
            }
            case "pay" -> {
                if (a.length < 2) { msg(p, "&cUsage: /pay <player> <amount>"); return true; }
                Player t = Bukkit.getPlayerExact(a[0]);
                if (t == null || t == p) { msg(p, "&cInvalid player."); return true; }
                double amt;
                try { amt = Double.parseDouble(a[1]); } catch (Exception ex) { msg(p, "&cInvalid amount."); return true; }
                if (!(amt > 0) || Double.isInfinite(amt) || d.money < amt) { msg(p, "&cInvalid amount or not enough money."); return true; }
                d.money -= amt; pl.pd(t).money += amt;
                msg(p, "&aPaid $" + fmt(amt) + " to " + t.getName()); msg(t, "&a" + p.getName() + " paid you $" + fmt(amt));
            }
            case "baltop" -> baltop(p);
            case "sell" -> sell(p, d, a.length > 0 && a[0].equalsIgnoreCase("all"));
            default -> {}
        }
        return true;
    }

    private void sell(Player p, PlayerData d, boolean all) {
        double mult = d.sellMult(), total = 0;
        if (!all) {
            ItemStack it = p.getInventory().getItemInMainHand();
            if (it.getType().isAir() || Items.type(it) != null || !Prices.sellable(it.getType())) { msg(p, "&cCan't sell that."); return; }
            total = Prices.sell(it.getType(), mult) * it.getAmount();
            p.getInventory().setItemInMainHand(null);
        } else {
            ItemStack[] cont = p.getInventory().getStorageContents();
            for (int i = 0; i < cont.length; i++) {
                ItemStack it = cont[i];
                if (it == null || it.getType().isAir() || Items.type(it) != null || !Prices.sellable(it.getType())) continue;
                total += Prices.sell(it.getType(), mult) * it.getAmount();
                p.getInventory().setItem(i, null);
            }
        }
        if (total <= 0) { msg(p, "&cNothing to sell."); return; }
        d.money += total;
        msg(p, "&aSold for $" + fmt(total) + (mult > 1 ? " &7(booster x" + mult + ")" : ""));
    }

    private void baltop(Player p) {
        Map<String, Double> tot = new HashMap<>();
        for (Faction f : pl.factions.values()) {
            double s = 0; for (UUID u : f.members) s += pl.pd(u).money;
            tot.put(f.name, s);
        }
        List<Map.Entry<String, Double>> l = new ArrayList<>(tot.entrySet());
        l.sort((x, y) -> Double.compare(y.getValue(), x.getValue()));
        msg(p, "&6&lEconomy Leaderboard &7(by faction)");
        if (l.isEmpty()) msg(p, "&7No factions yet.");
        for (int i = 0; i < Math.min(10, l.size()); i++)
            msg(p, "&e#" + (i + 1) + " &f" + l.get(i).getKey() + " &7- &a$" + fmt(l.get(i).getValue()));
    }

    // ---------------- factions ----------------
    private Faction mine(Player p) { return pl.factionOf(p.getUniqueId()); }

    private void faction(Player p, PlayerData d, String[] a) {
        if (a.length == 0) {
            msg(p, "&6/f create <name> [desc] | desc <text> | disband | invite <player> | join <name> | leave | kick <player>");
            msg(p, "&6/f claim | unclaim | unclaimall | ally <name> | neutral <name> | info [name] | list | power");
            if (p.hasPermission("conf.admin")) msg(p, "&c/f warzone [claim|unclaim] [radius] | /f safezone [claim|unclaim] [radius]");
            return;
        }
        String sub = a[0].toLowerCase();
        Faction f = mine(p);
        switch (sub) {
            case "create" -> {
                if (f != null) { msg(p, "&cYou're already in a faction."); return; }
                if (a.length < 2 || !a[1].matches("[A-Za-z0-9]{3,16}")) { msg(p, "&cUsage: /f create <name(3-16 letters/numbers)> [description]"); return; }
                String key = a[1].toLowerCase();
                if (pl.factions.containsKey(key) || key.equals("warzone") || key.equals("safezone")) { msg(p, "&cThat name is taken."); return; }
                Faction nf = new Faction(a[1], p.getUniqueId());
                if (a.length > 2) nf.description = String.join(" ", Arrays.copyOfRange(a, 2, a.length));
                pl.factions.put(key, nf); d.faction = key;
                Bukkit.broadcast(c("&e" + p.getName() + " &7created the faction &6" + nf.name + "&7!"));
            }
            case "desc" -> {
                if (f == null || !f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders only."); return; }
                if (a.length < 2) { msg(p, "&cUsage: /f desc <text>"); return; }
                f.description = String.join(" ", Arrays.copyOfRange(a, 1, a.length));
                msg(p, "&aDescription updated.");
            }
            case "disband" -> {
                if (f == null || !f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders only."); return; }
                disband(f);
                Bukkit.broadcast(c("&6" + f.name + " &7was disbanded."));
            }
            case "invite" -> {
                if (f == null || !f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders only."); return; }
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : null;
                if (t == null) { msg(p, "&cPlayer not online."); return; }
                invites.computeIfAbsent(t.getUniqueId(), k -> new HashSet<>()).add(f.key());
                msg(p, "&aInvited " + t.getName() + "."); msg(t, "&6" + f.name + " &7invited you. Use &f/f join " + f.name);
            }
            case "join" -> {
                if (f != null) { msg(p, "&cLeave your faction first."); return; }
                Faction t = a.length > 1 ? pl.factions.get(a[1].toLowerCase()) : null;
                if (t == null || !invites.getOrDefault(p.getUniqueId(), Set.of()).contains(t.key())) { msg(p, "&cNo invite from that faction."); return; }
                t.members.add(p.getUniqueId()); d.faction = t.key(); invites.remove(p.getUniqueId());
                msg(p, "&aJoined " + t.name + "!");
            }
            case "leave" -> {
                if (f == null) { msg(p, "&cYou have no faction."); return; }
                if (f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders must /f disband."); return; }
                f.members.remove(p.getUniqueId()); d.faction = null; msg(p, "&aYou left " + f.name + ".");
            }
            case "kick" -> {
                if (f == null || !f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders only."); return; }
                UUID target = null;
                if (a.length > 1) for (UUID u : f.members) if (pl.pd(u).name.equalsIgnoreCase(a[1])) target = u;
                if (target == null || target.equals(p.getUniqueId())) { msg(p, "&cInvalid member."); return; }
                f.members.remove(target); pl.pd(target).faction = null; msg(p, "&aKicked " + a[1] + ".");
            }
            case "claim" -> {
                if (f == null) { msg(p, "&cYou have no faction."); return; }
                if (!f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders only."); return; }
                String key = pl.ck(p.getLocation());
                if (pl.claims.containsKey(key)) { msg(p, "&cThis chunk is already claimed."); return; }
                if (f.chunks.size() + 1 > pl.maxClaims(f)) { msg(p, "&cNot enough power. Claims: " + f.chunks.size() + "/" + pl.maxClaims(f)); return; }
                f.chunks.add(key); pl.claims.put(key, f.key());
                msg(p, "&aClaimed. (" + f.chunks.size() + "/" + pl.maxClaims(f) + ")");
            }
            case "unclaim" -> {
                String key = pl.ck(p.getLocation()); String o = pl.claims.get(key);
                if (o == null) { msg(p, "&cNot claimed."); return; }
                boolean admin = p.hasPermission("conf.admin");
                if (o.startsWith("@")) { if (!admin) { msg(p, "&cAdmins only."); return; } pl.claims.remove(key); msg(p, "&aZone removed."); return; }
                Faction of = pl.factions.get(o);
                if (of != f && !admin) { msg(p, "&cNot your land."); return; }
                if (of == f && !f.leader.equals(p.getUniqueId()) && !admin) { msg(p, "&cLeaders only."); return; }
                if (of != null) of.chunks.remove(key);
                pl.claims.remove(key); msg(p, "&aUnclaimed.");
            }
            case "unclaimall" -> {
                if (f == null || !f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders only."); return; }
                for (String k : f.chunks) pl.claims.remove(k);
                f.chunks.clear(); msg(p, "&aAll land unclaimed.");
            }
            case "ally" -> {
                if (f == null || !f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders only."); return; }
                Faction t = a.length > 1 ? pl.factions.get(a[1].toLowerCase()) : null;
                if (t == null || t == f) { msg(p, "&cUnknown faction."); return; }
                if (f.allies.contains(t.key())) { msg(p, "&cAlready allied."); return; }
                if (allyReqs.getOrDefault(f.key(), Set.of()).contains(t.key())) {
                    f.allies.add(t.key()); t.allies.add(f.key()); allyReqs.get(f.key()).remove(t.key());
                    Bukkit.broadcast(c("&6" + f.name + " &7and &6" + t.name + " &7are now allies!"));
                } else {
                    allyReqs.computeIfAbsent(t.key(), k -> new HashSet<>()).add(f.key());
                    msg(p, "&aAlliance request sent.");
                    Player tl = Bukkit.getPlayer(t.leader);
                    if (tl != null) msg(tl, "&6" + f.name + " &7wants an alliance. Use &f/f ally " + f.name);
                }
            }
            case "neutral" -> {
                if (f == null || !f.leader.equals(p.getUniqueId())) { msg(p, "&cLeaders only."); return; }
                Faction t = a.length > 1 ? pl.factions.get(a[1].toLowerCase()) : null;
                if (t == null) { msg(p, "&cUnknown faction."); return; }
                f.allies.remove(t.key()); t.allies.remove(f.key()); msg(p, "&aAlliance ended.");
            }
            case "info", "show" -> {
                Faction t = a.length > 1 ? pl.factions.get(a[1].toLowerCase()) : f;
                if (t == null) { msg(p, "&cFaction not found."); return; }
                msg(p, "&6&l" + t.name + " &7- " + t.description);
                msg(p, "&eLeader: &f" + pl.pd(t.leader).name + " &eMembers: &f" + t.members.size());
                msg(p, "&ePower: &f" + String.format("%.1f", pl.factionPower(t)) + " &eClaims: &f" + t.chunks.size() + "/" + pl.maxClaims(t)
                        + (pl.overclaimed(t) ? " &c(RAIDABLE)" : ""));
                msg(p, "&eAllies: &f" + (t.allies.isEmpty() ? "none" : String.join(", ", t.allies)));
            }
            case "list" -> {
                List<Faction> l = new ArrayList<>(pl.factions.values());
                l.sort((x, y) -> Double.compare(pl.factionPower(y), pl.factionPower(x)));
                msg(p, "&6Factions:");
                for (int i = 0; i < Math.min(15, l.size()); i++)
                    msg(p, "&e" + (i + 1) + ". &f" + l.get(i).name + " &7power " + String.format("%.1f", pl.factionPower(l.get(i))));
            }
            case "power" -> {
                msg(p, "&ePower: &f" + String.format("%.2f", d.power) + " &7(+" + pl.getConfig().getDouble("power-regen-per-minute", 0.1) + "/min online, no cap)");
                if (f != null) msg(p, "&eFaction power: &f" + String.format("%.2f", pl.factionPower(f)));
            }
            case "warzone", "safezone" -> {
                if (!p.hasPermission("conf.admin")) { msg(p, "&cAdmins only."); return; }
                String zone = sub.equals("warzone") ? "@WARZONE" : "@SAFEZONE";
                boolean un = a.length > 1 && a[1].equalsIgnoreCase("unclaim");
                int r = 0;
                if (a.length > 2) try { r = Math.max(0, Math.min(20, Integer.parseInt(a[2]))); } catch (Exception ignored) {}
                String w = p.getWorld().getName();
                int cx = p.getLocation().getBlockX() >> 4, cz = p.getLocation().getBlockZ() >> 4, n = 0;
                for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
                    String key = w + ";" + (cx + x) + ";" + (cz + z);
                    String old = pl.claims.get(key);
                    if (un) { if (zone.equals(old)) { pl.claims.remove(key); n++; } }
                    else {
                        if (old != null && !old.startsWith("@")) { Faction of = pl.factions.get(old); if (of != null) of.chunks.remove(key); }
                        pl.claims.put(key, zone); n++;
                    }
                }
                msg(p, "&a" + (un ? "Removed " : "Set ") + n + " chunk(s) " + (un ? "from " : "as ") + sub + ".");
            }
            default -> msg(p, "&cUnknown subcommand. Use /f");
        }
    }

    private void disband(Faction f) {
        for (UUID u : f.members) pl.pd(u).faction = null;
        for (String k : f.chunks) pl.claims.remove(k);
        for (Faction o : pl.factions.values()) o.allies.remove(f.key());
        pl.factions.remove(f.key());
    }
}
