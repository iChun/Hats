package me.ichun.mods.hats.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A scrollable list of hats.
 */
public class HatGrid
{
    private static final int PADDING = 3;
    private static final int SCROLL_BAR_WIDTH = 6;

    private int x;
    private int y;
    private int width;
    private int height;

    private List<HatCell> cells = List.of();
    private int contentHeight;
    private double scroll; //in pixels
    private boolean draggingBar;

    public void setArea(int x, int y, int width, int height)
    {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        align();
    }

    public void setCells(List<HatCell> cells)
    {
        this.cells = cells;
        align();
    }

    public List<HatCell> cells()
    {
        return cells;
    }

    public void resetScroll()
    {
        scroll = 0D;
        align();
    }

    public void scrollToSelected()
    {
        for(HatCell cell : cells)
        {
            if(cell.selected)
            {
                scroll += cell.y - y - PADDING;
                align();
                break;
            }
        }
    }

    private int maxScroll()
    {
        return Math.max(0, contentHeight - height);
    }

    private void align()
    {
        int usable = width - PADDING - SCROLL_BAR_WIDTH - 2;
        int perRow = Math.max(1, usable / (HatCell.WIDTH + PADDING));
        int cellWidth = Math.min(HatCell.WIDTH + 25, usable / perRow - PADDING);
        contentHeight = Mth.positiveCeilDiv(cells.size(), perRow) * (HatCell.HEIGHT + PADDING) + PADDING;
        scroll = Mth.clamp(scroll, 0D, maxScroll());

        for(int i = 0; i < cells.size(); i++)
        {
            HatCell cell = cells.get(i);
            cell.x = x + PADDING + (i % perRow) * (cellWidth + PADDING);
            cell.y = y + PADDING + (i / perRow) * (HatCell.HEIGHT + PADDING) - (int)scroll;
            cell.width = cellWidth;
        }
    }

    public boolean isOver(double mouseX, double mouseY)
    {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public @Nullable HatCell cellAt(double mouseX, double mouseY)
    {
        if(isOver(mouseX, mouseY))
        {
            for(HatCell cell : cells)
            {
                if(cell.isOver(mouseX, mouseY))
                {
                    return cell;
                }
            }
        }
        return null;
    }

    public void extract(GuiGraphicsExtractor graphics, Font font, int mouseX, int mouseY, boolean hatOnly)
    {
        graphics.fill(x, y, x + width, y + height, 0x80000000);
        graphics.outline(x - 1, y - 1, width + 2, height + 2, 0xff555555);

        graphics.enableScissor(x, y, x + width, y + height);
        for(HatCell cell : cells)
        {
            if(cell.y + HatCell.HEIGHT > y && cell.y < y + height)
            {
                cell.extract(graphics, font, isOver(mouseX, mouseY) ? mouseX : -1, mouseY, hatOnly);
            }
        }
        graphics.disableScissor();

        if(maxScroll() > 0)
        {
            int barX = x + width - SCROLL_BAR_WIDTH;
            int barY = y + (int)((height - barHeight()) * scroll / maxScroll());
            graphics.fill(barX, y, x + width, y + height, 0xff000000);
            graphics.fill(barX, barY, x + width, barY + barHeight(), 0xff808080);
            graphics.fill(barX, barY, x + width - 1, barY + barHeight() - 1, 0xffc0c0c0);
        }
    }

    private int barHeight()
    {
        return Mth.clamp(height * height / contentHeight, 16, height);
    }

    public boolean mouseClicked(double mouseX, double mouseY)
    {
        draggingBar = maxScroll() > 0 && isOver(mouseX, mouseY) && mouseX >= x + width - SCROLL_BAR_WIDTH;
        if(draggingBar)
        {
            mouseDragged(mouseY);
        }
        return draggingBar;
    }

    public boolean mouseDragged(double mouseY)
    {
        if(draggingBar)
        {
            scroll = (mouseY - y - barHeight() / 2D) / Math.max(1, height - barHeight()) * maxScroll();
            align();
        }
        return draggingBar;
    }

    public void mouseReleased()
    {
        draggingBar = false;
    }

    public void mouseScrolled(double amount)
    {
        scroll -= amount * (HatCell.HEIGHT + PADDING) / 2D;
        align();
    }
}
