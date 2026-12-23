package com.underworld.mod;

import com.underworld.mod.core.SaveCodec;
import com.underworld.mod.core.Simulation;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

/** Stores the simulation in the world save. */
public class SimState extends PersistentState {
    public Simulation sim; // null until /uw start
    public int originY;
    public long lastTime, ticks;

    public static SimState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
            .getOrCreate(SimState::read, SimState::new, "underworld");
    }

    private static SimState read(NbtCompound nbt) {
        SimState s = new SimState();
        if (nbt.contains("sim")) s.sim = SaveCodec.load(nbt.getByteArray("sim"));
        s.originY = nbt.getInt("y");
        s.lastTime = nbt.getLong("lastTime");
        s.ticks = nbt.getLong("ticks");
        return s;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        if (sim != null) nbt.putByteArray("sim", SaveCodec.save(sim));
        nbt.putInt("y", originY);
        nbt.putLong("lastTime", lastTime);
        nbt.putLong("ticks", ticks);
        return nbt;
    }
}
