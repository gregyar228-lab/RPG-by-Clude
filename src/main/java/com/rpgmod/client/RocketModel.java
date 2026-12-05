package com.rpgmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.rpgmod.RpgMod;
import com.rpgmod.entity.RocketEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** The rocket seen in flight: nozzle, motor, four fins, warhead and nose. Nose points to +X. Texture 64x64. */
public class RocketModel extends EntityModel<RocketEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(RpgMod.MODID, "rocket"), "main");

    private final ModelPart root;

    public RocketModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("nozzle",
                CubeListBuilder.create().texOffs(0, 0).addBox(-17.0F, -2.0F, -2.0F, 3.0F, 4.0F, 4.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("motor",
                CubeListBuilder.create().texOffs(14, 0).addBox(-14.0F, -2.0F, -2.0F, 12.0F, 4.0F, 4.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("fin_a",
                CubeListBuilder.create().texOffs(46, 0).addBox(-14.0F, -5.0F, -1.0F, 7.0F, 10.0F, 2.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("fin_b",
                CubeListBuilder.create().texOffs(0, 12).addBox(-14.0F, -1.0F, -5.0F, 7.0F, 2.0F, 10.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("warhead",
                CubeListBuilder.create().texOffs(34, 12).addBox(-2.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("ogive_1",
                CubeListBuilder.create().texOffs(0, 24).addBox(4.0F, -2.0F, -2.0F, 3.0F, 4.0F, 4.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("ogive_2",
                CubeListBuilder.create().texOffs(14, 24).addBox(7.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("tip",
                CubeListBuilder.create().texOffs(22, 24).addBox(9.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(RocketEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
