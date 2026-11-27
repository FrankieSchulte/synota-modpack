package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.GoombaModel;
import com.synota.mario64.entity.GoombaEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class GoombaRenderer extends MobRenderer<GoombaEntity, GoombaModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/goomba.png");

    public GoombaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new GoombaModel(ctx.bakeLayer(GoombaModel.LAYER_LOCATION)), 0.42f);
    }

    @Override
    protected void scale(GoombaEntity entity, PoseStack poseStack, float partialTick) {
        if (entity.isSquashed()) {
            // Classic flat pancake squash when stomped!
            poseStack.scale(1.45f, 0.22f, 1.45f);
        } else {
            poseStack.scale(0.95f, 0.95f, 0.95f);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(GoombaEntity entity) {
        return TEXTURE;
    }
}
