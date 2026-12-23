package com.underworld.mod.core;

import com.underworld.mod.core.Types.*;
import java.util.*;

/** Contextual lines. The most specific matching pool wins; recent lines are not repeated. */
public final class Dialogue {
    private Dialogue() {}

    public static String greet(Npc n, Relationship rel, int minuteOfDay, Rng rng) {
        List<String> pool;
        if (rel.level() == Relationship.Level.RIVAL) pool = List.of(
            "You again. Make it quick.", "I've got nothing to say to you.", "Keep walking.");
        else if (n.remembers("walkout")) pool = List.of(
            "Last time I waited way too long for my order.", "Is the kitchen any faster today?",
            "I nearly went somewhere else.");
        else if (n.remembers("great_meal")) pool = List.of(
            "Good to see you! That " + n.favourite.name().toLowerCase(Locale.ROOT) + " was excellent.",
            "I keep thinking about that pizza.", "Hey! I'll probably have my usual.");
        else if (n.mood == Mood.TIRED) pool = List.of(
            "Long day. I'm running on empty.", "I need my bed.", "Sorry, I'm half asleep.");
        else if (n.has(Trait.SHY)) pool = List.of("Oh... hi.", "Um, hello.", "*nods*");
        else if (minuteOfDay < 660) pool = List.of(
            "Morning! Heading to work?", "Morning. Coffee first.", "Early start for you too?");
        else if (minuteOfDay >= 1260) pool = List.of(
            "Out late, aren't you?", "Quiet streets tonight.", "I should be home by now.");
        else if (rel.level().ordinal() >= Relationship.Level.FRIEND.ordinal()) pool = List.of(
            "There you are! How's business?", "Busy day today, huh?", "Good to see a friendly face.");
        else pool = List.of("Hello.", "Afternoon.", "Can I help you?", "Nice day for it.");

        List<String> fresh = pool.stream().filter(l -> !n.recentLines.contains(l)).toList();
        List<String> from = fresh.isEmpty() ? pool : fresh;
        String line = from.get(rng.nextInt(from.size()));
        n.recentLines.addLast(line);
        while (n.recentLines.size() > 2) n.recentLines.removeFirst();
        return line;
    }
}
