package com.underworld.mod.core;

import com.underworld.mod.core.Types.Pizza;
import java.util.*;

public final class Shop {
    public static final class Order {
        public int customer, price, cost, waited, cookProgress, eating;
        public Pizza pizza;
        public double quality;
        public State state = State.WAITING;
    }
    public enum State { WAITING, EATING }

    public static final class Staff {
        public int npc, wage = 40, skill = 1, unhappyDays;
        public boolean raiseRequested;
    }

    public record Report(long day, int served, int sales, int ingredientCost, int wages, int profit,
                         double satisfaction, String topPizza, int complaints, int returning) {}

    public String name = "Slice of the Underworld";
    public int cash = 500, cleanliness = 90, decoration = 0;
    public double reputation = 40;
    public final EnumMap<Pizza, Integer> price = new EnumMap<>(Pizza.class);
    public final EnumSet<Pizza> enabled = EnumSet.allOf(Pizza.class);
    /** Ingredient kits in stock; one kit makes one pizza. */
    public final EnumMap<Pizza, Integer> stock = new EnumMap<>(Pizza.class);
    public final List<Order> orders = new ArrayList<>();
    public final List<Staff> staff = new ArrayList<>();
    public final List<Report> reports = new ArrayList<>();

    // Today's recorded figures.
    int served, sales, ingredientCost, complaints, returning;
    double satisfactionSum;
    final EnumMap<Pizza, Integer> sold = new EnumMap<>(Pizza.class);

    public Shop() {
        for (Pizza p : Pizza.values()) { price.put(p, p.basePrice); stock.put(p, 10); }
    }

    public boolean restock(Pizza p, int n) {
        int total = p.cost * n;
        if (n <= 0 || total > cash) return false;
        cash -= total;
        ingredientCost += total;
        stock.merge(p, n, Integer::sum);
        return true;
    }

    public boolean upgradeDecoration() {
        int cost = 200 * (decoration + 1);
        if (decoration >= 3 || cash < cost) return false;
        cash -= cost;
        decoration++;
        return true;
    }

    public boolean isOpen(int minuteOfDay) { return minuteOfDay >= 600 && minuteOfDay < 1320; }

    public Staff staffFor(int npc) {
        return staff.stream().filter(s -> s.npc == npc).findFirst().orElse(null);
    }

    void recordServed(Order o, double satisfaction, boolean isReturning) {
        cash += o.price;
        sales += o.price;
        served++;
        satisfactionSum += satisfaction;
        sold.merge(o.pizza, 1, Integer::sum);
        if (isReturning) returning++;
        if (satisfaction < 40) complaints++;
        reputation = Npc.clamp(reputation + (satisfaction - 60) * 0.03);
    }

    void recordWalkout() {
        complaints++;
        reputation = Npc.clamp(reputation - 2);
    }

    Report closeDay(long day) {
        int wages = staff.stream().mapToInt(s -> s.wage).sum();
        cash -= wages; // may go negative: unpaid wages are a debt
        String top = sold.entrySet().stream().max(Map.Entry.comparingByValue())
            .map(e -> e.getKey().name()).orElse("-");
        Report r = new Report(day, served, sales, ingredientCost, wages, sales - ingredientCost - wages,
            served == 0 ? 0 : satisfactionSum / served, top, complaints, returning);
        reports.add(r);
        if (reports.size() > 30) reports.remove(0);
        served = sales = ingredientCost = complaints = returning = 0;
        satisfactionSum = 0;
        sold.clear();
        cleanliness = Math.max(0, cleanliness - 3);
        return r;
    }
}
