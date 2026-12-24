package com.underworld.mod.core;

import com.underworld.mod.core.CityPlan.Kind;
import com.underworld.mod.core.CityPlan.Lot;
import com.underworld.mod.core.Types.*;
import java.util.*;

/** The city. One step() is one in-game minute. Contains no Minecraft code. */
public final class Simulation {
    public static final int PLAYER = 0;
    /** Blocks walked per in-game minute (an in-game minute is well under a real second). */
    static final double WALK_SPEED = 4.0;

    public final CityPlan city = new CityPlan();
    public final List<Npc> npcs = new ArrayList<>();
    public final Shop shop = new Shop();
    public final Underground underground = new Underground();
    final Map<Long, Relationship> relations = new TreeMap<>();
    public final Set<Long> blockedEdges = new HashSet<>(); // runtime only
    public Rng rng;
    public long minute = 360;

    Simulation(long seed) { rng = new Rng(seed); }

    public static Simulation create(long seed, int population) {
        Simulation s = new Simulation(seed);
        String[] names = {"Daniel", "Marcus", "Priya", "Elena", "Tomas", "Yuki", "Amara", "Leo", "Nadia", "Oscar",
            "Ines", "Ravi", "Mira", "Felix", "Sana", "Jonah", "Dewi", "Hugo", "Lena", "Bima"};
        String[] surnames = {"Ward", "Okafor", "Santos", "Novak", "Hale", "Kim", "Moreau", "Reyes"};
        Job[] jobs = {Job.OFFICE, Job.WAREHOUSE, Job.SHOPKEEPER, Job.STUDENT, Job.OFFICE, Job.RESTAURANT,
            Job.POLICE, Job.UNEMPLOYED, Job.RETIRED, Job.NIGHT};
        List<Lot> homes = new ArrayList<>(s.city.ofKind(Kind.APARTMENT));
        homes.addAll(s.city.ofKind(Kind.HOUSE));
        for (int i = 0; i < population; i++) {
            Npc n = new Npc();
            n.id = i + 1;
            n.name = names[i % names.length] + " " + surnames[(i + i / names.length) % surnames.length];
            n.job = jobs[i % jobs.length];
            n.age = n.job == Job.STUDENT ? 18 + s.rng.nextInt(6) : n.job == Job.RETIRED ? 65 + s.rng.nextInt(15)
                : 23 + s.rng.nextInt(35);
            Trait[] all = Trait.values();
            while (n.traits.size() < 3) {
                Trait t = all[s.rng.nextInt(all.length)];
                // Traits are declared in opposite pairs; never give both.
                if (!n.has(all[t.ordinal() ^ 1])) n.traits.add(t);
            }
            n.favourite = Pizza.values()[s.rng.nextInt(Pizza.values().length)];
            n.home = homes.get(i % homes.size()).id();
            n.work = s.workplaceFor(n.job, n.home, i);
            n.scheduleOffset = s.rng.nextInt(41) - 20;
            n.node = n.destination = s.door(n.home);
            n.money = 40 + s.rng.nextInt(120);
            n.hunger = 20 + s.rng.nextInt(40);
            s.npcs.add(n);
        }
        s.underground.contact = 10; // first night worker
        return s;
    }

    private int workplaceFor(Job job, int home, int i) {
        Kind k = switch (job) {
            case OFFICE, STUDENT -> Kind.OFFICE;
            case WAREHOUSE -> Kind.WAREHOUSE;
            case SHOPKEEPER, RESTAURANT -> Kind.SHOP;
            case POLICE -> Kind.POLICE;
            case NIGHT -> Kind.BAR;
            default -> null;
        };
        if (k == null) return home;
        List<Lot> l = city.ofKind(k);
        return l.get(i % l.size()).id();
    }

    public int door(int lot) { return city.lots.get(lot).door(); }
    public Npc npc(int id) { return npcs.get(id - 1); }
    public long day() { return minute / 1440; }
    public int minuteOfDay() { return (int) (minute % 1440); }

    public Relationship relation(int a, int b) {
        return relations.computeIfAbsent(CityPlan.edgeKey(a, b), k -> new Relationship());
    }

    public void step() {
        minute++;
        for (Npc n : npcs) {
            n.tickNeeds(minute);
            decide(n);
            move(n);
        }
        serve();
        if (minute % 15 == 0) socialise();
        if (minute % 30 == 0) underground.investigate(this);
        if (minuteOfDay() == 0) endOfDay();
    }

    private Shop.Order orderOf(int npc) {
        return shop.orders.stream().filter(o -> o.customer == npc).findFirst().orElse(null);
    }

