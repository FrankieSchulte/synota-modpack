package com.synota.mario64.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.BobOmbEntity;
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

public class BobOmbModel extends EntityModel<BobOmbEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "bob_omb"), "main");

    private final ModelPart body;
    private final ModelPart windKey;
    private final ModelPart fuse;
    private final ModelPart leftFoot;
    private final ModelPart rightFoot;

    public BobOmbModel(ModelPart root) {
        this.body = root.getChild("body");
        this.windKey = root.getChild("wind_key");
        this.fuse = root.getChild("fuse");
        this.leftFoot = root.getChild("left_foot");
        this.rightFoot = root.getChild("right_foot");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.0f, -5.0f, -5.0f, 10.0f, 10.0f, 10.0f),
                PartPose.offset(0.0f, 16.0f, 0.0f));

        // Spinning golden wind-up key on back (+Z)!
        root.addOrReplaceChild("wind_key",
                CubeListBuilder.create()
                        .texOffs(40, 12).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 3.0f)
                        .texOffs(40, 12).addBox(-1.0f, -4.5f, 2.5f, 2.0f, 3.5f, 3.0f)
                        .texOffs(40, 12).addBox(-1.0f, 1.0f, 2.5f, 2.0f, 3.5f, 3.0f),
                PartPose.offset(0.0f, 16.0f, 5.0f));

        // Top fuse
        root.addOrReplaceChild("fuse",
                CubeListBuilder.create()
                        .texOffs(0, 22).addBox(-1.0f, -4.0f, -1.0f, 2.0f, 4.0f, 2.0f),
                PartPose.offsetAndRotation(0.0f, 11.0f, 0.0f, -0.25f, 0.0f, 0.15f));

        // Yellow waddling boots
        root.addOrReplaceChild("left_foot",
                CubeListBuilder.create()
                        .texOffs(40, 0).addBox(-2.0f, 0.0f, -3.5f, 4.0f, 3.0f, 5.0f),
                PartPose.offset(-2.8f, 21.0f, 0.0f));

        root.addOrReplaceChild("right_foot",
                CubeListBuilder.create()
                        .texOffs(40, 0).addBox(-2.0f, 0.0f, -3.5f, 4.0f, 3.0f, 5.0f),
                PartPose.offset(2.8f, 21.0f, 0.0f));

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(BobOmbEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float waddle = Mth.cos(limbSwing * 1.2f) * limbSwingAmount;
        this.leftFoot.xRot = waddle * 0.95f;
        this.rightFoot.xRot = -waddle * 0.95f;
        // Spin back wind-up key continuously (3x faster when fuse is lit!)
        float speed = entity.isLit() ? 0.55f : 0.18f;
        this.windKey.zRot = ageInTicks * speed;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        body.render(poseStack, vc, light, overlay, r, g, b, a);
        windKey.render(poseStack, vc, light, overlay, r, g, b, a);
        fuse.render(poseStack, vc, light, overlay, r, g, b, a);
        leftFoot.render(poseStack, vc, light, overlay, r, g, b, a);
        rightFoot.render(poseStack, vc, light, overlay, r, g, b, a);
    }
}
