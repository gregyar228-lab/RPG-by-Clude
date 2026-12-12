package com.rpgmod.client;

import com.rpgmod.RpgMod;
import com.rpgmod.item.RpgItem;
import com.rpgmod.network.AimPacket;
import com.rpgmod.network.ModNetwork;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Right mouse button (hold) = aim (zoom, slower, steadier). Left mouse button = fire. */
@Mod.EventBusSubscriber(modid = RpgMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class AimEvents {
    private static boolean sentAiming;

    private static boolean holdingRifle(Minecraft mc) {
        return mc.player != null && mc.player.getMainHandItem().getItem() instanceof RpgItem;
    }

    private static boolean rawDown(Minecraft mc, KeyMapping mapping) {
        long window = mc.getWindow().getWindow();
        InputConstants.Key key = mapping.getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return InputConstants.isKeyDown(window, key.getValue());
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (event.phase == TickEvent.Phase.START) {
            // Runs before the game handles the keys: the use key (RMB) only aims, it never "uses" the launcher.
            if (holdingRifle(mc)) {
                RpgClientState.aiming = mc.screen == null && rawDown(mc, mc.options.keyUse)
                        && !RpgItem.isReloading(player.getMainHandItem());
                mc.options.keyUse.setDown(false);
                while (mc.options.keyUse.consumeClick()) {
                    // swallow
                }
                if (RpgClientState.aiming && player.isSprinting()) {
                    player.setSprinting(false);
                }
            } else {
                RpgClientState.aiming = false;
            }
            return;
        }
        RpgClientState.tick();
        if (RpgClientState.aiming != sentAiming) {
            sentAiming = RpgClientState.aiming;
            if (player != null) {
                ModNetwork.CHANNEL.sendToServer(new AimPacket(sentAiming));
            }
        }
    }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!holdingRifle(mc)) {
            return;
        }
        if (event.isAttack()) {
            // LMB: no digging or punching, fire the rocket instead (the normal "use" path, sent to the server).
            event.setCanceled(true);
            event.setSwingHand(false);
            if (mc.screen == null && mc.gameMode != null && mc.player != null) {
                mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            }
        } else if (event.isUseItem()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov() || !holdingRifle(Minecraft.getInstance())) {
            return;
        }
        float aim = RpgClientState.aim((float) event.getPartialTick());
        event.setFOV(event.getFOV() * (1.0F - 0.55F * aim));
    }

    @SubscribeEvent
    public static void onMovement(MovementInputUpdateEvent event) {
        if (RpgClientState.aim > 0.5F) {
            event.getInput().forwardImpulse *= 0.5F;
            event.getInput().leftImpulse *= 0.5F;
        }
    }

    @SubscribeEvent
    public static void onCrosshair(RenderGuiOverlayEvent.Pre event) {
        if (event.getOverlay() == VanillaGuiOverlay.CROSSHAIR.type() && holdingRifle(Minecraft.getInstance())
                && RpgClientState.aim > 0.3F) {
            event.setCanceled(true);
        }
    }
}
