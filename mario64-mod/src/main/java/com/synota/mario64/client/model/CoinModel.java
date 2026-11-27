package com.synota.mario64.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.CoinEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

public class CoinModel extends EntityModel<CoinEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "coin"), "main");

    private final ModelPart coin;

    public CoinModel(ModelPart root) {
        this.coin = root.getChild("coin");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("coin",
                CubeListBuilder.create()
                        // Main coin face (8x8x2) with embossed slot
                        .texOffs(0, 0).addBox(-4.0f, -4.0f, -1.0f, 8.0f, 8.0f, 2.0f)
                        // Rounded octagonal outer bevel rim
                        .texOffs(0, 12).addBox(-3.0f, -5.0f, -0.9f, 6.0f, 10.0f, 1.8f)
                        .texOffs(0, 12).addBox(-5.0f, -3.0f, -0.9f, 10.0f, 6.0f, 1.8f),
                PartPose.offset(0.0f, 16.0f, 0.0f));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void setupAnim(CoinEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        coin.render(poseStack, vc, light, overlay, r, g, b, a);
    }
}
