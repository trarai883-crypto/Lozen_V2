package com.lozen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.GuiGraphics;
import java.util.ArrayDeque;

public class LozenClient implements ClientModInitializer {
    private boolean boost;

    // Your settings from before the boost
    private ParticleStatus particles;
    private CloudStatus clouds;
    private boolean shadows;
    private double entityDistance;
    private int renderDistance;

    private Integer normalFov; // not null while zooming
    private final ArrayDeque<Long> leftClicks = new ArrayDeque<>();
    private final ArrayDeque<Long> rightClicks = new ArrayDeque<>();
    private boolean leftWasDown;
    private boolean rightWasDown;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("lozen", "main"));
        KeyMapping key = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.lozen.boost", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, category));

        KeyMapping zoom = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.lozen.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (zoom.isDown() && normalFov == null) {
                normalFov = mc.options.fov().get();
                mc.options.fov().set(30);
            } else if (!zoom.isDown()) {
                stopZoom(mc);
            }
            while (key.consumeClick()) toggle(mc);
        });

        // Put your settings back when the game closes
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            stopZoom(mc);
            if (boost) toggle(mc);
            mc.options.save();
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("lozen", "hud"), (graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            String text = "Lozen | " + mc.getFps() + " FPS" + (boost ? " | BOOST" : "");
            graphics.drawString(mc.font, text, 4, 4, 0xFF55FFFF, true);

            long window = mc.getWindow().handle();
            boolean left = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            boolean right = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
            long now = System.currentTimeMillis();
            if (mc.screen == null) {
                if (left && !leftWasDown) leftClicks.add(now);
                if (right && !rightWasDown) rightClicks.add(now);
            }
            leftWasDown = left;
            rightWasDown = right;
            while (!leftClicks.isEmpty() && now - leftClicks.peek() > 1000) leftClicks.poll();
            while (!rightClicks.isEmpty() && now - rightClicks.peek() > 1000) rightClicks.poll();

            Options o = mc.options;
            box(graphics, mc, "W", 26, 18, 20, o.keyUp.isDown());
            box(graphics, mc, "A", 4, 40, 20, o.keyLeft.isDown());
            box(graphics, mc, "S", 26, 40, 20, o.keyDown.isDown());
            box(graphics, mc, "D", 48, 40, 20, o.keyRight.isDown());
            box(graphics, mc, "LMB " + leftClicks.size(), 4, 62, 31, left);
            box(graphics, mc, "RMB " + rightClicks.size(), 37, 62, 31, right);
        });
    }

    private void stopZoom(Minecraft mc) {
        if (normalFov != null) {
            mc.options.fov().set(normalFov);
            normalFov = null;
        }
    }

    private void box(GuiGraphics g, Minecraft mc, String label, int x, int y, int width, boolean pressed) {
        g.fill(x, y, x + width, y + 20, pressed ? 0xC0FFFFFF : 0x80000000);
        g.drawString(mc.font, label, x + (width - mc.font.width(label)) / 2, y + 6,
                pressed ? 0xFF000000 : 0xFFFFFFFF, false);
    }

    private void toggle(Minecraft mc) {
        Options o = mc.options;
        boost = !boost;
        if (boost) {
            particles = o.particles().get();
            clouds = o.cloudStatus().get();
            shadows = o.entityShadows().get();
            entityDistance = o.entityDistanceScaling().get();
            renderDistance = o.renderDistance().get();

            o.particles().set(ParticleStatus.MINIMAL);
            o.cloudStatus().set(CloudStatus.OFF);
            o.entityShadows().set(false);
            o.entityDistanceScaling().set(0.5);
            o.renderDistance().set(Math.min(renderDistance, 8));
        } else {
            o.particles().set(particles);
            o.cloudStatus().set(clouds);
            o.entityShadows().set(shadows);
            o.entityDistanceScaling().set(entityDistance);
            o.renderDistance().set(renderDistance);
        }
        if (mc.player != null) {
            mc.player.displayClientMessage(
                    Component.literal("FPS Boost: " + (boost ? "ON" : "OFF")), true);
        }
    }
}
