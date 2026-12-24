package com.underworld.mod;

import com.underworld.mod.core.SaveCodec;
import com.underworld.mod.core.Simulation;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import org.slf4j.LoggerFactory;

/** Stores the simulation in the world save. */
public class SimState extends PersistentState {
    public Simulation sim; // null until /uw start
    public byte[] unreadable; // a save we could not load is kept untouched
    public int originY;
    public long lastTime, ticks;

    public static SimState get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager()
            .getOrCreate(SimState::read, SimState::new, "underworld");
    }

    private static SimState read(NbtCompound nbt) {
        SimState s = new SimState();
        if (nbt.contains("sim")) {
            byte[] data = nbt.getByteArray("sim");
            try {
                s.sim = SaveCodec.load(data);
            } catch (RuntimeException e) {
                s.unreadable = data;
                LoggerFactory.getLogger("underworld").error("City save is unreadable; keeping it untouched", e);
            }
        }
        s.originY = nbt.getInt("y");
        s.lastTime = nbt.getLong("lastTime");
        s.ticks = nbt.getLong("ticks");
        return s;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        if (sim != null) nbt.putByteArray("sim", SaveCodec.save(sim));
        else if (unreadable != null) nbt.putByteArray("sim", unreadable);
        nbt.putInt("y", originY);
        nbt.putLong("lastTime", lastTime);
        nbt.putLong("ticks", ticks);
        return nbt;
    }
}