    private void decide(Npc n) {
        if (orderOf(n.id) != null) return; // stays until served or gives up
        Activity planned = n.job.activityAt(minuteOfDay(), n.scheduleOffset);
        Shop.Staff staff = shop.staffFor(n.id);
        if (n.activity == Activity.DINING && planned != Activity.SLEEP && shop.isOpen(minuteOfDay())) {
            if (n.node == n.destination) placeOrder(n);
            return;
        }
        n.activity = planned;
        int lot = switch (planned) {
            case COMMUTE_WORK, WORK -> n.work;
            case BREAK -> n.work;
            case LEISURE -> leisureSpot(n);
            default -> n.home;
        };
        if (staff == null && wantsPizza(n)) {
            n.activity = Activity.DINING;
            lot = city.first(Kind.PIZZA).id();
        } else if ((planned == Activity.BREAK || planned == Activity.HOME) && n.hunger > 55) {
            n.hunger = 10; // packed lunch or home cooking
            n.lastMeal = minute;
        }
        goTo(n, door(lot));
    }

    private int leisureSpot(Npc n) {
        List<Lot> spots = new ArrayList<>(city.ofKind(Kind.PARK));
        if (n.has(Trait.EXTROVERTED)) spots.addAll(city.ofKind(Kind.BAR));
        if (n.has(Trait.INTROVERTED)) return n.home;
        return spots.get((int) Math.floorMod(day() + n.id, spots.size())).id();
    }

    private boolean wantsPizza(Npc n) {
        boolean free = n.activity == Activity.BREAK || n.activity == Activity.LEISURE;
        if (!free || !shop.isOpen(minuteOfDay()) || n.hunger < 50 || minute - n.lastMeal < 240) return false;
        if (!shop.enabled.contains(n.favourite) && shop.enabled.isEmpty()) return false;
        int price = shop.price.getOrDefault(n.favourite, 10);
        if (n.money < price) return false;
        double p = 0.01 + shop.reputation / 4000 + n.loyalty / 2000.0;
        p *= Math.min(1.0, n.favourite.basePrice / (double) price);
        p /= 1 + city.distance(n.node, door(city.first(Kind.PIZZA).id())) / 200;
        if (n.remembers("walkout") || n.remembers("bad_meal")) p *= 0.3;
        return rng.chance(p);
    }

    private void placeOrder(Npc n) {
        Pizza choice = null;
        for (Pizza p : shop.enabled) {
            if (shop.stock.get(p) <= 0 || shop.price.get(p) > n.money) continue;
            if (choice == null || p == n.favourite) choice = p;
        }
        if (choice == null) { // nothing they can buy
            shop.recordWalkout();
            giveUp(n);
            return;
        }
        Shop.Order o = new Shop.Order();
        o.customer = n.id;
        o.pizza = choice;
        o.price = shop.price.get(choice);
        o.cost = choice.cost;
        shop.stock.merge(choice, -1, Integer::sum);
        shop.orders.add(o);
    }

    private void giveUp(Npc n) {
        n.feel(Mood.FRUSTRATED, minute, 180);
        n.remember("walkout", 6, minute, 3);
        n.loyalty = Math.max(0, n.loyalty - 10);
        n.lastMeal = minute;
        n.activity = Activity.LEISURE;
        relation(PLAYER, n.id).interact(-1);
    }

    /** Cooks one order step using every staff member on duty, plus the player if cooking. */
    public void cook(double skill, int effort) {
        for (Shop.Order o : shop.orders) {
            if (o.state != Shop.State.WAITING) continue;
            o.cookProgress += effort;
            if (o.cookProgress >= 100) {
                o.quality = Npc.clamp(50 + skill * 10 + (shop.cleanliness - 70) * 0.5);
                o.state = Shop.State.EATING;
                shop.cleanliness = Math.max(0, shop.cleanliness - 1);
            }
            return;
        }
    }

    public void clean(int amount) {
        shop.cleanliness = Math.min(100, shop.cleanliness + amount);
    }

    public boolean onDuty(Shop.Staff s) {
        Npc n = npc(s.npc);
        return n.activity == Activity.WORK && n.node == n.destination;
    }

    private void serve() {
        for (Shop.Staff s : shop.staff) {
            if (!onDuty(s)) continue;
            Npc n = npc(s.npc);
            double efficiency = (0.5 + n.energy / 200) * (n.has(Trait.HARDWORKING) ? 1.25 : n.has(Trait.LAZY) ? 0.75 : 1)
                * (1 - n.stress / 300);
            if (shop.orders.stream().anyMatch(o -> o.state == Shop.State.WAITING))
                cook(s.skill, (int) Math.round(8 * efficiency));
            else if (minute % 10 == 0) clean(1); // idle staff tidy up
        }
        for (Iterator<Shop.Order> it = shop.orders.iterator(); it.hasNext(); ) {
            Shop.Order o = it.next();
            Npc n = npc(o.customer);
            if (o.state == Shop.State.WAITING) {
                if (++o.waited > n.patienceMinutes()) {
                    shop.recordWalkout();
                    giveUp(n);
                    it.remove();
                }
            } else if (++o.eating >= 20) {
                double sat = Npc.clamp(o.quality - o.waited * 0.5 + shop.decoration * 5
                    + (o.pizza == n.favourite ? 15 : 0) - Math.max(0, o.price - o.pizza.basePrice) * 4);
                shop.recordServed(o, sat, n.visits > 0);
                n.visits++;
                n.money -= o.price;
                n.hunger = 5;
                n.lastMeal = minute;
                n.happiness = Npc.clamp(n.happiness + (sat - 50) * 0.2);
                if (sat >= 70) {
                    n.loyalty += 5;
                    n.remember("great_meal", 7, minute, 7);
                    n.feel(Mood.HAPPY, minute, 240);
                } else if (sat < 40) {
                    n.remember("bad_meal", 6, minute, 5);
                    n.feel(Mood.ANGRY, minute, 180);
                }
                relation(PLAYER, n.id).interact((sat - 55) / 25);
                n.activity = Activity.LEISURE;
                it.remove();
            }
        }
    }

