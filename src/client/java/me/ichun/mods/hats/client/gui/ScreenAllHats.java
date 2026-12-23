package me.ichun.mods.hats.client.gui;

import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.hats.sort.SortHandler;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows every hat with each of its accessories, and how many of these have been found.
 */
public class ScreenAllHats extends Screen
{
    private final Screen parent;
    private final HatGrid grid = new HatGrid();
    private final int found;

    public ScreenAllHats(Screen parent, List<HatsSavedData.HatPart> source)
    {
        super(Component.translatable("hats.gui.window.allHats.title"));
        this.parent = parent;

        SortHandler.sort(HatsClient.config.filterSorters, source, false);
        List<HatCell> cells = new ArrayList<>();
        for(HatsSavedData.HatPart hatPart : source)
        {
            HatInfo info = HatResourceHandler.getInfo(hatPart);
            if(info != null && info.contributorUUID == null)
            {
                hatPart.hideAll();
                addHat(cells, hatPart, List.of(hatPart));
            }
        }
        grid.setCells(cells);
        found = (int)cells.stream().filter(cell -> !HatCell.isUndiscovered(cell.level)).count();
    }

    //the last one in the path is the one we want to see
    private static void addHat(List<HatCell> cells, HatsSavedData.HatPart origin, List<HatsSavedData.HatPart> path)
    {
        path.forEach(part -> part.isShowing = true);
        HatsSavedData.HatPart level = path.getLast();
        if(!HatCell.isUndiscovered(level))
        {
            level.colouriser = new float[4];
            level.hsbiser = new float[3];
        }
        HatsSavedData.HatPart copy = origin.createCopy();
        cells.add(new HatCell(copy, copy.get(level), true));

        for(HatsSavedData.HatPart accessory : level.hatParts)
        {
            List<HatsSavedData.HatPart> accessoryPath = new ArrayList<>(path);
            accessoryPath.add(accessory);
            addHat(cells, origin, accessoryPath);
            accessory.isShowing = false;
        }
    }

    @Override
    protected void init()
    {
        grid.setArea(10, 24, width - 20, height - 58);
        addRenderableWidget(Button.builder(CommonComponents.GUI_OK, btn -> onClose()).bounds(width - 70, height - 27, 60, 20).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        extractTransparentBackground(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.centeredText(font, title, width / 2, 9, 0xffffffff);
        grid.extract(graphics, font, mouseX, mouseY, false);

        int total = grid.cells().size();
        float progress = total == 0 ? 0F : found / (float)total;
        int x1 = width - 80;
        int y = height - 25;
        graphics.fill(10, y, x1, y + 16, 0xff000000);
        graphics.fill(11, y + 1, 11 + (int)((x1 - 12) * progress), y + 15, 0xff3f7f3f);
        graphics.outline(10, y, x1 - 10, 16, 0xff808080);
        graphics.text(font, String.format("%.2f%%", progress * 100F), 15, y + 4, 0xffffffff);
        Component count = Component.translatable("hats.gui.window.allHats.hatsOutOf", found, total);
        graphics.text(font, count, x1 - 5 - font.width(count), y + 4, 0xffffffff);

        HatCell hovered = grid.cellAt(mouseX, mouseY);
        if(hovered != null)
        {
            graphics.setTooltipForNextFrame(font, hovered.getTooltip(font), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        return super.mouseClicked(event, doubleClick) || grid.mouseClicked(event.x(), event.y());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        return grid.mouseDragged(event.y()) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        grid.mouseReleased();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        grid.mouseScrolled(scrollY);
        return true;
    }

    @Override
    public void onClose()
    {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }
}
