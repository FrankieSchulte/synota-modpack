package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.KingBobOmbModel;
import com.synota.mario64.entity.KingBobOmbEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class KingBobOmbRenderer extends MobRenderer<KingBobOmbEntity, KingBobOmbModel> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/king_bob_omb.png");

    public KingBobOmbRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KingBobOmbModel(ctx.bakeLayer(KingBobOmbModel.LAYER_LOCATION)), 1.05f);
    }

    @Override
    protected void scale(KingBobOmbEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.55f, 1.55f, 1.55f);
    }

    @Override
    public ResourceLocation getTextureLocation(KingBobOmbEntity entity) {
        return TEXTURE;
    }
}
