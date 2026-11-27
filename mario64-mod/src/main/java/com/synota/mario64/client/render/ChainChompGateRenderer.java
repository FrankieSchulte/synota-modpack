package com.synota.mario64.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.synota.mario64.client.sm64.Sm64LevelMeshRenderer;
import com.synota.mario64.client.sm64.Sm64RomTextureLoader;
import com.synota.mario64.entity.ChainChompGateEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Renders the exact 1996 SM64 Chain Chomp Iron Cage Gate (chain_chomp_gate.sm64actor) and its smash-away animation! */
public class ChainChompGateRenderer extends EntityRenderer<ChainChompGateEntity> {
    public ChainChompGateRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(ChainChompGateEntity entity, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(entity.getGateYawDeg()));
        float alpha = 1.0f;
        if (entity.isBroken()) {
            float t = entity.getBrokenTicks() + partialTick;
            poseStack.translate(0.0, t * 0.35 - t * t * 0.012, -t * 0.65);
            poseStack.mulPose(Axis.XP.rotationDegrees(-t * 14.0f));
            alpha = Math.max(0.05f, 1.0f - t / 24.0f);
        }
        Sm64LevelMeshRenderer.renderActorMesh("chain_chomp_gate", poseStack, buffer, LightTexture.FULL_BRIGHT, 1f, 1f, 1f, alpha);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(ChainChompGateEntity entity) {
        return Sm64RomTextureLoader.getWhiteTexture();
    }
}
