package me.ichun.mods.hats.client.gui;

import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.common.hats.sort.HatSorter;
import me.ichun.mods.hats.common.hats.sort.SortHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

public class ScreenHatSorter extends Screen
{
    private static final int ROW_HEIGHT = 18;

    private enum State
    {
        DISABLED("cancel", "hats.gui.window.sorter.disabled"),
        ENABLED("confirm", "hats.gui.window.sorter.enabled"),
        INVERSE("reload", "hats.gui.window.sorter.enabledInverse");

        private final String icon;
        private final String key;

        State(String icon, String key)
        {
            this.icon = icon;
            this.key = key;
        }
    }

    private static class Row
    {
        private final String type;
        private State state;

        private Row(String type, State state)
        {
            this.type = type;
            this.state = state;
        }
    }

    private final Screen parent;
    private final List<Row> filters = new ArrayList<>();
    private final List<Row> sorters = new ArrayList<>();
    private int dragged = -1; //the sorter we're moving

    public ScreenHatSorter(Screen parent)
    {
        super(Component.translatable("hats.gui.window.sorter.title"));
        this.parent = parent;

        for(HatSorter sorter : HatsClient.config.filterSorters)
        {
            (sorter.isFilter() ? filters : sorters).add(new Row(sorter.type(), sorter.isInverse ? State.INVERSE : State.ENABLED));
        }
        for(String type : new TreeSet<>(SortHandler.SORTERS.keySet()))
        {
            List<Row> rows = SortHandler.SORTERS.get(type).get().isFilter() ? filters : sorters;
            if(rows.stream().noneMatch(row -> row.type.equals(type)))
            {
                rows.add(new Row(type, State.DISABLED));
            }
        }
    }

    private int rowWidth()
    {
        return Math.min(180, (width - 30) / 2);
    }

    private int filtersX()
    {
        return width / 2 - 5 - rowWidth();
    }

    private int sortersX()
    {
        return width / 2 + 5;
    }

    @Override
    protected void init()
    {
        addRows(filters, filtersX());
        addRows(sorters, sortersX());

        Button tip = Button.builder(Component.literal("?"), btn -> {}).bounds(filtersX(), height - 28, 20, 20).tooltip(Tooltip.create(Component.translatable("hats.gui.window.sorter.dragTip"))).build();
        addRenderableWidget(tip);
        addRenderableWidget(Button.builder(CommonComponents.GUI_OK, btn -> {
            List<String> config = new ArrayList<>();
            filters.forEach(row -> addToConfig(config, row));
            sorters.forEach(row -> addToConfig(config, row));
            HatsClient.config.filterSorterConfig = config;
            HatsClient.config.onConfigLoaded();
            HatsClient.config.save();
            onClose();
        }).bounds(sortersX() + rowWidth() - 125, height - 28, 60, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, btn -> onClose()).bounds(sortersX() + rowWidth() - 60, height - 28, 60, 20).build());
    }

    private static void addToConfig(List<String> config, Row row)
    {
        if(row.state != State.DISABLED)
        {
            config.add(row.state == State.INVERSE ? row.type + ":inverse" : row.type);
        }
    }

    private void addRows(List<Row> rows, int x)
    {
        for(int i = 0; i < rows.size(); i++)
        {
            Row row = rows.get(i);
            for(State state : State.values())
            {
                IconButton button = new IconButton(x + rowWidth() - 15 * (State.values().length - state.ordinal()), rowY(i) + 1, 14, state.icon, Component.translatable(state.key), btn -> {
                    row.state = state;
                    rebuildWidgets();
                });
                button.highlighted = row.state == state;
                addRenderableWidget(button);
            }
        }
    }

    private int rowY(int row)
    {
        return 42 + row * ROW_HEIGHT;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        extractTransparentBackground(graphics);
        graphics.centeredText(font, title, width / 2, 10, 0xffffffff);
        extractRows(graphics, filters, filtersX(), "hats.gui.window.sorter.filters", -1);
        extractRows(graphics, sorters, sortersX(), "hats.gui.window.sorter.sorters", dragged);
    }

    private void extractRows(GuiGraphicsExtractor graphics, List<Row> rows, int x, String key, int highlighted)
    {
        graphics.text(font, Component.translatable(key), x, 28, 0xffffffff);
        for(int i = 0; i < rows.size(); i++)
        {
            Row row = rows.get(i);
            int y = rowY(i);
            graphics.fill(x, y, x + rowWidth(), y + ROW_HEIGHT - 2, i == highlighted ? 0xc0505050 : 0xc0202020);
            graphics.text(font, font.plainSubstrByWidth(Component.translatable("hats.gui.sorter." + row.type + ".name").getString(), rowWidth() - 52), x + 4, y + 4, row.state == State.DISABLED ? 0xff808080 : 0xffffffff);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if(super.mouseClicked(event, doubleClick))
        {
            return true;
        }
        int row = (int)Math.floor((event.y() - rowY(0)) / ROW_HEIGHT);
        if(event.x() >= sortersX() && event.x() < sortersX() + rowWidth() && row >= 0 && row < sorters.size())
        {
            dragged = row;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        if(dragged >= 0)
        {
            int row = Math.clamp((int)Math.floor((event.y() - rowY(0)) / ROW_HEIGHT), 0, sorters.size() - 1);
            while(dragged != row)
            {
                int next = dragged + Integer.signum(row - dragged);
                Collections.swap(sorters, dragged, next);
                dragged = next;
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        if(dragged >= 0)
        {
            dragged = -1;
            rebuildWidgets();
            return true;
        }
        return super.mouseReleased(event);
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
