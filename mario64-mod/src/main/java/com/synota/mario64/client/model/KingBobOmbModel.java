package com.synota.mario64.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.KingBobOmbEntity;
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

/**
 * Massive Mustachioed Summit Boss King Bob-omb with royal gold crown, bushy white mustache,
 * white gloved arms, yellow royal boots, and giant spinning golden back wind-up key!
 */
public class KingBobOmbModel extends EntityModel<KingBobOmbEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "king_bob_omb"), "main");

    private final ModelPart torso;
    private final ModelPart crown;
    private final ModelPart mustache;
    private final ModelPart windKey;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftFoot;
    private final ModelPart rightFoot;

    public KingBobOmbModel(ModelPart root) {
        this.torso = root.getChild("torso");
        this.crown = root.getChild("crown");
        this.mustache = root.getChild("mustache");
        this.windKey = root.getChild("wind_key");
        this.leftArm = root.getChild("left_arm");
        this.rightArm = root.getChild("right_arm");
        this.leftFoot = root.getChild("left_foot");
        this.rightFoot = root.getChild("right_foot");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Massive royal navy sphere body (16x16x16)
        root.addOrReplaceChild("torso",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-8.0f, -8.0f, -8.0f, 16.0f, 16.0f, 16.0f),
                PartPose.offset(0.0f, 12.0f, 0.0f));

        // Iconic Royal Golden Crown atop head!
        root.addOrReplaceChild("crown",
                CubeListBuilder.create()
                        .texOffs(34, 34).addBox(-5.0f, -4.0f, -5.0f, 10.0f, 4.0f, 10.0f)
                        .texOffs(34, 34).addBox(-5.0f, -7.0f, -5.0f, 2.5f, 3.0f, 2.5f)
                        .texOffs(34, 34).addBox(2.5f, -7.0f, -5.0f, 2.5f, 3.0f, 2.5f)
                        .texOffs(34, 34).addBox(-5.0f, -7.0f, 2.5f, 2.5f, 3.0f, 2.5f)
                        .texOffs(34, 34).addBox(2.5f, -7.0f, 2.5f, 2.5f, 3.0f, 2.5f)
                        .texOffs(34, 34).addBox(-1.5f, -7.5f, -5.0f, 3.0f, 3.5f, 2.0f),
                PartPose.offset(0.0f, 4.0f, 0.0f));

        // Huge bushy snowy-white mustache sweeping across front face!
        PartDefinition must = root.addOrReplaceChild("mustache",
                CubeListBuilder.create()
                        .texOffs(0, 34).addBox(-3.0f, -1.5f, -1.5f, 6.0f, 3.5f, 3.0f),
                PartPose.offset(0.0f, 14.5f, -8.8f));
        must.addOrReplaceChild("must_l",
                CubeListBuilder.create().texOffs(0, 34).addBox(-8.0f, -2.0f, -1.2f, 6.5f, 4.0f, 2.4f),
                PartPose.rotation(0.0f, 0.18f, -0.22f));
        must.addOrReplaceChild("must_r",
                CubeListBuilder.create().texOffs(0, 34).addBox(1.5f, -2.0f, -1.2f, 6.5f, 4.0f, 2.4f),
                PartPose.rotation(0.0f, -0.18f, 0.22f));

        // Giant spinning golden wind-up key on back!
        root.addOrReplaceChild("wind_key",
                CubeListBuilder.create()
                        .texOffs(24, 46).addBox(-1.5f, -1.5f, 0.0f, 3.0f, 3.0f, 4.0f)
                        .texOffs(24, 46).addBox(-1.5f, -6.5f, 3.5f, 3.0f, 5.0f, 4.5f)
                        .texOffs(24, 46).addBox(-1.5f, 1.5f, 3.5f, 3.0f, 5.0f, 4.5f),
                PartPose.offset(0.0f, 12.0f, 8.0f));

        // White-gloved arms
        root.addOrReplaceChild("left_arm",
                CubeListBuilder.create()
                        .texOffs(0, 46).addBox(-4.5f, -2.0f, -2.5f, 5.0f, 6.0f, 5.0f),
                PartPose.offset(-8.5f, 12.5f, -1.0f));
        root.addOrReplaceChild("right_arm",
                CubeListBuilder.create()
                        .texOffs(0, 46).addBox(-0.5f, -2.0f, -2.5f, 5.0f, 6.0f, 5.0f),
                PartPose.offset(8.5f, 12.5f, -1.0f));

        // Royal yellow boots
        root.addOrReplaceChild("left_foot",
                CubeListBuilder.create()
                        .texOffs(24, 46).addBox(-3.0f, 0.0f, -5.0f, 6.0f, 4.0f, 8.0f),
                PartPose.offset(-4.2f, 20.0f, 0.0f));
        root.addOrReplaceChild("right_foot",
                CubeListBuilder.create()
                        .texOffs(24, 46).addBox(-3.0f, 0.0f, -5.0f, 6.0f, 4.0f, 8.0f),
                PartPose.offset(4.2f, 20.0f, 0.0f));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(KingBobOmbEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float waddle = Mth.cos(limbSwing * 0.9f) * limbSwingAmount;
        this.leftFoot.xRot = waddle * 0.85f;
        this.rightFoot.xRot = -waddle * 0.85f;
        this.leftArm.xRot = -waddle * 0.7f;
        this.rightArm.xRot = waddle * 0.7f;
        this.windKey.zRot = ageInTicks * (entity.isStunned() ? 0.05f : 0.22f);

        // Dizzy crown & mustache wobble when stunned by a Ground Pound!
        float wobble = entity.isStunned() ? Mth.sin(ageInTicks * 0.8f) * 0.22f : 0.0f;
        this.torso.zRot = wobble;
        this.crown.zRot = wobble * 1.4f;
        this.mustache.zRot = wobble;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        torso.render(poseStack, vc, light, overlay, r, g, b, a);
        crown.render(poseStack, vc, light, overlay, r, g, b, a);
        mustache.render(poseStack, vc, light, overlay, r, g, b, a);
        windKey.render(poseStack, vc, light, overlay, r, g, b, a);
        leftArm.render(poseStack, vc, light, overlay, r, g, b, a);
        rightArm.render(poseStack, vc, light, overlay, r, g, b, a);
        leftFoot.render(poseStack, vc, light, overlay, r, g, b, a);
        rightFoot.render(poseStack, vc, light, overlay, r, g, b, a);
    }
}
