package com.underworld.mod;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** A visible body for a simulated resident. The simulation is the source of truth, so it is never saved. */
public class NpcEntity extends PathAwareEntity {
    public int npcId;

    public NpcEntity(EntityType<? extends PathAwareEntity> type, World world) {
        super(type, world);
        setInvulnerable(true);
    }

    @Override
    public boolean shouldSave() { return false; }

    @Override
    protected ActionResult interactMob(PlayerEntity player, Hand hand) {
        if (hand == Hand.MAIN_HAND && !getWorld().isClient && npcId > 0) {
            SimState state = SimState.get(getServer());
            if (state.sim != null) {
                String line = state.sim.talk(npcId);
                player.sendMessage(Text.literal(state.sim.npc(npcId).name + ": " + line), false);
                state.markDirty();
            }
        }
        return ActionResult.success(getWorld().isClient);
    }
}
