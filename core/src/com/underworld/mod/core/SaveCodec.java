package com.underworld.mod.core;

import com.underworld.mod.core.Types.*;
import java.io.*;
import java.util.*;

/** Versioned binary save of everything that affects the simulation. */
public final class SaveCodec {
    private SaveCodec() {}
    static final int VERSION = 1;

    public static byte[] save(Simulation s) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream o = new DataOutputStream(bytes);
            o.writeInt(VERSION);
            o.writeLong(s.minute);
            o.writeLong(s.rng.state);
            o.writeInt(s.npcs.size());
            for (Npc n : s.npcs) {
                o.writeInt(n.id); o.writeInt(n.age); o.writeInt(n.home); o.writeInt(n.work);
                o.writeUTF(n.name); o.writeUTF(n.job.name());
                o.writeInt(n.traits.size());
                for (Trait t : n.traits) o.writeUTF(t.name());
                o.writeUTF(n.favourite.name());
                for (double d : new double[]{n.hunger, n.energy, n.social, n.comfort, n.happiness, n.stress}) o.writeDouble(d);
                o.writeInt(n.money); o.writeInt(n.loyalty); o.writeInt(n.visits);
                o.writeUTF(n.mood.name()); o.writeLong(n.moodUntil); o.writeLong(n.lastMeal);
                o.writeUTF(n.activity.name());
                o.writeInt(n.memories.size());
                for (Npc.Memory m : n.memories) {
                    o.writeUTF(m.kind()); o.writeInt(m.importance()); o.writeLong(m.minute()); o.writeLong(m.expires());
                }
                o.writeInt(n.recentLines.size());
                for (String l : n.recentLines) o.writeUTF(l);
                o.writeInt(n.node); o.writeInt(n.destination); o.writeInt(n.scheduleOffset);
                o.writeInt(n.path.size());
                for (int p : n.path) o.writeInt(p);
                o.writeDouble(n.edgeProgress);
            }
            o.writeInt(s.relations.size());
            for (var e : s.relations.entrySet()) {
                Relationship r = e.getValue();
                o.writeLong(e.getKey());
                for (double d : new double[]{r.familiarity, r.trust, r.affection, r.respect, r.conflict}) o.writeDouble(d);
            }
            Shop h = s.shop;
            o.writeUTF(h.name); o.writeInt(h.cash); o.writeInt(h.cleanliness); o.writeInt(h.decoration);
            o.writeDouble(h.reputation);
            for (Pizza p : Pizza.values()) {
                o.writeInt(h.price.get(p)); o.writeInt(h.stock.get(p));
                o.writeBoolean(h.enabled.contains(p)); o.writeInt(h.sold.getOrDefault(p, 0));
            }
            o.writeInt(h.served); o.writeInt(h.sales); o.writeInt(h.ingredientCost);
            o.writeInt(h.complaints); o.writeInt(h.returning); o.writeDouble(h.satisfactionSum);
            o.writeInt(h.orders.size());
            for (Shop.Order r : h.orders) {
                o.writeInt(r.customer); o.writeInt(r.price); o.writeInt(r.cost); o.writeInt(r.waited);
                o.writeInt(r.cookProgress); o.writeInt(r.eating); o.writeUTF(r.pizza.name());
                o.writeDouble(r.quality); o.writeUTF(r.state.name());
            }
            o.writeInt(h.staff.size());
            for (Shop.Staff t : h.staff) {
                o.writeInt(t.npc); o.writeInt(t.wage); o.writeInt(t.skill);
                o.writeInt(t.unhappyDays); o.writeBoolean(t.raiseRequested);
            }
            o.writeInt(h.reports.size());
            for (Shop.Report r : h.reports) {
                o.writeLong(r.day()); o.writeInt(r.served()); o.writeInt(r.sales()); o.writeInt(r.ingredientCost());
                o.writeInt(r.wages()); o.writeInt(r.profit()); o.writeDouble(r.satisfaction());
                o.writeUTF(r.topPizza()); o.writeInt(r.complaints()); o.writeInt(r.returning());
            }
            Underground u = s.underground;
            o.writeInt(u.contact); o.writeInt(u.stage); o.writeBoolean(u.active); o.writeDouble(u.suspicion);
            o.writeInt(u.pending.size());
            for (var p : u.pending) { o.writeLong(p.reportAt()); o.writeInt(p.witness()); }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Simulation load(byte[] data) {
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            int version = in.readInt();
            if (version != VERSION) throw new IOException("Unsupported save version " + version);
            Simulation s = new Simulation(0);
            s.minute = in.readLong();
            s.rng.state = in.readLong();
            for (int i = in.readInt(); i > 0; i--) {
                Npc n = new Npc();
                n.id = in.readInt(); n.age = in.readInt(); n.home = in.readInt(); n.work = in.readInt();
                n.name = in.readUTF(); n.job = Job.valueOf(in.readUTF());
                for (int t = in.readInt(); t > 0; t--) n.traits.add(Trait.valueOf(in.readUTF()));
                n.favourite = Pizza.valueOf(in.readUTF());
                n.hunger = in.readDouble(); n.energy = in.readDouble(); n.social = in.readDouble();
                n.comfort = in.readDouble(); n.happiness = in.readDouble(); n.stress = in.readDouble();
                n.money = in.readInt(); n.loyalty = in.readInt(); n.visits = in.readInt();
                n.mood = Mood.valueOf(in.readUTF()); n.moodUntil = in.readLong(); n.lastMeal = in.readLong();
                n.activity = Activity.valueOf(in.readUTF());
                for (int m = in.readInt(); m > 0; m--)
                    n.memories.add(new Npc.Memory(in.readUTF(), in.readInt(), in.readLong(), in.readLong()));
                for (int l = in.readInt(); l > 0; l--) n.recentLines.add(in.readUTF());
                n.node = in.readInt(); n.destination = in.readInt(); n.scheduleOffset = in.readInt();
                for (int p = in.readInt(); p > 0; p--) n.path.add(in.readInt());
                n.edgeProgress = in.readDouble();
                s.npcs.add(n);
            }
            for (int i = in.readInt(); i > 0; i--) {
                Relationship r = new Relationship();
                long key = in.readLong();
                r.familiarity = in.readDouble(); r.trust = in.readDouble(); r.affection = in.readDouble();
                r.respect = in.readDouble(); r.conflict = in.readDouble();
                s.relations.put(key, r);
            }
            Shop h = s.shop;
            h.name = in.readUTF(); h.cash = in.readInt(); h.cleanliness = in.readInt(); h.decoration = in.readInt();
            h.reputation = in.readDouble();
            h.enabled.clear();
            for (Pizza p : Pizza.values()) {
                h.price.put(p, in.readInt()); h.stock.put(p, in.readInt());
                if (in.readBoolean()) h.enabled.add(p);
                int sold = in.readInt();
                if (sold > 0) h.sold.put(p, sold);
            }
            h.served = in.readInt(); h.sales = in.readInt(); h.ingredientCost = in.readInt();
            h.complaints = in.readInt(); h.returning = in.readInt(); h.satisfactionSum = in.readDouble();
            for (int i = in.readInt(); i > 0; i--) {
                Shop.Order r = new Shop.Order();
                r.customer = in.readInt(); r.price = in.readInt(); r.cost = in.readInt(); r.waited = in.readInt();
                r.cookProgress = in.readInt(); r.eating = in.readInt(); r.pizza = Pizza.valueOf(in.readUTF());
                r.quality = in.readDouble(); r.state = Shop.State.valueOf(in.readUTF());
                h.orders.add(r);
            }
            for (int i = in.readInt(); i > 0; i--) {
                Shop.Staff t = new Shop.Staff();
                t.npc = in.readInt(); t.wage = in.readInt(); t.skill = in.readInt();
                t.unhappyDays = in.readInt(); t.raiseRequested = in.readBoolean();
                h.staff.add(t);
            }
            for (int i = in.readInt(); i > 0; i--)
                h.reports.add(new Shop.Report(in.readLong(), in.readInt(), in.readInt(), in.readInt(), in.readInt(),
                    in.readInt(), in.readDouble(), in.readUTF(), in.readInt(), in.readInt()));
            Underground u = s.underground;
            u.contact = in.readInt(); u.stage = in.readInt(); u.active = in.readBoolean(); u.suspicion = in.readDouble();
            for (int i = in.readInt(); i > 0; i--)
                u.pending.add(new Underground.Sighting(in.readLong(), in.readInt()));
            return s;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
