package com.confactions;

import java.util.*;

public class Faction {
    public String name, description = "No description set.";
    public UUID leader;
    public final Set<UUID> members = new LinkedHashSet<>();
    public final Set<String> allies = new HashSet<>();
    public final Set<String> chunks = new HashSet<>();

    public Faction(String name, UUID leader) { this.name = name; this.leader = leader; members.add(leader); }
    public String key() { return name.toLowerCase(); }
}
