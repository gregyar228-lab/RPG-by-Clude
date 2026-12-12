package com.rpgmod.client;

import com.rpgmod.RpgMod;
import com.rpgmod.item.RpgItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * First-person view of the weapon: the vanilla hand rendering is replaced by our own.
 * The weapon is drawn WITHOUT the display transform of the model (so nothing depends on the JSON):
 * barrel forward, top up. The arms are drawn from the shoulders to two points on the weapon,
 * so the hands always stay on the grips (aim, recoil, sprint, sway and reload move them with the weapon).
 * Camera space: +X right, +Y up, -Z forward. Positions are in blocks.
 */
@Mod.EventBusSubscriber(modid = RpgMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class FirstPersonEvents {

    // ---- TUNING: where the grip of the weapon is (hip / aiming) ----
    private static final float HIP_X = 0.20F;
    private static final float ADS_X = 0.0F;
    /** Size of the model (1.0 = the model pixel is 1/16 block). */
    private static final float GUN_SCALE = 0.55F;
    // ---- TUNING: shoulders and hands ----
    private static final Vector3f SHOULDER_RIGHT = new Vector3f(0.42F, -0.40F, -0.05F);
    private static final Vector3f SHOULDER_LEFT = new Vector3f(-0.30F, -0.40F, -0.20F);
    /** Where the hands hold the weapon, in model pixels relative to the grip (x = forward, y = up, z = right). */
    private static final Vector3f RIGHT_HAND_LOCAL = new Vector3f(-0.8F, 0.4F, 0.0F);
    private static final Vector3f LEFT_HAND_LOCAL = new Vector3f(5.6F, 1.6F, 0.0F);
    /** Length of the arm model from the shoulder joint to the wrist, in blocks. */
    private static final float ARM_LENGTH = 10.0F / 16.0F;

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof RpgItem)) {
            return;
        }
        // The weapon uses both hands, so nothing is drawn for the off hand either.
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        float pt = event.getPartialTick();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffer = event.getMultiBufferSource();
        int light = event.getPackedLight();

        float aim = RpgClientState.aim(pt);
        float kick = RpgClientState.kick(pt);
        float equip = event.getEquipProgress();

        float sprint = player.isSprinting() && aim < 0.05F ? 1.0F : 0.0F;
        float reload = 0.0F;
        if (RpgItem.isReloading(held)) {
            // One dip per rocket: the launcher tilts down and the left hand pushes the rocket in.
            int total = RpgItem.getReloadTotal(held);
            float elapsed = total - RpgItem.getReloadTicks(held) + pt;
            float cycle = (elapsed % RpgItem.TICKS_PER_ROCKET) / RpgItem.TICKS_PER_ROCKET;
            reload = Mth.sin(cycle * (float) Math.PI);
        }

        float walk = Mth.lerp(pt, player.walkDistO, player.walkDist);
        float bob = Mth.lerp(pt, player.oBob, player.bob);
        float swayScale = 1.0F - aim * 0.9F;
        float swayX = Mth.sin(walk * (float) Math.PI) * bob * 0.05F * swayScale;
        float swayY = -Math.abs(Mth.cos(walk * (float) Math.PI)) * bob * 0.05F * swayScale;
        float breath = Mth.sin((player.tickCount + pt) * 0.07F) * 0.003F * swayScale;

        float x = Mth.lerp(aim, HIP_X, ADS_X) + swayX;
        float y = Mth.lerp(aim, -0.06F, -0.08F) + swayY + breath + (equip - 1.0F) * 0.6F;
        float z = Mth.lerp(aim, -0.70F, -0.55F);

        // recoil: the weapon slides back and the muzzle climbs
        z += kick * 0.22F * (1.0F - 0.5F * aim);
        float pitch = kick * 9.0F * (1.0F - 0.5F * aim);

        // sprint: weapon lowered and turned inwards
        x -= sprint * 0.10F;
        y -= sprint * 0.12F;
        float yaw = sprint * 25.0F;
        pitch += sprint * -15.0F;

        // reload: the weapon drops and tilts
        y -= reload * 0.20F;
        pitch += reload * -30.0F;
        float roll = reload * 12.0F;

        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));

        // The model is authored with the barrel along +X and tilted by 22.5 degrees (see the JSON):
        // turn the barrel to -Z and undo the tilt.
        pose.mulPose(Axis.YP.rotationDegrees(90.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(-22.5F));

        // Hand points in camera space (taken before the model scale is applied).
        Matrix4f toCamera = new Matrix4f(pose.last().pose());
        float k = GUN_SCALE / 16.0F;
        Vector3f rightHand = toCamera.transformPosition(
                new Vector3f(RIGHT_HAND_LOCAL).mul(k), new Vector3f());
        Vector3f leftLocal = new Vector3f(LEFT_HAND_LOCAL);
        leftLocal.add(0.0F, -reload * 3.0F, 0.0F);
        Vector3f leftHand = toCamera.transformPosition(leftLocal.mul(k), new Vector3f());

        pose.scale(GUN_SCALE, GUN_SCALE, GUN_SCALE);
        mc.getItemRenderer().renderStatic(player, held, ItemDisplayContext.NONE, false,
                pose, buffer, mc.level, light, OverlayTexture.NO_OVERLAY, player.getId());
        pose.popPose();

        PlayerRenderer renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(player);
        renderArm(pose, buffer, light, player, renderer, true, SHOULDER_RIGHT, rightHand);
        renderArm(pose, buffer, light, player, renderer, false, SHOULDER_LEFT, leftHand);
    }

    /** Draws an arm from the shoulder to the hand; the arm is stretched to the needed length. */
    private static void renderArm(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player,
                                  PlayerRenderer renderer, boolean right, Vector3f shoulder, Vector3f hand) {
        PlayerModel<AbstractClientPlayer> model = renderer.getModel();
        ModelPart arm = right ? model.rightArm : model.leftArm;
        ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;

        Vector3f dir = new Vector3f(hand).sub(shoulder);
        float length = dir.length();
        if (length < 1.0E-4F) {
            return;
        }
        dir.div(length);

        arm.setPos(0.0F, 0.0F, 0.0F);
        arm.xRot = 0.0F;
        arm.yRot = 0.0F;
        arm.zRot = 0.0F;
        arm.visible = true;
        sleeve.setPos(0.0F, 0.0F, 0.0F);
        sleeve.xRot = 0.0F;
        sleeve.yRot = 0.0F;
        sleeve.zRot = 0.0F;
        sleeve.visible = true;

        ResourceLocation skin = player.getSkinTextureLocation();
        pose.pushPose();
        pose.translate(shoulder.x, shoulder.y, shoulder.z);
        // the arm model hangs along +Y: turn it towards the hand
        pose.mulPose(new Quaternionf().rotationTo(0.0F, 1.0F, 0.0F, dir.x, dir.y, dir.z));
        pose.scale(1.0F, length / ARM_LENGTH, 1.0F);
        pose.translate((right ? 1.0F : -1.0F) / 16.0F, 0.0F, 0.0F);
        arm.render(pose, buffer.getBuffer(RenderType.entitySolid(skin)), light, OverlayTexture.NO_OVERLAY);
        sleeve.render(pose, buffer.getBuffer(RenderType.entityTranslucent(skin)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
