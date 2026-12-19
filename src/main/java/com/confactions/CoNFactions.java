package com.confactions;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.*;

public class CoNFactions extends JavaPlugin {
    public static CoNFactions I;
    public final Map<UUID, PlayerData> players = new HashMap<>();
    public final Map<String, Faction> factions = new LinkedHashMap<>();
    /** chunkKey -> faction key, or "@WARZONE" / "@SAFEZONE" */
    public final Map<String, String> claims = new HashMap<>();

    public static Component c(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s).decoration(TextDecoration.ITALIC, false);
    }

    public static String fmt(double v) {
        if (v >= 1e9) return String.format("%.2fB", v / 1e9);
        if (v >= 1e6) return String.format("%.2fM", v / 1e6);
        if (v >= 1e3) return String.format("%.2fK", v / 1e3);
        return String.format("%.2f", v);
    }

    @Override public void onEnable() {
        I = this;
        saveDefaultConfig();
        Prices.init(this);
        load();
        Bukkit.getPluginManager().registerEvents(new Events(this), this);
        Cmds cm = new Cmds(this);
        for (String s : List.of("f", "shop", "sell", "bal", "baltop", "pay", "shards", "shardshop", "spawners"))
            Objects.requireNonNull(getCommand(s)).setExecutor(cm);
        Bukkit.getScheduler().runTaskTimer(this, this::minuteTick, 1200L, 1200L);
        Bukkit.getScheduler().runTaskTimer(this, this::spawnerTick, 400L, 400L);
        Bukkit.getScheduler().runTaskTimer(this, this::save, 6000L, 6000L);
    }

    @Override public void onDisable() { save(); }

    // ---------- helpers ----------
    public PlayerData pd(UUID id) {
        return players.computeIfAbsent(id, k -> new PlayerData(k, getConfig().getDouble("start-money", 1000), getConfig().getDouble("start-power", 5.0)));
    }
    public PlayerData pd(Player p) { PlayerData d = pd(p.getUniqueId()); d.name = p.getName(); return d; }
    public Faction factionOf(UUID id) { PlayerData d = players.get(id); return d == null || d.faction == null ? null : factions.get(d.faction); }
    public double factionPower(Faction f) { double s = 0; for (UUID u : f.members) s += pd(u).power; return s; }
    public int maxClaims(Faction f) { return (int) Math.floor(factionPower(f) / getConfig().getDouble("power-per-claim", 1.0)); }
    public boolean overclaimed(Faction f) { return f.chunks.size() > maxClaims(f); }
    public String ck(Location l) { return l.getWorld().getName() + ";" + (l.getBlockX() >> 4) + ";" + (l.getBlockZ() >> 4); }
    public boolean allied(Faction a, Faction b) { return a != null && b != null && a.allies.contains(b.key()); }

    // ---------- ticks ----------
    private void minuteTick() {
        double need = getConfig().getDouble("minutes-per-shard", 10);
        double regen = getConfig().getDouble("power-regen-per-minute", 0.1);
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = pd(p);
            d.power += regen; // no cap: power grows infinitely
            d.shardProgress += System.currentTimeMillis() < d.shardBoostUntil ? d.shardBoostMult : 1.0;
            while (d.shardProgress >= need) {
                d.shardProgress -= need; d.shards++;
                p.sendActionBar(c("&b+1 shard"));
            }
        }
    }

    private void spawnerTick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = pd(p);
            for (var e : d.spawners.entrySet()) {
                Items.SDef def = Items.SPAWNERS.get(e.getKey());
                if (def == null) continue;
                d.stored.merge(e.getKey(), (long) e.getValue() * def.yield(), (a, b) -> Math.min(a + b, 5_000_000L));
            }
        }
    }

    // ---------- persistence ----------
    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (PlayerData d : players.values()) {
            String b = "players." + d.id + ".";
            y.set(b + "name", d.name); y.set(b + "money", d.money); y.set(b + "shards", d.shards);
            y.set(b + "power", d.power); y.set(b + "shardProgress", d.shardProgress);
            y.set(b + "shardBoostUntil", d.shardBoostUntil); y.set(b + "shardBoostMult", d.shardBoostMult);
            y.set(b + "sellBoostUntil", d.sellBoostUntil); y.set(b + "sellBoostMult", d.sellBoostMult);
            y.set(b + "faction", d.faction);
            d.spawners.forEach((k, v) -> y.set(b + "spawners." + k, v));
            d.stored.forEach((k, v) -> y.set(b + "stored." + k, v));
        }
        for (Faction f : factions.values()) {
            String b = "factions." + f.key() + ".";
            y.set(b + "name", f.name); y.set(b + "desc", f.description); y.set(b + "leader", f.leader.toString());
            y.set(b + "members", f.members.stream().map(UUID::toString).toList());
            y.set(b + "allies", new ArrayList<>(f.allies));
            y.set(b + "chunks", new ArrayList<>(f.chunks));
        }
        y.set("war", claims.entrySet().stream().filter(e -> e.getValue().equals("@WARZONE")).map(Map.Entry::getKey).toList());
        y.set("safe", claims.entrySet().stream().filter(e -> e.getValue().equals("@SAFEZONE")).map(Map.Entry::getKey).toList());
        try { getDataFolder().mkdirs(); y.save(new File(getDataFolder(), "data.yml")); }
        catch (Exception ex) { getLogger().warning("Save failed: " + ex.getMessage()); }
    }

    private void load() {
        File file = new File(getDataFolder(), "data.yml");
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection ps = y.getConfigurationSection("players");
        if (ps != null) for (String k : ps.getKeys(false)) {
            ConfigurationSection s = ps.getConfigurationSection(k);
            PlayerData d = new PlayerData(UUID.fromString(k), s.getDouble("money"), s.getDouble("power", 5));
            d.name = s.getString("name", ""); d.shards = s.getLong("shards");
            d.shardProgress = s.getDouble("shardProgress");
            d.shardBoostUntil = s.getLong("shardBoostUntil"); d.shardBoostMult = s.getDouble("shardBoostMult", 1);
            d.sellBoostUntil = s.getLong("sellBoostUntil"); d.sellBoostMult = s.getDouble("sellBoostMult", 1);
            d.faction = s.getString("faction");
            ConfigurationSection sp = s.getConfigurationSection("spawners");
            if (sp != null) for (String t : sp.getKeys(false)) d.spawners.put(t, sp.getInt(t));
            ConfigurationSection st = s.getConfigurationSection("stored");
            if (st != null) for (String t : st.getKeys(false)) d.stored.put(t, st.getLong(t));
            players.put(d.id, d);
        }
        ConfigurationSection fs = y.getConfigurationSection("factions");
        if (fs != null) for (String k : fs.getKeys(false)) {
            ConfigurationSection s = fs.getConfigurationSection(k);
            Faction f = new Faction(s.getString("name"), UUID.fromString(s.getString("leader")));
            f.description = s.getString("desc", f.description);
            f.members.clear();
            for (String m : s.getStringList("members")) f.members.add(UUID.fromString(m));
            f.allies.addAll(s.getStringList("allies"));
            f.chunks.addAll(s.getStringList("chunks"));
            factions.put(f.key(), f);
            for (String ch : f.chunks) claims.put(ch, f.key());
        }
        for (String ch : y.getStringList("war")) claims.put(ch, "@WARZONE");
        for (String ch : y.getStringList("safe")) claims.put(ch, "@SAFEZONE");
    }
}
