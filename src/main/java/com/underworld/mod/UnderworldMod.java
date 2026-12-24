package com.underworld.mod;

import com.underworld.mod.core.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.Heightmap;

import java.util.HashMap;
import java.util.Map;

public class UnderworldMod implements ModInitializer {
    private static final double VIEW = 64;
    private static final int MAX_BODIES = 30;

    public static final EntityType<NpcEntity> NPC = FabricEntityTypeBuilder
        .<NpcEntity>create(SpawnGroup.MISC, NpcEntity::new)
        .dimensions(EntityDimensions.fixed(0.6f, 1.95f)).disableSummon().build();

    private final Map<Integer, NpcEntity> bodies = new HashMap<>();

    @Override
    public void onInitialize() {
        Registry.register(Registries.ENTITY_TYPE, new Identifier("underworld", "npc"), NPC);
        FabricDefaultAttributeRegistry.register(NPC, MobEntity.createMobAttributes()
            .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 48)); // default 16 is too short for street routes
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> Commands.register(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> bodies.clear());
    }

    private void tick(MinecraftServer server) {
        SimState state = SimState.get(server);
        if (state.sim == null) return;
        ServerWorld world = server.getOverworld();

        // Follow the world clock: 1000 ticks are 60 in-game minutes. Sleeping fast-forwards the city.
        long now = world.getTimeOfDay();
        long delta = now - state.lastTime;
        if (delta < 0) delta = Math.floorMod(delta, 24000L);
        state.lastTime = now;
        state.ticks += Math.min(delta, 24000) * 60;
        for (int i = 0; i < 100 && state.ticks >= 1000; i++) {
            state.ticks -= 1000;
            state.sim.step();
            state.markDirty();
        }
        if (server.getTicks() % 10 == 0) updateBodies(world, state);
    }

    private void updateBodies(ServerWorld world, SimState state) {
        Simulation sim = state.sim;
        for (Npc n : sim.npcs) {
            CityPlan.Node node = sim.city.nodes.get(n.node);
            // Spread people out so a crowd does not share one block.
            double x = node.x() + (n.id % 5) - 2 + 0.5, z = node.z() + (n.id / 5 % 3) + 0.5; // never north of a door: that is the wall
            double y = state.originY + 1;
            boolean indoorsAsleep = n.activity == Types.Activity.SLEEP && n.node == n.destination;
            ServerPlayerEntity player = world.getPlayers().isEmpty() ? null : world.getPlayers().get(0);
            boolean visible = !indoorsAsleep && player != null && player.squaredDistanceTo(x, y, z) < VIEW * VIEW;

            NpcEntity body = bodies.get(n.id);
            if (body != null && body.isRemoved()) { bodies.remove(n.id); body = null; }
            if (!visible) {
                if (body != null) { body.discard(); bodies.remove(n.id); }
                continue;
            }
            if (body == null) {
                if (bodies.size() >= MAX_BODIES) continue;
                body = new NpcEntity(NPC, world);
                body.npcId = n.id;
                body.setCustomName(Text.literal(n.name));
                body.refreshPositionAndAngles(x, y, z, 0, 0);
                if (world.spawnEntity(body)) bodies.put(n.id, body);
            } else if (body.squaredDistanceTo(x, y, z) > 24 * 24) {
                body.refreshPositionAndAngles(x, y, z, body.getYaw(), 0); // last-resort recovery
            } else {
                body.getNavigation().startMovingTo(x, y, z, 0.6);
            }
        }
    }

    /** True only if the whole building area is untouched superflat grass at one height. */
    private static boolean isBareGround(ServerWorld world, int y) {
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int x = -4; x <= CityPlan.COLS * CityPlan.CELL + 4; x++)
            for (int z = -4; z <= CityPlan.ROWS * CityPlan.CELL + 4; z++) {
                world.getChunk(x >> 4, z >> 4);
                if (world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1 != y
                    || !world.getBlockState(pos.set(x, y, z)).isOf(Blocks.GRASS_BLOCK)) return false;
            }
        return true;
    }

    static boolean start(ServerPlayerEntity player, SimState state, boolean overwrite) {
        ServerWorld world = player.getServer().getOverworld();
        world.getChunk(0, 0); // heights of unloaded chunks read as the bottom of the world
        int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, 0, 0) - 1;
        if (!overwrite && !isBareGround(world, y)) return false;
        state.originY = y;
        state.sim = Simulation.create(world.getSeed(), 30);
        CityBuilder.build(world, state.sim.city, state.originY);
        world.setTimeOfDay(0); // tick 0 is 06:00, matching the new simulation
        state.lastTime = 0;
        state.ticks = 0;
        CityPlan.Node door = state.sim.city.nodes.get(state.sim.door(state.sim.city.first(CityPlan.Kind.PIZZA).id()));
        player.teleport(world, door.x() + 0.5, state.originY + 1, door.z() + 0.5, 180, 0);
        state.markDirty();
        return true;
    }
}
