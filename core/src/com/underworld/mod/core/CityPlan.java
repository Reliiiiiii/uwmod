package com.underworld.mod.core;

import java.util.*;

/**
 * Fixed hand-laid city: a 5x4 grid of lots separated by streets, plus the walking graph.
 * The same layout drives block placement in-game and navigation in the simulation.
 */
public final class CityPlan {
    public static final int CELL = 32, LOT = 20, COLS = 5, ROWS = 4;

    public enum Kind { PIZZA, APARTMENT, HOUSE, OFFICE, WAREHOUSE, PARK, POLICE, SHOP, BAR, HIDEOUT, PARKING }

    public record Lot(int id, Kind kind, String name, String district, int x, int z, int door) {}
    public record Node(int id, int x, int z) {}

    public final List<Lot> lots = new ArrayList<>();
    public final List<Node> nodes = new ArrayList<>();
    private final Map<Integer, List<Integer>> edges = new HashMap<>();

    private static final Kind[][] LAYOUT = {
        {Kind.APARTMENT, Kind.HOUSE, Kind.PARK, Kind.OFFICE, Kind.OFFICE},
        {Kind.HOUSE, Kind.APARTMENT, Kind.PIZZA, Kind.SHOP, Kind.OFFICE},
        {Kind.APARTMENT, Kind.PARKING, Kind.BAR, Kind.PARK, Kind.POLICE},
        {Kind.HOUSE, Kind.SHOP, Kind.HIDEOUT, Kind.WAREHOUSE, Kind.WAREHOUSE}};
    private static final String[] DISTRICTS = {"Residential", "Residential", "Commercial", "Downtown", "Downtown"};

    public CityPlan() {
        // Intersections.
        for (int r = 0; r <= ROWS; r++)
            for (int c = 0; c <= COLS; c++) node(c * CELL, r * CELL);
        for (int r = 0; r <= ROWS; r++)
            for (int c = 0; c <= COLS; c++) {
                if (r < ROWS) link(r * (COLS + 1) + c, (r + 1) * (COLS + 1) + c);
            }
        // Each lot gets a curb node on the street below it and a door node.
        for (int r = 0; r <= ROWS; r++)
            for (int c = 0; c < COLS; c++) {
                int west = r * (COLS + 1) + c, east = west + 1;
                if (r == 0) { link(west, east); continue; }
                int lr = r - 1, id = lots.size();
                int curb = node(c * CELL + CELL / 2, r * CELL);
                int door = node(c * CELL + CELL / 2, r * CELL - 6);
                link(west, curb); link(curb, east); link(curb, door);
                Kind k = LAYOUT[lr][c];
                String district = lr == 3 && c >= 3 ? "Industrial" : k == Kind.POLICE ? "Police"
                    : k == Kind.BAR ? "Entertainment" : DISTRICTS[c];
                String title = k.name().charAt(0) + k.name().substring(1).toLowerCase(Locale.ROOT);
                lots.add(new Lot(id, k, title + " " + (id + 1), district,
                    c * CELL + 6, lr * CELL + 6, door));
            }
    }

    private int node(int x, int z) {
        nodes.add(new Node(nodes.size(), x, z));
        return nodes.size() - 1;
    }

    private void link(int a, int b) {
        edges.computeIfAbsent(a, k -> new ArrayList<>()).add(b);
        edges.computeIfAbsent(b, k -> new ArrayList<>()).add(a);
    }

    public List<Lot> ofKind(Kind k) { return lots.stream().filter(l -> l.kind() == k).toList(); }
    public Lot first(Kind k) { return ofKind(k).get(0); }

    public double distance(int a, int b) {
        Node p = nodes.get(a), q = nodes.get(b);
        return Math.hypot(p.x() - q.x(), p.z() - q.z());
    }

    /** A*. Returns the nodes after 'from' up to and including 'to'; empty if unreachable or already there. */
    public List<Integer> path(int from, int to, Set<Long> blocked) {
        Map<Integer, Double> cost = new HashMap<>();
        Map<Integer, Integer> parent = new HashMap<>();
        PriorityQueue<double[]> open = new PriorityQueue<>((a, b) -> Double.compare(a[1], b[1]));
        cost.put(from, 0.0);
        open.add(new double[]{from, distance(from, to)});
        while (!open.isEmpty()) {
            int cur = (int) open.poll()[0];
            if (cur == to) {
                LinkedList<Integer> out = new LinkedList<>();
                for (int n = to; n != from; n = parent.get(n)) out.addFirst(n);
                return new ArrayList<>(out);
            }
            for (int next : edges.getOrDefault(cur, List.of())) {
                if (blocked.contains(edgeKey(cur, next))) continue;
                double g = cost.get(cur) + distance(cur, next);
                if (g < cost.getOrDefault(next, Double.MAX_VALUE)) {
                    cost.put(next, g);
                    parent.put(next, cur);
                    open.add(new double[]{next, g + distance(next, to)});
                }
            }
        }
        return new ArrayList<>();
    }

    public static long edgeKey(int a, int b) { return (long) Math.min(a, b) << 32 | Math.max(a, b); }
}
