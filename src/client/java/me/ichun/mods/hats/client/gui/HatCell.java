package me.ichun.mods.hats.client.gui;

import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.client.render.WornHat;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * A hat (or an accessory) in a list.
 */
public class HatCell
{
    public static final int WIDTH = 50;
    public static final int HEIGHT = 70;

    private static final String HAMBURGER = "\u2261"; //"≡"
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("widget/button_highlighted");
    private static final Identifier BUTTON_DISABLED = Identifier.withDefaultNamespace("widget/button_disabled");
    private static final Identifier TEX_FAVOURITE = Hats.id("textures/icon/favourite.png");

    public final HatsSavedData.HatPart origin; //the whole hat
    public final HatsSavedData.HatPart level; //the part of the hat this is about. Is the origin, or one of its accessories.
    public final boolean disabled;
    public final boolean catalogue; //only to be looked at

    public boolean selected;
    public boolean hasConflict;
    public int x;
    public int y;
    public int width = WIDTH;

    public HatCell(HatsSavedData.HatPart origin, HatsSavedData.HatPart level, boolean catalogue)
    {
        this.origin = origin;
        this.level = level;
        this.catalogue = catalogue;
        this.disabled = !catalogue && isOutOfStock();
    }

    private boolean isOutOfStock()
    {
        return level.count <= 0 && HatHandler.useInventory(Minecraft.getInstance().player);
    }

    public boolean isUsable()
    {
        return !disabled && !hasConflict;
    }

    public boolean isOver(double mouseX, double mouseY)
    {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + HEIGHT;
    }

    public boolean isOverHamburger(double mouseX, double mouseY)
    {
        return !catalogue && mouseX >= x && mouseX < x + 13 && mouseY >= y && mouseY < y + 13;
    }

    public static boolean isUndiscovered(HatsSavedData.HatPart part)
    {
        return part.count == 0 && part.hsbiser[0] == 0F && part.hsbiser[1] == 0F && part.hsbiser[2] == 1F;
    }

    public void extract(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, boolean hatOnly)
    {
        boolean hover = !catalogue && isOver(mouseX, mouseY);
        int x1 = x + width;
        int y1 = y + HEIGHT;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, !isUsable() || catalogue ? BUTTON_DISABLED : hover ? BUTTON_HIGHLIGHTED : BUTTON, x, y, width, HEIGHT);
        if(selected)
        {
            graphics.fill(x + 1, y + 1, x1 - 1, y1 - 1, 0xaa3f7f3f);
        }

        HatsSavedData.HatPart part = origin;
        if(!level.isShowing || !origin.isShowing)
        {
            boolean isShowing = level.isShowing;
            level.isShowing = true;
            part = origin.createCopy();
            part.isShowing = true;
            level.isShowing = isShowing;
        }
        extractHat(graphics, part, hatOnly);

        if(hasConflict)
        {
            graphics.fill(x + 1, y + 1, x1 - 1, y1 - 1, 0x40ff0000);
        }
        if(disabled || catalogue && isUndiscovered(level))
        {
            graphics.fill(x + 1, y + 1, x1 - 1, y1 - 1, 0x78000000);
        }

        int textColour = selected ? 0xffffffff : 0xffe0e0e0;
        int nameLength = HEIGHT - 6;
        if(!HatsClient.config.disableHatNameRenderInHatSelector)
        {
            graphics.fill(x1 - 10, y + 1, x1 - 1, y1 - 1, 0x96000000);
        }

