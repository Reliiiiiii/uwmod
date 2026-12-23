package com.underworld.mod.core;

import com.underworld.mod.core.CityPlan.Kind;
import com.underworld.mod.core.Types.*;
import java.util.*;

/** Contact, a three-part story and witness-based police suspicion. */
public final class Underground {
    public record Mission(String title, String briefing, Kind destination, int reward, int risk) {}
    public record Sighting(long reportAt, int witness) {}

    public static final List<Mission> STORY = List.of(
        new Mission("Extra Toppings", "Vic: 'This box goes to the warehouse. Don't open it.'", Kind.WAREHOUSE, 120, 20),
        new Mission("Night Delivery", "Vic: 'Someone at the bar is waiting. Be discreet.'", Kind.BAR, 200, 30),
        new Mission("Under Their Noses", "Vic: 'Drop it in the park by the offices.'", Kind.PARK, 350, 40));

    public int contact, stage;
    public boolean active;
    public double suspicion;
    public final List<Sighting> pending = new ArrayList<>();

    /** The contact keeps their own hours and only deals late at night at the hideout. */
    public boolean contactAvailable(Simulation s) {
        int m = s.minuteOfDay();
        return m >= 1320 || m < 120;
    }

    public String accept(Simulation s, int playerLot) {
        if (stage >= STORY.size()) return "Vic has nothing more for you.";
        if (active) return "You already have a job.";
        if (!contactAvailable(s) || playerLot != s.city.first(Kind.HIDEOUT).id())
            return "Vic is only at the hideout between 22:00 and 02:00.";
        active = true;
        return STORY.get(stage).briefing();
    }

    public String deliver(Simulation s, int playerLot) {
        if (!active) return "You have nothing to deliver.";
        Mission m = STORY.get(stage);
        if (playerLot < 0 || s.city.lots.get(playerLot).kind() != m.destination()) return "This isn't the drop.";
        active = false;
        stage++;
        s.shop.cash += m.reward();
        // Police only learn of it if somebody is actually there to see.
        int door = s.door(playerLot);
        for (Npc n : s.npcs) {
            if (n.node != door || n.activity == Activity.SLEEP || n.id == contact) continue;
            double p = n.has(Trait.SUSPICIOUS) ? 0.9 : n.has(Trait.TRUSTING) ? 0.2 : 0.5;
            if (n.job == Job.POLICE) p = 1;
            if (s.relation(Simulation.PLAYER, n.id).level().ordinal() >= Relationship.Level.FRIEND.ordinal()
                && n.job != Job.POLICE) p *= 0.3;
            if (s.rng.chance(p)) {
                n.remember("saw_delivery", 8, s.minute, 5);
                pending.add(new Sighting(s.minute + (n.job == Job.POLICE ? 0 : 60), n.id));
            }
        }
        return m.title() + " complete. +" + m.reward();
    }

    void investigate(Simulation s) {
        for (Iterator<Sighting> it = pending.iterator(); it.hasNext(); ) {
            if (it.next().reportAt() > s.minute) continue;
            suspicion = Npc.clamp(suspicion + STORY.get(Math.max(0, stage - 1)).risk());
            it.remove();
        }
        if (suspicion >= 75) { // inspection: a fine, a reputation hit, and the file is closed for now
            s.shop.cash -= 250;
            s.shop.reputation = Npc.clamp(s.shop.reputation - 15);
            suspicion = 30;
        }
    }
}
