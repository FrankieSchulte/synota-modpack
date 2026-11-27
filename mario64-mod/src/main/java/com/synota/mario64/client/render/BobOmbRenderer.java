package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.model.BobOmbModel;
import com.synota.mario64.entity.BobOmbEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class BobOmbRenderer extends MobRenderer<BobOmbEntity, BobOmbModel> {
    private static final ResourceLocation TEX_NORMAL =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/bob_omb.png");
    private static final ResourceLocation TEX_FLASH =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/bob_omb_flash.png");

    public BobOmbRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BobOmbModel(ctx.bakeLayer(BobOmbModel.LAYER_LOCATION)), 0.42f);
    }

    @Override
    protected void scale(BobOmbEntity entity, PoseStack poseStack, float partialTick) {
        if (entity.isLit()) {
            float pulse = 1.0f + 0.14f * Mth.sin((entity.tickCount + partialTick) * 1.1f);
            poseStack.scale(pulse, pulse, pulse);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(BobOmbEntity entity) {
        if (entity.isLit() && (entity.tickCount / 3) % 2 == 0) {
            return TEX_FLASH;
        }
        return TEX_NORMAL;
    }
}
