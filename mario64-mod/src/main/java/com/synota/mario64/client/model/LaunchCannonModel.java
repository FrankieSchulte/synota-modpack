package com.synota.mario64.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.LaunchCannonEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

public class LaunchCannonModel extends EntityModel<LaunchCannonEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "launch_cannon"), "main");

    private final ModelPart base;
    private final ModelPart barrel;

    public LaunchCannonModel(ModelPart root) {
        this.base = root.getChild("base");
        this.barrel = root.getChild("barrel");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("base",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-7.0f, 0.0f, -7.0f, 14.0f, 5.0f, 14.0f)
                        .texOffs(0, 0).addBox(-8.0f, -4.0f, -3.0f, 2.0f, 7.0f, 6.0f)
                        .texOffs(0, 0).addBox(6.0f, -4.0f, -3.0f, 2.0f, 7.0f, 6.0f),
                PartPose.offset(0.0f, 19.0f, 0.0f));

        // Swiveling dark-iron cannon barrel + gleaming golden muzzle ring!
        root.addOrReplaceChild("barrel",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.5f, -5.5f, -6.0f, 11.0f, 11.0f, 18.0f)
                        .texOffs(0, 24).addBox(-6.2f, -6.2f, 10.5f, 12.4f, 12.4f, 2.5f),
                PartPose.offset(0.0f, 14.0f, 0.0f));

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(LaunchCannonEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        // Barrel aims dynamically with rider pitch!
        this.barrel.xRot = (float) Math.toRadians(-entity.getAimPitch());
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        base.render(poseStack, vc, light, overlay, r, g, b, a);
        barrel.render(poseStack, vc, light, overlay, r, g, b, a);
    }
}
