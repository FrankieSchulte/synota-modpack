package com.synota.mario64.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.ChainChompEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * Giant menacing glossy-black Chain Chomp with hinged snapping upper & lower jaws!
 */
public class ChainChompModel extends EntityModel<ChainChompEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "chain_chomp"), "main");

    private final ModelPart upperJaw;
    private final ModelPart lowerJaw;

    public ChainChompModel(ModelPart root) {
        this.upperJaw = root.getChild("upper_jaw");
        this.lowerJaw = root.getChild("lower_jaw");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Hinged at rear (z = +7) so opening rotates cleanly like Pac-Man / SM64 Chomp jaws!
        root.addOrReplaceChild("upper_jaw",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-7.0f, -8.0f, -14.0f, 14.0f, 8.0f, 14.0f)
                        .texOffs(0, 0).addBox(-5.5f, -9.5f, -12.5f, 11.0f, 1.5f, 11.0f),
                PartPose.offset(0.0f, 15.0f, 7.0f));

        root.addOrReplaceChild("lower_jaw",
                CubeListBuilder.create()
                        .texOffs(0, 22).addBox(-6.5f, 0.0f, -13.5f, 13.0f, 2.0f, 13.0f)
                        .texOffs(0, 0).addBox(-7.0f, 1.5f, -14.0f, 14.0f, 5.5f, 14.0f),
                PartPose.offset(0.0f, 15.0f, 7.0f));

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(ChainChompEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float open = entity.getJawOpen();
        this.upperJaw.xRot = -open * 0.65f;
        this.lowerJaw.xRot = open * 0.48f;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        upperJaw.render(poseStack, vc, light, overlay, r, g, b, a);
        lowerJaw.render(poseStack, vc, light, overlay, r, g, b, a);
    }
}
