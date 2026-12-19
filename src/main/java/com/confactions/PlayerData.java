package com.confactions;

import java.util.*;

public class PlayerData {
    public final UUID id;
    public String name = "";
    public double money, power;
    public long shards = 0;
    public double shardProgress = 0, shardBoostMult = 1, sellBoostMult = 1;
    public long shardBoostUntil = 0, sellBoostUntil = 0;
    public String faction = null;
    public final Map<String, Integer> spawners = new LinkedHashMap<>();
    public final Map<String, Long> stored = new LinkedHashMap<>();

    public PlayerData(UUID id, double money, double power) { this.id = id; this.money = money; this.power = power; }

    public double sellMult() {
        return System.currentTimeMillis() < sellBoostUntil ? sellBoostMult : 1.0;
    }
}
