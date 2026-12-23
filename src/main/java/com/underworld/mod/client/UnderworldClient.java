package com.underworld.mod.client;

import com.underworld.mod.NpcEntity;
import com.underworld.mod.UnderworldMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.util.Identifier;

public class UnderworldClient implements ClientModInitializer {
    private static final Identifier SKIN = new Identifier("textures/entity/player/wide/steve.png");

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(UnderworldMod.NPC, ctx ->
            new BipedEntityRenderer<NpcEntity, BipedEntityModel<NpcEntity>>(
                    ctx, new BipedEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER)), 0.5f) {
                @Override
                public Identifier getTexture(NpcEntity entity) { return SKIN; }
            });
    }
}
