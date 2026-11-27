package com.synota.mario64.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.GoombaEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class GoombaModel extends EntityModel<GoombaEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "goomba"), "main");

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart leftFoot;
    private final ModelPart rightFoot;

    public GoombaModel(ModelPart root) {
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.leftFoot = root.getChild("left_foot");
        this.rightFoot = root.getChild("right_foot");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.0f, -8.0f, -5.0f, 10.0f, 8.0f, 10.0f)
                        .texOffs(0, 0).addBox(-3.5f, -10.0f, -3.5f, 7.0f, 2.0f, 7.0f),
                PartPose.offset(0.0f, 16.0f, 0.0f));

        root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 18).addBox(-3.0f, 0.0f, -3.0f, 6.0f, 5.0f, 6.0f),
                PartPose.offset(0.0f, 16.0f, 0.0f));

        root.addOrReplaceChild("left_foot",
                CubeListBuilder.create()
                        .texOffs(40, 0).addBox(-2.0f, 0.0f, -3.0f, 4.0f, 3.0f, 5.0f),
                PartPose.offset(-2.8f, 21.0f, 0.0f));

        root.addOrReplaceChild("right_foot",
                CubeListBuilder.create()
                        .texOffs(40, 0).addBox(-2.0f, 0.0f, -3.0f, 4.0f, 3.0f, 5.0f),
                PartPose.offset(2.8f, 21.0f, 0.0f));

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(GoombaEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float waddle = Mth.cos(limbSwing * 1.1f) * limbSwingAmount;
        this.leftFoot.xRot = waddle * 0.9f;
        this.rightFoot.xRot = -waddle * 0.9f;
        this.head.zRot = waddle * 0.14f;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        head.render(poseStack, vc, light, overlay, r, g, b, a);
        body.render(poseStack, vc, light, overlay, r, g, b, a);
        leftFoot.render(poseStack, vc, light, overlay, r, g, b, a);
        rightFoot.render(poseStack, vc, light, overlay, r, g, b, a);
    }
}
