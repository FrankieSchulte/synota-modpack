package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.entity.BlueCoinSwitchEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the authentic 1996 3D N64 Blue Coin Switch mesh (blue_coin_switch.sm64actor),
 * squashing cleanly into the ground while its countdown timer is active!
 */
public class BlueCoinSwitchRenderer extends EntityRenderer<BlueCoinSwitchEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/block/sm64_transparent.png");

    public BlueCoinSwitchRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.55f;
    }

    @Override
    public void render(BlueCoinSwitchEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        // Exact 1996 blue_coin.inc.c: cur_obj_scale(3.0f) — model is authored at 1/3 scale!
        float yScale = entity.isPressed() ? 0.22f : 1.0f;
        poseStack.scale(3.0f, 3.0f * yScale, 3.0f);
        Sm64LevelMeshRenderer.renderActorMesh("blue_coin_switch", poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(BlueCoinSwitchEntity entity) {
        return FALLBACK;
    }
}
