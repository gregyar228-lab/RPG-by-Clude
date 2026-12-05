package com.rpgmod.client;

import com.rpgmod.RpgMod;
import com.rpgmod.item.RpgItem;
import com.rpgmod.network.ModNetwork;
import com.rpgmod.network.ReloadPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RpgMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientForgeEvents {

    /** R: ask the server to reload the rifle in the main hand. */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        while (ClientModEvents.RELOAD_KEY.consumeClick()) {
            if (player != null && mc.screen == null && player.getMainHandItem().getItem() instanceof RpgItem) {
                ModNetwork.CHANNEL.sendToServer(new ReloadPacket());
            }
        }
    }

    /**
     * Two-handed hold: while a player has the rifle in the main hand, both arms are raised in the
     * same pose as when holding a crossbow (the model of the launcher is turned to match, see akm.json).
     * This runs after the vanilla arm pose was chosen and before the model is animated.
     */
    @SubscribeEvent
    public static void onRenderLivingPre(RenderLivingEvent.Pre<?, ?> event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!(event.getRenderer().getModel() instanceof HumanoidModel<?> model)) {
            return;
        }
        if (!(player.getMainHandItem().getItem() instanceof RpgItem)) {
            return;
        }
        if (player.getMainArm() == HumanoidArm.RIGHT) {
            model.rightArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
        } else {
            model.leftArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
        }
    }

    /** Ammo counter in the bottom right corner while holding the rifle. */
    @SubscribeEvent
    public static void onOverlayPost(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof RpgItem)) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int width = event.getWindow().getGuiScaledWidth();
        int height = event.getWindow().getGuiScaledHeight();

        int ammo = RpgItem.getAmmo(stack);
        int reserve = RpgItem.countRockets(player);

        graphics.drawString(mc.font, Component.translatable("hud.rpgmod.name"), width - 92, height - 52, 0xFFB0B0B0);
        int color = ammo <= 0 ? 0xFFFF5050 : 0xFFFFFFFF;
        graphics.drawString(mc.font, Component.translatable("hud.rpgmod.ammo", ammo, reserve), width - 92, height - 42, color);
        if (RpgItem.isReloading(stack)) {
            graphics.drawString(mc.font, Component.translatable("hud.rpgmod.reloading"), width - 92, height - 32, 0xFFFFD040);
        } else if (ammo <= 0) {
            graphics.drawString(mc.font, Component.translatable("hud.rpgmod.empty"), width - 92, height - 32, 0xFFFF5050);
        }
    }
}