    private void goTo(Npc n, int target) {
        if (n.destination == target && (n.node == target || !n.path.isEmpty())) return;
        n.destination = target;
        // Keep the current edge so a change of plan does not snap the walker backwards.
        int from = n.edgeProgress > 0 && !n.path.isEmpty() ? n.path.get(0) : n.node;
        List<Integer> route = city.path(from, target, blockedEdges);
        if (from != n.node) route.add(0, from);
        n.path = route; // empty when unreachable; retried on the next minute
    }

    private void move(Npc n) {
        double step = WALK_SPEED * (n.energy < 25 ? 0.6 : 1);
        while (step > 0 && !n.path.isEmpty()) {
            int next = n.path.get(0);
            if (blockedEdges.contains(CityPlan.edgeKey(n.node, next))) {
                n.edgeProgress = 0;
                n.path = city.path(n.node, n.destination, blockedEdges); // alternate route
                return;
            }
            double left = city.distance(n.node, next) - n.edgeProgress;
            if (step < left) { n.edgeProgress += step; return; }
            step -= left;
            n.node = next;
            n.edgeProgress = 0;
            n.path.remove(0);
        }
    }

    /** NPCs standing at the same place talk to each other, a pair at a time. */
    private void socialise() {
        Map<Integer, List<Npc>> here = new TreeMap<>();
        for (Npc n : npcs)
            if (n.activity != Activity.SLEEP && n.node == n.destination)
                here.computeIfAbsent(n.node, k -> new ArrayList<>()).add(n);
        for (List<Npc> group : here.values()) {
            if (group.size() < 2) continue;
            int i = rng.nextInt(group.size());
            Npc a = group.get(i), b = group.get((i + 1 + rng.nextInt(group.size() - 1)) % group.size());
            boolean clash = (a.has(Trait.IMPATIENT) && b.stress > 60) || a.mood == Mood.ANGRY;
            relation(a.id, b.id).interact(clash ? -1 : a.has(Trait.FRIENDLY) || b.has(Trait.FRIENDLY) ? 1.5 : 0.8);
            a.social = Npc.clamp(a.social + 15);
            b.social = Npc.clamp(b.social + 15);
        }
    }

    public String talk(int id) {
        Npc n = npc(id);
        Relationship r = relation(PLAYER, id);
        String line = Dialogue.greet(n, r, minuteOfDay(), rng);
        if (!n.remembers("chatted")) { // only the first chat in a while builds the bond
            r.interact(n.has(Trait.SHY) ? 0.5 : 1);
            n.remember("chatted", 2, minute, 1);
        }
        return line;
    }

    public boolean hire(int id) {
        Npc n = npc(id);
        if (shop.staff.size() >= 4 || shop.staffFor(id) != null || id == underground.contact
            || n.job == Job.POLICE) return false;
        Shop.Staff s = new Shop.Staff();
        s.npc = id;
        shop.staff.add(s);
        n.job = Job.RESTAURANT;
        n.work = city.first(Kind.PIZZA).id();
        return true;
    }

    public boolean giveRaise(int id) {
        Shop.Staff s = shop.staffFor(id);
        if (s == null) return false;
        s.wage += 10;
        s.raiseRequested = false;
        s.unhappyDays = 0;
        npc(id).happiness = Npc.clamp(npc(id).happiness + 20);
        return true;
    }

    private void endOfDay() {
        for (Iterator<Shop.Staff> it = shop.staff.iterator(); it.hasNext(); ) {
            Shop.Staff s = it.next();
            Npc n = npc(s.npc);
            boolean unhappy = n.happiness < 40 || n.stress > 70 || shop.cash < 0;
            s.unhappyDays = unhappy ? s.unhappyDays + 1 : 0;
            if (s.unhappyDays >= 2) s.raiseRequested = true;
            if (s.unhappyDays >= 5) { // resigns after conditions stay poor
                n.job = Job.UNEMPLOYED;
                n.work = n.home;
                it.remove();
            }
        }
        shop.closeDay(day() - 1);
        for (Npc n : npcs) if (n.job != Job.UNEMPLOYED) n.money += 25; // daily income
        underground.suspicion = Math.max(0, underground.suspicion - 5);
    }
}
