package com.synota.mario64.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.synota.mario64.Mario64Mod;
import com.synota.mario64.entity.PowerStarEntity;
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
 * Low-poly 3D golden 5-point SM64 Power Star with front & back cute oval eyes!
 */
public class PowerStarModel extends EntityModel<PowerStarEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Mario64Mod.MOD_ID, "power_star"), "main");

    private final ModelPart root;

    public PowerStarModel(ModelPart root) {
        this.root = root.getChild("star_root");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partRoot = mesh.getRoot();

        PartDefinition star = partRoot.addOrReplaceChild("star_root",
                CubeListBuilder.create()
                        // Central face block (8x8x4) carrying classic vertical eyes on front & back
                        .texOffs(0, 0).addBox(-4.0f, -4.0f, -2.0f, 8.0f, 8.0f, 4.0f)
                        // Front/back subtle bevel depth
                        .texOffs(24, 0).addBox(-3.0f, -3.0f, -2.6f, 6.0f, 6.0f, 5.2f),
                PartPose.offset(0.0f, 12.0f, 0.0f));

        // 5 radiating tapered star points spaced 72 degrees apart!
        for (int i = 0; i < 5; i++) {
            float angle = (float) (i * (Math.PI * 2.0 / 5.0));
            star.addOrReplaceChild("point_" + i,
                    CubeListBuilder.create()
                            .texOffs(24, 12).addBox(-2.4f, -8.2f, -1.6f, 4.8f, 4.8f, 3.2f)
                            .texOffs(40, 12).addBox(-1.3f, -11.4f, -1.0f, 2.6f, 3.6f, 2.0f),
                    PartPose.rotation(0.0f, 0.0f, angle));
        }

        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(PowerStarEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        // Spinning & gentle bobbing applied in PowerStarRenderer
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        root.render(poseStack, vc, light, overlay, r, g, b, a);
    }
}
