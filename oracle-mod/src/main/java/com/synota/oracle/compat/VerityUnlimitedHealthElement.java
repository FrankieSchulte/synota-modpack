package com.synota.oracle.compat;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec2;
import snownee.jade.api.JadeIds;
import snownee.jade.api.ui.Element;
import snownee.jade.api.ui.IElement;

/**
 * Client-only Jade UI element rendering a vanilla 1.21.1 red heart sprite followed by {@code ∞ / ∞}.
 * Kept in its own class so {@link VerityJadePlugin} can be scanned safely on dedicated servers.
 */
final class VerityUnlimitedHealthElement extends Element {
    private static final ResourceLocation HEART_CONTAINER_SPRITE =
            ResourceLocation.withDefaultNamespace("hud/heart/container");
    private static final ResourceLocation HEART_FULL_SPRITE =
            ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final String LABEL = "\u221E / \u221E";

    private VerityUnlimitedHealthElement() {
    }

    static IElement create() {
        return new VerityUnlimitedHealthElement().tag(JadeIds.MC_ENTITY_HEALTH);
    }

    @Override
    public Vec2 getSize() {
        Font font = Minecraft.getInstance().font;
        return new Vec2(12.0f + font.width(LABEL), 10.0f);
    }

    @Override
    public void render(GuiGraphics graphics, float x, float y, float maxX, float maxY) {
        int ix = Math.round(x);
        int iy = Math.round(y);
        RenderSystem.enableBlend();
        graphics.blitSprite(HEART_CONTAINER_SPRITE, ix, iy, 9, 9);
        graphics.blitSprite(HEART_FULL_SPRITE, ix, iy, 9, 9);
        RenderSystem.disableBlend();

        Font font = Minecraft.getInstance().font;
        graphics.drawString(font, LABEL, ix + 12, iy + 1, 0xFFFFFF, true);
    }

    @Override
    public String getMessage() {
        return "Unlimited HP";
    }
}
