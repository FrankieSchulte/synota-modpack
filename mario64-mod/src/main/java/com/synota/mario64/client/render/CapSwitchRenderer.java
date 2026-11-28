package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.entity.CapSwitchEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders the authentic 1996 SM64 Red/Green/Blue Cap Switch + pedestal base!
 */
public class CapSwitchRenderer extends EntityRenderer<CapSwitchEntity> {
    private static final ResourceLocation FALLBACK =
            ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "textures/entity/yellow_coin.png");

    public CapSwitchRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(CapSwitchEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        // 1. Stone pedestal base
        poseStack.pushPose();
        Sm64LevelMeshRenderer.renderActorMesh("cap_switch_base", poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f);
        poseStack.popPose();

        // 2. Colored '!' switch cap (flattens cleanly when pressed!)
        poseStack.pushPose();
        if (entity.isPressed()) {
            poseStack.scale(1.0f, 0.16f, 1.0f);
        }
        Sm64LevelMeshRenderer.renderActorMesh(entity.getActorId(), poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, 1f);
        poseStack.popPose();

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(CapSwitchEntity entity) {
        return FALLBACK;
    }
}
