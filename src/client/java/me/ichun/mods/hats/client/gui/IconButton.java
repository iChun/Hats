package me.ichun.mods.hats.client.gui;

import me.ichun.mods.hats.common.Hats;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class IconButton extends Button
{
    private final Identifier texture;
    private final int texWidth;
    private final int texHeight;
    public boolean highlighted; //for toggles

    public IconButton(int x, int y, int size, String icon, int texWidth, int texHeight, Component tooltip, OnPress onPress)
    {
        super(x, y, size, size, tooltip, onPress, DEFAULT_NARRATION);
        this.texture = Hats.id("textures/icon/" + icon + ".png");
        this.texWidth = texWidth;
        this.texHeight = texHeight;
        setTooltip(Tooltip.create(tooltip));
    }

    public IconButton(int x, int y, int size, String icon, Component tooltip, OnPress onPress)
    {
        this(x, y, size, icon, 16, 16, tooltip, onPress);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        extractDefaultSprite(graphics);
        if(highlighted)
        {
            graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, 0xaa3f7f3f);
        }
        int w = Math.min(texWidth, getWidth() - 4);
        int h = Math.min(texHeight, getHeight() - 4);
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, getX() + (getWidth() - w) / 2, getY() + (getHeight() - h) / 2, 0F, 0F, w, h, texWidth, texHeight, texWidth, texHeight, active ? 0xffffffff : 0xff606060);
    }
}
