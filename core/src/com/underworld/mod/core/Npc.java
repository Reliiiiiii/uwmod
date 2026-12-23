package com.underworld.mod.core;

import com.underworld.mod.core.Types.*;
import java.util.*;

public final class Npc {
    public static final int MAX_MEMORIES = 20;

    public record Memory(String kind, int importance, long minute, long expires) {}

    public int id, age, home, work;
    public String name;
    public Job job;
    public final EnumSet<Trait> traits = EnumSet.noneOf(Trait.class);
    public Pizza favourite;

    // All needs are 0..100. hunger and stress are bad when high; the rest are good when high.
    public double hunger = 30, energy = 90, social = 70, comfort = 70, happiness = 60, stress = 20;
    public int money = 80, loyalty, visits;
    public Mood mood = Mood.NEUTRAL;
    public long moodUntil, lastMeal = -10000;
    public Activity activity = Activity.SLEEP;
    public final List<Memory> memories = new ArrayList<>();
    public final Deque<String> recentLines = new ArrayDeque<>();

    // Movement along the navigation graph.
    public int node, destination, scheduleOffset;
    public List<Integer> path = new ArrayList<>();
    public double edgeProgress;

    public boolean has(Trait t) { return traits.contains(t); }

    public int patienceMinutes() {
        return has(Trait.IMPATIENT) ? 25 : has(Trait.PATIENT) ? 70 : 45;
    }

    /** Emotions only change through events, and fade after a while. */
    public void feel(Mood m, long now, int minutes) { mood = m; moodUntil = now + minutes; }

    public void remember(String kind, int importance, long now, int days) {
        memories.add(new Memory(kind, importance, now, now + days * 1440L));
        while (memories.size() > MAX_MEMORIES) {
            memories.remove(memories.stream()
                .min(Comparator.<Memory>comparingInt(Memory::importance).thenComparingLong(Memory::minute)).get());
        }
    }

    public boolean remembers(String kind) { return memories.stream().anyMatch(m -> m.kind().equals(kind)); }

    public void tickNeeds(long now) {
        hunger = clamp(hunger + 0.10);
        boolean asleep = activity == Activity.SLEEP && node == destination;
        energy = clamp(energy + (asleep ? 0.22 : -0.08));
        social = clamp(social - (has(Trait.EXTROVERTED) ? 0.09 : has(Trait.INTROVERTED) ? 0.03 : 0.06));
        comfort = clamp(comfort + (activity == Activity.HOME || asleep ? 0.2 : -0.04));
        stress = clamp(stress + (activity == Activity.WORK ? 0.05 : -0.08) + (hunger > 80 ? 0.05 : 0));
        double target = 100 - (hunger * 0.25 + stress * 0.35 + (100 - energy) * 0.2 + (100 - social) * 0.2);
        happiness = clamp(happiness + (target - happiness) * 0.005);
        memories.removeIf(m -> m.expires() <= now);
        if (now >= moodUntil) mood = energy < 25 ? Mood.TIRED : happiness > 75 ? Mood.HAPPY : Mood.NEUTRAL;
    }

    static double clamp(double v) { return Math.max(0, Math.min(100, v)); }
}