        if(!catalogue)
        {
            int iconX = x1 - 9;
            if(level.hasFavourite())
            {
                graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_FAVOURITE, iconX, y + 2, 0F, 0F, 7, 7, 15, 14, 15, 14, level.isFavourite ? 0xffffffff : 0xff00ffff);
                iconX -= 10;
                nameLength = HEIGHT - 14;
            }
            if(level.hasNew())
            {
                graphics.text(font, "!", iconX + 3, y + 2, 0xffffffa0);
                nameLength = HEIGHT - 14;
            }
        }

        if(!HatsClient.config.disableHatNameRenderInHatSelector)
        {
            HatInfo info = HatResourceHandler.getInfo(origin);
            String name = info != null ? info.getDisplayNameFor(level.name) : level.name;
            if(font.width(name) > nameLength * 2)
            {
                name = font.plainSubstrByWidth(name, nameLength * 2 - font.width("...")) + "...";
            }
            graphics.pose().pushMatrix();
            graphics.pose().translate(x1 - 7.5F, y1 - 3F);
            graphics.pose().rotate(-Mth.HALF_PI);
            graphics.pose().scale(0.5F, 0.5F);
            graphics.text(font, name, 0, 0, textColour);
            graphics.pose().popMatrix();
        }

        if(!catalogue)
        {
            if(HatHandler.useInventory(Minecraft.getInstance().player))
            {
                graphics.pose().pushMatrix();
                graphics.pose().translate(x + 3F, y1 - 6F);
                graphics.pose().scale(0.5F, 0.5F);
                graphics.text(font, String.format("x%,d", level.count), 0, 0, level.count <= 0 ? 0xffff5555 : textColour);
                graphics.pose().popMatrix();
            }

            if(isUsable())
            {
                if(hover)
                {
                    graphics.text(font, HAMBURGER, x + 3, y + 2, isOverHamburger(mouseX, mouseY) ? 0xffffffa0 : 0xffe0e0e0);
                }
                else if(level.hasUnlockedAccessory())
                {
                    graphics.text(font, "+", x + 3, y + 2, 0xffe0e0e0);
                }
            }
        }
    }

    private void extractHat(GuiGraphicsExtractor graphics, HatsSavedData.HatPart part, boolean hatOnly)
    {
        int x0 = x + 1;
        int y0 = y + 1;
        int x1 = x + width - 1;
        int y1 = y + HEIGHT - 1;

        LocalPlayer player = Minecraft.getInstance().player;
        if(hatOnly || HatsClient.config.invisibleEntityInHatSelector)
        {
            GuiHatsRenderState.submitHat(graphics, part, x0, y0, x1, y1, 40F, 200F);
            return;
        }

        EntityRenderState state = createState(player, part);
        if(state instanceof LivingEntityRenderState living)
        {
            living.bodyRot = 190F;
            living.yRot = 10F;
            living.xRot = -5F;
        }
        GuiHatsRenderState.submitEntity(graphics, state, x0, y0, x1, y1, 44F, 0F, state.eyeHeight + 0.4F, new Quaternionf());
    }

    /**
     * The player as seen in a gui, wearing the hat.
     */
    static EntityRenderState createState(LocalPlayer player, HatsSavedData.HatPart part)
    {
        EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player).createRenderState(player, 1F);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        if(state instanceof LivingEntityRenderState living)
        {
            living.scale = 1F;
        }
        state.setData(WornHat.KEY, part.isAHat() ? new WornHat(part, player.getType(), true, true) : null);
        return state;
    }

    public List<FormattedCharSequence> getTooltip(Font font)
    {
        List<FormattedCharSequence> tooltip = new ArrayList<>();
        HatInfo info = HatResourceHandler.getInfo(origin);
        HatInfo levelInfo = info != null ? info.getInfoFor(level.name) : null;
        if(levelInfo == null)
        {
            return tooltip;
        }

        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(levelInfo.getDisplayName()));
        if(!levelInfo.project.author.isEmpty())
        {
            lines.add(Component.translatable("hats.gui.tooltip.author", levelInfo.project.author).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("hats.gui.tooltip.rarity", Component.literal(levelInfo.getRarity().toString()).withStyle(levelInfo.getRarity().getColour())).withStyle(ChatFormatting.GRAY));
        if(isUndiscovered(level))
        {
            lines.add(Component.translatable("hats.gui.tooltip.notUnlocked").withStyle(ChatFormatting.RED));
        }
        if(levelInfo.description != null && !levelInfo.description.isEmpty())
        {
            lines.add(Component.empty());
            lines.add(Component.literal(levelInfo.description));
        }
        if(HatHandler.clientServerHasMod)
        {
            lines.add(Component.empty());
            lines.add(Component.translatable("hats.gui.tooltip.worth", info.getWorthFor(levelInfo.name, 0)).withStyle(ChatFormatting.GRAY));
        }

        for(Component line : lines)
        {
            if(line.getString().isEmpty())
            {
                tooltip.add(FormattedCharSequence.EMPTY);
            }
            else
            {
                tooltip.addAll(font.split(line, 200));
            }
        }
        return tooltip;
    }
}
