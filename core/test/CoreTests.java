import com.underworld.mod.core.*;
import com.underworld.mod.core.CityPlan.Kind;
import com.underworld.mod.core.Types.*;
import java.util.*;

public class CoreTests {
    static int failed, passed;
    static void check(boolean ok, String what) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS " : "FAIL ") + what);
    }
    static void run(Simulation s, int minutes) { for (int i = 0; i < minutes; i++) s.step(); }

    public static void main(String[] args) {
        CityPlan c = new CityPlan();
        check(c.lots.stream().allMatch(l -> l.door() == c.lots.get(0).door()
            || !c.path(c.lots.get(0).door(), l.door(), Set.of()).isEmpty()), "every door is reachable");

        check(Job.NIGHT.activityAt(30, 0) != Activity.SLEEP && Job.OFFICE.activityAt(30, 0) == Activity.SLEEP,
            "night workers are up after midnight, office workers are not");

        Simulation s = Simulation.create(7, 30);
        Set<Integer> reachedWork = new HashSet<>();
        for (int i = 0; i < 1440 * 2; i++) {
            s.step();
            for (Npc n : s.npcs)
                if (n.activity == Activity.WORK && n.node == s.door(n.work)) reachedWork.add(n.id);
        }
        long workers = s.npcs.stream().filter(n -> n.job.workStart >= 0).count();
        check(reachedWork.size() == workers, "all " + workers + " workers reach work (" + reachedWork.size() + ")");
        check(s.npcs.stream().allMatch(n -> n.memories.size() <= Npc.MAX_MEMORIES), "memories stay capped");

        // A week with staff: customers come, are served, and the reports add up.
        Simulation b = Simulation.create(11, 30);
        check(b.hire(1) && b.hire(2), "hiring works");
        check(!b.hire(1), "cannot hire the same person twice");
        for (int day = 0; day < 7; day++) {
            for (Pizza p : Pizza.values()) b.shop.restock(p, 8);
            run(b, 1440);
        }
        int served = b.shop.reports.stream().mapToInt(Shop.Report::served).sum();
        check(served > 0, "customers are served over a week (" + served + ")");
        check(b.shop.reports.stream().allMatch(r -> r.profit() == r.sales() - r.ingredientCost() - r.wages()),
            "report profit matches its parts");
        check(b.npcs.stream().anyMatch(n -> n.visits > 1), "some residents become repeat customers");
        for (Shop.Report r : b.shop.reports) System.out.println("     " + r);

        b.shop.cleanliness = 40;
        b.clean(100);
        check(b.shop.cleanliness == 100, "cleaning restores the shop, capped at 100");

        // Determinism across save/load.
        Simulation copy = SaveCodec.load(SaveCodec.save(b));
        check(Arrays.equals(SaveCodec.save(b), SaveCodec.save(copy)), "save/load round trip");
        run(b, 3000);
        run(copy, 3000);
        check(Arrays.equals(SaveCodec.save(b), SaveCodec.save(copy)), "reloaded world evolves identically");

        check(!b.giveRaise(30) && b.giveRaise(1), "raises only go to employees");
        byte[] whole = SaveCodec.save(b);
        boolean rejected = false;
        try { SaveCodec.load(Arrays.copyOf(whole, whole.length / 2)); }
        catch (RuntimeException e) { rejected = true; }
        check(rejected, "a truncated save is rejected, not half loaded");

        // Blocked street: walkers take another way.
        List<Integer> route = c.path(0, c.first(Kind.WAREHOUSE).door(), Set.of());
        Set<Long> blocked = Set.of(CityPlan.edgeKey(0, route.get(0)));
        List<Integer> other = c.path(0, c.first(Kind.WAREHOUSE).door(), blocked);
        check(!other.isEmpty() && !other.get(0).equals(route.get(0)), "reroutes around a blocked street");

        // Police know nothing unless somebody saw.
        Simulation q = Simulation.create(3, 30);
        int warehouse = q.city.first(Kind.WAREHOUSE).id();
        q.underground.active = true;
        for (Npc n : q.npcs) n.node = 0;
        q.underground.deliver(q, warehouse);
        run(q, 90);
        check(q.underground.suspicion == 0, "unwitnessed delivery raises no suspicion");
        q.underground.active = true;
        Npc officer = q.npcs.stream().filter(n -> n.job == Job.POLICE).findFirst().orElseThrow();
        officer.node = q.door(q.city.first(Kind.BAR).id());
        officer.activity = Activity.WORK;
        q.underground.deliver(q, q.city.first(Kind.BAR).id());
        run(q, 30);
        check(q.underground.suspicion > 0, "officer witness raises suspicion");

        Npc n = q.npc(1);
        String a = q.talk(1), d = q.talk(1);
        check(!a.equals(d), "dialogue does not repeat back to back: " + n.name);

        long t = System.nanoTime();
        Simulation big = Simulation.create(5, 200);
        run(big, 1440);
        System.out.printf("     200 NPCs, one day: %.0f ms%n", (System.nanoTime() - t) / 1e6);

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}
