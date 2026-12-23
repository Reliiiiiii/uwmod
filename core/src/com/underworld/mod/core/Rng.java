package com.underworld.mod.core;

/** Small seeded generator whose state can be saved, so a reloaded world behaves identically. */
public final class Rng {
    long state;
    public Rng(long seed) { state = seed; }
    public long next() {
        long z = (state += 0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
    public int nextInt(int bound) { return (int) Math.floorMod(next(), (long) bound); }
    public boolean chance(double p) { return (next() >>> 11) * 0x1.0p-53 < p; }
}
