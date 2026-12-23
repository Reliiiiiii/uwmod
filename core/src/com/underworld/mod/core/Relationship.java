package com.underworld.mod.core;

public final class Relationship {
    public double familiarity, trust, affection, respect, conflict;

    public enum Level { STRANGER, ACQUAINTANCE, FRIEND, CLOSE_FRIEND, BEST_FRIEND, RIVAL }

    public void interact(double quality) {
        familiarity = Npc.clamp(familiarity + 2);
        affection = Npc.clamp(affection + quality * 2);
        trust = Npc.clamp(trust + quality);
        respect = Npc.clamp(respect + quality * 0.5);
        conflict = Npc.clamp(conflict + (quality < 0 ? -quality * 5 : -0.5));
    }

    public Level level() {
        if (conflict > 30) return Level.RIVAL;
        double bond = (affection + trust) / 2;
        if (familiarity >= 60 && bond >= 55) return Level.BEST_FRIEND;
        if (familiarity >= 40 && bond >= 35) return Level.CLOSE_FRIEND;
        if (familiarity >= 20 && bond >= 15) return Level.FRIEND;
        return familiarity >= 6 ? Level.ACQUAINTANCE : Level.STRANGER;
    }
}
