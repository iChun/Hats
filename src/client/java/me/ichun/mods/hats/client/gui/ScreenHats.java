package me.ichun.mods.hats.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.client.core.EventHandlerClient;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.hats.sort.SortHandler;
import me.ichun.mods.hats.common.item.ItemHatLauncher;
import me.ichun.mods.hats.common.network.Payloads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Where the player picks and customises hats, for themselves or for a hat launcher.
 */
public class ScreenHats extends Screen
{
    private static final Identifier TEX_SEARCH = Hats.id("textures/icon/search.png");
    private static final int MARGIN = 6;

    private enum Mode { HATS, ACCESSORIES, COLOURS }

    private record View(Mode mode, HatsSavedData.@Nullable HatPart origin, HatsSavedData.@Nullable HatPart level) {}

    private enum TutorialStep
    {
        PROMPT("hats.gui.tutorial.intro"),
        SKIPPED("hats.gui.tutorial.skip"),
        NO_HAT("hats.gui.tutorial.noHat"),
        CAMERA("hats.gui.tutorial.camera"),
        HATS_HERE("hats.gui.tutorial.hatsHere"),
        CLICK_FOR_HAT("hats.gui.tutorial.clickForHat"),
        SEARCH("hats.gui.tutorial.search"),
        BUTTONS("hats.gui.tutorial.additionalButtons"),
        CONCLUSION("hats.gui.tutorial.conclusion");

        private final String key;

        TutorialStep(String key)
        {
            this.key = key;
        }
    }

    private final ItemStack launcher; //empty if this is about our own hat
    private final List<HatsSavedData.HatPart> changedHats = new ArrayList<>(); //what we have to tell the server about. These have no count.
    private final HatGrid grid = new HatGrid();
    private final List<View> views = new ArrayList<>(List.of(new View(Mode.HATS, null, null)));

    private String search = "";
    private @Nullable EditBox searchBox;
    private @Nullable Button removeButton;
    private @Nullable Button randomButton;

    private final List<AbstractWidget> optionButtons = new ArrayList<>();

    private @Nullable TutorialStep tutorial;
    private final List<Button> tutorialButtons = new ArrayList<>();

    private int panelX;
    private int panelY;
    private int panelRight;
    private int panelBottom;

    private float viewYaw;
    private float viewPitch;
    private float viewX;
    private float viewY;
    private float viewZoom = 1F;
    private boolean draggingView;

    public ScreenHats(ItemStack launcher)
    {
        super(Component.translatable("hats.gui.selection.title"));
        this.launcher = launcher;
        if(!HatsClient.config.shownTutorial && launcher.isEmpty())
        {
            tutorial = TutorialStep.PROMPT;
        }
    }

    private boolean isLauncher()
    {
        return !launcher.isEmpty();
    }

    private View view()
    {
        return views.getLast();
    }

    //============================ hats ============================//

    private HatsSavedData.HatPart getCurrentHat()
    {
        return isLauncher() ? HatHandler.getHatPart(launcher) : HatHandler.getHatPart(minecraft.player);
    }

    ArrayList<HatsSavedData.HatPart> getHatSource()
    {
        ArrayList<HatsSavedData.HatPart> source = HatHandler.getHatSource(minecraft.player);
        HatResourceHandler.combineLists(source, new ArrayList<>(changedHats));
        return source;
    }

    private void setNewHat(HatsSavedData.@Nullable HatPart hat, boolean notify)
    {
        HatsSavedData.HatPart part = hat == null ? new HatsSavedData.HatPart() : hat.createCopy();
        if(hat != null && notify)
        {
            notifyChanged(hat);
        }

        if(isLauncher())
        {
            HatHandler.setHatPart(launcher, part);
        }
        else
        {
            HatHandler.setHatPart(minecraft.player, part);
        }
        updateButtons();
    }

    private void notifyChanged(HatsSavedData.HatPart hat)
    {
        HatsSavedData.HatPart copy = hat.createCopy();
        copy.setCountOfAllTo(0); //only the customisation is of interest. This gets added to what we have.
        changedHats.removeIf(part -> part.name.equals(copy.name));
        changedHats.add(copy);
    }

    //something in the hat has been changed
    private void onCustomised(HatsSavedData.HatPart origin)
    {
        notifyChanged(origin);
        if(getCurrentHat().name.equals(origin.name))
        {
            setNewHat(origin, false);
        }
    }

    private void updateButtons()
    {
        String current = getCurrentHat().name;
        if(removeButton != null)
        {
            removeButton.active = !current.isEmpty();
        }
        if(randomButton != null)
        {
            randomButton.active = isLauncher() ? !current.equals(ItemHatLauncher.RANDOM) : grid.cells().stream().anyMatch(HatCell::isUsable);
        }
        if(view().mode() == Mode.HATS)
        {
            grid.cells().forEach(cell -> cell.selected = cell.origin.name.equals(current));
        }
    }

    /**
     * Our inventory or the hats we've loaded have changed
     */
    public void refreshHats()
    {
        if(view().mode() == Mode.HATS)
        {
            updateList();
        }
    }

    private void updateList()
    {
        closeOptions();

        List<HatCell> cells = new ArrayList<>();
        if(view().mode() == Mode.HATS)
        {
            String query = search.toLowerCase(Locale.ROOT);
            List<HatsSavedData.HatPart> source = getHatSource();
            SortHandler.sort(HatsClient.config.filterSorters, source, query.isEmpty());

            HatsSavedData.HatPart worn = HatHandler.getHatPart(minecraft.player);
            for(HatsSavedData.HatPart part : source)
            {
                if(!query.isEmpty() && !part.has(query))
                {
                    continue;
                }
                if(isLauncher() && HatHandler.useInventory(minecraft.player))
                {
                    HatsSavedData.HatPart personalised = part.createCopy();
                    part.minusByOne(worn); //the one on our head can't go in the launcher
                    part.copyPersonalisation(personalised);
                }
                cells.add(new HatCell(part, part, false));
            }
        }
        else if(view().mode() == Mode.ACCESSORIES)
        {
            List<HatsSavedData.HatPart> accessories = new ArrayList<>(view().level().hatParts);
            SortHandler.sort(HatsClient.config.filterSorters, accessories, true);
            for(HatsSavedData.HatPart part : accessories)
            {
                HatCell cell = new HatCell(view().origin(), part, false);
                cell.selected = part.isShowing;
                cells.add(cell);
            }
        }
        grid.setCells(cells);
        updateConflicts();
        updateButtons();
    }

    //accessories can take up the same space
    private void updateConflicts()
    {
        if(view().mode() != Mode.ACCESSORIES)
        {
            return;
        }

        HatInfo info = HatResourceHandler.getInfo(view().origin());
        Set<String> layers = new HashSet<>();
        for(HatCell cell : grid.cells())
        {
            HatInfo accessory = info != null ? info.getInfoFor(cell.level.name) : null;
            if(cell.selected && accessory != null)
            {
                layers.addAll(accessory.accessoryLayer);
            }
        }
        for(HatCell cell : grid.cells())
        {
            HatInfo accessory = info != null ? info.getInfoFor(cell.level.name) : null;
            cell.hasConflict = !cell.selected && accessory != null && accessory.accessoryLayer.stream().anyMatch(layers::contains);
        }
    }

    private void onCellClicked(HatCell cell, boolean options)
    {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
        boolean wasNew = cell.level.isNew;
        cell.level.isNew = false;
        if(view().mode() == Mode.HATS)
        {
            if(cell.selected && !options)
            {
                setNewHat(null, false);
                return;
            }
            if(!cell.selected)
            {
                cell.origin.isShowing = true;
                setNewHat(cell.origin, wasNew);
            }
        }
        else if(!options || !cell.selected)
        {
            cell.selected = !cell.selected;
            cell.level.isShowing = cell.selected;
            onCustomised(cell.origin);
            updateConflicts();
        }

        if(options)
        {
            if(minecraft.hasControlDown() && cell.level.hasUnlockedAccessory())
            {
                openView(new View(Mode.ACCESSORIES, cell.origin, cell.level));
            }
            else if(minecraft.hasShiftDown())
            {
                openView(new View(Mode.COLOURS, cell.origin, cell.level));
            }
            else
            {
                openOptions(cell);
            }
        }
    }

    private void pickRandomHat()
    {
        if(isLauncher())
        {
            setNewHat(new HatsSavedData.HatPart(ItemHatLauncher.RANDOM), false);
            return;
        }

        List<HatCell> usable = grid.cells().stream().filter(HatCell::isUsable).toList();
        if(!usable.isEmpty())
        {
            HatCell cell = usable.get(minecraft.player.getRandom().nextInt(usable.size()));
            boolean notify = cell.origin.isNew;
            cell.origin.isNew = false;
            cell.origin.isShowing = true;
            if(minecraft.hasShiftDown())
            {
                cell.origin.hsbiser[0] = minecraft.player.getRandom().nextFloat();
                notify = true;
            }
            setNewHat(cell.origin, notify);
            grid.scrollToSelected();
        }
    }

    //============================ layout ============================//

    @Override
    protected void init()
    {
        panelX = width / 2;
        panelY = MARGIN;
        panelRight = width - MARGIN;
        panelBottom = height - MARGIN;

        optionButtons.clear();
        searchBox = null;
        removeButton = null;
        randomButton = null;

        switch(view().mode())
        {
            case HATS -> initHats();
            case ACCESSORIES -> initAccessories();
            case COLOURS -> initColours();
        }
        initTutorial();
    }

    private void initHats()
    {
        searchBox = new EditBox(font, panelX + 24, panelBottom - 20, panelRight - panelX - 28, 16, Component.translatable("gui.recipebook.search_hint"));
        searchBox.setValue(search);
        searchBox.setResponder(s -> {
            if(!s.equals(search))
            {
                search = s;
                grid.resetScroll();
                updateList();
            }
        });
        addRenderableWidget(searchBox);

        grid.setArea(panelX + 5, panelY + 18, panelRight - panelX - 10, panelBottom - panelY - 43);

        int x = panelX - 22;
        int y = panelY;
        removeButton = addRenderableWidget(new IconButton(x, y, 20, "cancel", Component.translatable("hats.gui.button.removeHat"), btn -> setNewHat(null, false)));
        randomButton = addRenderableWidget(new IconButton(x, y += 22, 20, "randomise", 16, 15, Component.translatable(isLauncher() ? "hats.gui.button.randomHatLauncher" : "hats.gui.button.randomHat"), btn -> pickRandomHat()));
        if(!isLauncher())
        {
            addRenderableWidget(new IconButton(x, y += 22, 20, "hat", Component.translatable("hats.gui.window.allHats.title"), btn -> minecraft.gui.setScreen(new ScreenAllHats(this, getHatSource()))));
            addRenderableWidget(new IconButton(x, y += 22, 20, "categories", Component.translatable("hats.gui.button.sortingOptions"), btn -> minecraft.gui.setScreen(new ScreenHatSorter(this))));
            addRenderableWidget(new IconButton(x, y += 22, 20, "reload", Component.translatable("hats.gui.button.hatResourceManagement"), btn -> minecraft.gui.setScreen(new ScreenHatManagement(this))));
        }
        updateList();
    }

    private void initAccessories()
    {
        grid.setArea(panelX + 5, panelY + 18, panelRight - panelX - 10, panelBottom - panelY - 47);
        addDoneButton();
        updateList();
    }

    private void initColours()
    {
        HatsSavedData.HatPart origin = view().origin();
        HatsSavedData.HatPart level = view().level();
        int x = panelX + 8;
        int w = panelRight - panelX - 16;
        int space = Math.max(11, Math.min(20, (panelBottom - panelY - 76) / 9));
        int h = space - 2;
        int y = panelY + 20;

        y += 11;
        String[] rgba = { "R", "G", "B", "A" };
        for(int i = 0; i < 4; i++)
        {
            int index = i;
            addRenderableWidget(new ValueSlider(x, y, w, h, rgba[i], 1F - level.colouriser[i], v -> {
                level.colouriser[index] = 1F - v;
                onCustomised(origin);
            }));
            y += space;
        }

        y += 13;
        String[] hsb = { "H", "S", "B" };
        for(int i = 0; i < 3; i++)
        {
            int index = i;
            addRenderableWidget(new ValueSlider(x, y, w, h, hsb[i], 1F - level.hsbiser[i], v -> {
                level.hsbiser[index] = 1F - v;
                onCustomised(origin);
            }));
            y += space;
        }

        Checkbox glint = Checkbox.builder(Component.translatable("hats.gui.button.glint"), font).pos(x, y + 2).selected(level.enchanted).onValueChange((box, value) -> {
            level.enchanted = value;
            onCustomised(origin);
        }).build();
        addRenderableWidget(glint);

        addRenderableWidget(new IconButton(panelX + 5, panelBottom - 24, 20, "reset", Component.translatable("hats.gui.button.reset"), btn -> {
            level.colouriser = new float[4];
            level.hsbiser = new float[3];
            level.enchanted = false;
            onCustomised(origin);
            rebuildWidgets();
        }));
        addDoneButton();
    }

    private void addDoneButton()
    {
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> closeView()).bounds(panelRight - 65, panelBottom - 24, 60, 20).build());
    }

    private void openView(View view)
    {
        views.add(view);
        grid.resetScroll();
        rebuildWidgets();
    }

    private void closeView()
    {
        views.removeLast();
        rebuildWidgets();
        grid.scrollToSelected();
    }

    private void openOptions(HatCell cell)
    {
        closeOptions();

        List<AbstractWidget> buttons = new ArrayList<>();
        int x = cell.x - 21;
        buttons.add(new IconButton(x, 0, 20, "colourise", Component.translatable("hats.gui.button.colourise"), btn -> openView(new View(Mode.COLOURS, cell.origin, cell.level))));
        if(cell.level.hasUnlockedAccessory())
        {
            buttons.add(new IconButton(x, 0, 20, "personalise", Component.translatable("hats.gui.button.personalise"), btn -> openView(new View(Mode.ACCESSORIES, cell.origin, cell.level))));
        }
        IconButton favourite = new IconButton(x, 0, 20, "favourite", 15, 14, Component.translatable("hats.gui.button.favouriteHat"), btn -> {
            cell.level.isFavourite = !cell.level.isFavourite;
            ((IconButton)btn).highlighted = cell.level.isFavourite;
            onCustomised(cell.origin);
        });
        favourite.highlighted = cell.level.isFavourite;
        buttons.add(favourite);

        int y = Mth.clamp(cell.y, panelY, panelBottom - buttons.size() * 21);
        for(AbstractWidget button : buttons)
        {
            button.setY(y);
            y += 21;
            addWidget(button); //we draw these ourselves, they have to be on top of the hats
            optionButtons.add(button);
        }
    }

    private void closeOptions()
    {
        optionButtons.forEach(this::removeWidget);
        optionButtons.clear();
    }

    //============================ tutorial ============================//

    public void restartTutorial()
    {
        HatsClient.config.shownTutorial = false;
        tutorial = TutorialStep.PROMPT;
    }

    private void setTutorial(@Nullable TutorialStep step)
    {
        tutorial = step;
        if(step == null)
        {
            HatsClient.config.shownTutorial = true;
            HatsClient.config.save();
        }
        else if(step == TutorialStep.NO_HAT)
        {
            search = "";
            ClientPlayNetworking.send(new Payloads.GiveHat());
        }
        initTutorial();
    }

    private void nextTutorial()
    {
        setTutorial(switch(tutorial)
        {
            case PROMPT -> HatHandler.clientServerHasMod && grid.cells().isEmpty() ? TutorialStep.NO_HAT : TutorialStep.CAMERA;
            case SKIPPED, CONCLUSION -> null;
            default -> TutorialStep.values()[tutorial.ordinal() + 1];
        });
    }

    private int[] tutorialBox() //x, y, width, height
    {
        int w = Math.min(200, width / 2 - 34);
        int h = font.wordWrapHeight(tutorialText(), w - 12) + 40;
        boolean centre = switch(tutorial)
        {
            case PROMPT, SKIPPED, NO_HAT, CONCLUSION -> true;
            default -> false;
        };
        int x = centre ? (width - w) / 2 : tutorial == TutorialStep.CAMERA ? panelX + 10 : panelX - 28 - w;
        int y = tutorial == TutorialStep.SEARCH ? height - h - MARGIN : tutorial == TutorialStep.BUTTONS ? panelY : (height - h) / 2;
        return new int[] { x, y, w, h };
    }

    private int @Nullable [] tutorialHighlight() //x0, y0, x1, y1
    {
        return switch(tutorial)
        {
            case CAMERA -> new int[] { 2, 2, panelX - 26, height - 2 };
            case HATS_HERE, CLICK_FOR_HAT -> new int[] { panelX + 3, panelY + 16, panelRight - 3, panelBottom - 23 };
            case SEARCH -> new int[] { panelX + 3, panelBottom - 22, panelRight - 2, panelBottom - 2 };
            case BUTTONS -> new int[] { panelX - 24, panelY - 2, panelX, panelY + 110 };
            default -> null;
        };
    }

    private Component tutorialText()
    {
        String key = tutorial == TutorialStep.CLICK_FOR_HAT && grid.cells().isEmpty() ? "hats.gui.tutorial.clickForHatMissing" : tutorial.key;
        return Component.literal(Component.translatable(key).getString().replace("\\n", "\n"));
    }

    private void initTutorial()
    {
        tutorialButtons.clear();
        if(tutorial == null)
        {
            return;
        }

        int[] box = tutorialBox();
        int y = box[1] + box[3] - 26;
        if(tutorial == TutorialStep.PROMPT)
        {
            int w = (box[2] - 18) / 2;
            tutorialButtons.add(Button.builder(CommonComponents.GUI_YES, btn -> nextTutorial()).bounds(box[0] + 6, y, w, 20).build());
            tutorialButtons.add(Button.builder(CommonComponents.GUI_NO, btn -> setTutorial(TutorialStep.SKIPPED)).bounds(box[0] + box[2] - 6 - w, y, w, 20).build());
        }
        else
        {
            tutorialButtons.add(Button.builder(CommonComponents.GUI_OK, btn -> nextTutorial()).bounds(box[0] + box[2] / 2 - 30, y, 60, 20).build());
        }
    }

    private void extractTutorial(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        graphics.nextStratum();
        int[] hole = tutorialHighlight();
        if(hole == null)
        {
            graphics.fill(0, 0, width, height, 0xa0000000);
        }
        else
        {
            graphics.fill(0, 0, width, hole[1], 0xa0000000);
            graphics.fill(0, hole[3], width, height, 0xa0000000);
            graphics.fill(0, hole[1], hole[0], hole[3], 0xa0000000);
            graphics.fill(hole[2], hole[1], width, hole[3], 0xa0000000);
            graphics.outline(hole[0], hole[1], hole[2] - hole[0], hole[3] - hole[1], 0xffffff55);
        }

        int[] box = tutorialBox();
        graphics.fill(box[0], box[1], box[0] + box[2], box[1] + box[3], 0xf0101010);
        graphics.outline(box[0], box[1], box[2], box[3], 0xffa0a0a0);
        graphics.textWithWordWrap(font, tutorialText(), box[0] + 6, box[1] + 7, box[2] - 12, 0xffffffff);
        tutorialButtons.forEach(button -> button.extractRenderState(graphics, mouseX, mouseY, a));
    }

    //============================ drawing ============================//

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        extractTransparentBackground(graphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        int hoverX = tutorial != null ? -1000 : mouseX; //nothing else reacts to the mouse
        extractPreview(graphics, tutorial != null ? panelX / 2 : mouseX, tutorial != null ? height / 3 : mouseY, a);

        graphics.fill(panelX, panelY, panelRight, panelBottom, 0xc0202020);
        graphics.outline(panelX, panelY, panelRight - panelX, panelBottom - panelY, 0xff808080);
        graphics.text(font, viewTitle(), panelX + 6, panelY + 6, 0xffffffff);

        super.extractRenderState(graphics, hoverX, mouseY, a);

        if(view().mode() == Mode.COLOURS)
        {
            int space = Math.max(11, Math.min(20, (panelBottom - panelY - 76) / 9));
            graphics.text(font, Component.translatable("hats.gui.button.rgb"), panelX + 8, panelY + 20, 0xffa0a0a0);
            graphics.text(font, Component.translatable("hats.gui.button.hsb"), panelX + 8, panelY + 33 + space * 4, 0xffa0a0a0);
        }
        else
        {
            if(view().mode() == Mode.HATS)
            {
                graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_SEARCH, panelX + 5, panelBottom - 20, 0F, 0F, 16, 16, 16, 16);
            }

            boolean overOptions = optionButtons.stream().anyMatch(button -> button.isMouseOver(hoverX, mouseY));
            grid.extract(graphics, font, overOptions ? -1000 : hoverX, mouseY, isLauncher());
            if(grid.cells().isEmpty())
            {
                graphics.textWithWordWrap(font, Component.translatable("hats.gui.window.hat.noHat"), panelX + 10, panelY + 24, panelRight - panelX - 20, 0xffffffff);
            }
            optionButtons.forEach(button -> button.extractRenderState(graphics, hoverX, mouseY, a));

            HatCell hovered = optionButtons.isEmpty() && tutorial == null ? grid.cellAt(mouseX, mouseY) : null;
            if(hovered != null)
            {
                graphics.setTooltipForNextFrame(font, hovered.getTooltip(font), mouseX, mouseY);
            }
        }

        if(tutorial != null)
        {
            extractTutorial(graphics, mouseX, mouseY, a);
        }
    }

    private Component viewTitle()
    {
        return switch(view().mode())
        {
            case HATS -> Component.translatable("hats.gui.window.hatsList.title");
            case ACCESSORIES -> Component.translatable("hats.gui.window.hat.personaliser");
            case COLOURS -> Component.translatable("hats.gui.window.hat.colorizer");
        };
    }

    private void extractPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        LocalPlayer player = minecraft.player;
        int right = panelX - 24;
        float centreX = right / 2F + viewX;
        float centreY = height / 2F + viewY;

        if(isLauncher())
        {
            ItemStackRenderState item = new ItemStackRenderState();
            minecraft.getItemModelResolver().updateForLiving(item, launcher, ItemDisplayContext.NONE, player);
            float scale = Math.min(right, height) * 0.5F * viewZoom;
            Quaternionf rotation = new Quaternionf().rotateX((15F + viewPitch) * Mth.DEG_TO_RAD).rotateY(((EventHandlerClient.ticks + a) * 1.5F + viewYaw) * Mth.DEG_TO_RAD);
            GuiHatsRenderState.submitItem(graphics, item, 0, 0, right, height, scale, viewX / scale, viewY / scale, rotation);
            return;
        }

        EntityRenderState state = HatCell.createState(player, HatHandler.getHatPart(player));
        float scale = height * 0.6F / Math.max(1F, state.boundingBoxHeight) * viewZoom;
        if(state instanceof LivingEntityRenderState living)
        {
            float xAngle = (float)Math.atan((centreX - mouseX) / 80F);
            float yAngle = (float)Math.atan((centreY - height * 0.2F * viewZoom - mouseY) / 80F);
            living.bodyRot = 180F + xAngle * 20F;
            living.yRot = xAngle * 20F;
            living.xRot = -yAngle * 20F;
        }
        Quaternionf rotation = new Quaternionf().rotateX(viewPitch * Mth.DEG_TO_RAD).rotateY(viewYaw * Mth.DEG_TO_RAD);
        GuiHatsRenderState.submitEntity(graphics, state, 0, 0, right, height, scale, viewX / scale, viewY / scale + state.boundingBoxHeight / 2F + 0.1F, rotation);
    }

    //============================ input ============================//

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if(tutorial != null)
        {
            for(Button button : List.copyOf(tutorialButtons))
            {
                if(button.mouseClicked(event, doubleClick))
                {
                    break;
                }
            }
            return true;
        }

        if(searchBox != null && event.button() == InputConstants.MOUSE_BUTTON_RIGHT && searchBox.isMouseOver(event.x(), event.y()))
        {
            searchBox.setValue("");
            return true;
        }

        if(!optionButtons.isEmpty())
        {
            if(optionButtons.stream().anyMatch(button -> button.isMouseOver(event.x(), event.y())))
            {
                return super.mouseClicked(event, doubleClick);
            }
            closeOptions();
        }

        if(super.mouseClicked(event, doubleClick))
        {
            return true;
        }

        setFocused(null);
        if(view().mode() != Mode.COLOURS)
        {
            if(grid.mouseClicked(event.x(), event.y()))
            {
                return true;
            }

            HatCell cell = grid.cellAt(event.x(), event.y());
            if(cell != null)
            {
                if(cell.isUsable() && (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT))
                {
                    onCellClicked(cell, event.button() == InputConstants.MOUSE_BUTTON_RIGHT || cell.isOverHamburger(event.x(), event.y()));
                }
                return true;
            }
        }
        draggingView = event.x() < panelX - 24;
        return draggingView;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        if(tutorial != null)
        {
            return true;
        }
        if(draggingView)
        {
            if(event.button() == InputConstants.MOUSE_BUTTON_LEFT)
            {
                viewYaw += (float)dx;
                viewPitch = Mth.clamp(viewPitch + (float)dy, -90F, 90F);
            }
            else
            {
                viewX += (float)dx;
                viewY += (float)dy;
            }
            return true;
        }
        if(grid.mouseDragged(event.y()))
        {
            closeOptions();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        draggingView = false;
        grid.mouseReleased();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if(tutorial != null)
        {
            return true;
        }
        if(mouseX < panelX - 24)
        {
            viewZoom = Mth.clamp(viewZoom * (float)Math.pow(1.1D, scrollY), 0.3F, 8F);
            return true;
        }
        if(view().mode() != Mode.COLOURS && grid.isOver(mouseX, mouseY))
        {
            closeOptions();
            grid.mouseScrolled(scrollY);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if(tutorial != null)
        {
            if(event.isConfirmation())
            {
                nextTutorial();
                return true;
            }
            return event.isEscape() && super.keyPressed(event);
        }

        if(event.isEscape())
        {
            if(!optionButtons.isEmpty())
            {
                closeOptions();
                return true;
            }
            if(views.size() > 1)
            {
                closeView();
                return true;
            }
        }

        if(super.keyPressed(event))
        {
            return true;
        }
        if(HatsClient.KEY_HATS.matches(event) && (searchBox == null || !searchBox.isFocused()))
        {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public void tick()
    {
        if(minecraft.player != null && !minecraft.player.isAlive())
        {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    //============================ closing ============================//

    @Override
    public void removed()
    {
        super.removed();
        LocalPlayer player = minecraft.player;
        if(player == null || !HatHandler.clientServerHasMod)
        {
            changedHats.clear();
            return;
        }

        if(isLauncher())
        {
            ClientPlayNetworking.send(new Payloads.HatLauncherCustomisation(HatHandler.getHatPart(launcher)));
        }
        ClientPlayNetworking.send(new Payloads.HatCustomisation(List.copyOf(changedHats), !isLauncher(), isLauncher() ? new HatsSavedData.HatPart() : HatHandler.getHatPart(player)));

        //Update our inventory with what has been changed. The server does the same.
        List<HatsSavedData.HatPart> inventory = HatHandler.getPlayerInventory(player);
        for(HatsSavedData.HatPart hatPart : inventory)
        {
            changedHats.removeIf(hatPart::copyPersonalisation);
        }
        inventory.addAll(changedHats); //hats we don't own
        changedHats.clear();
    }

    private static class ValueSlider extends AbstractSliderButton
    {
        private final String label;
        private final Consumer<Float> onChange;

        private ValueSlider(int x, int y, int width, int height, String label, float value, Consumer<Float> onChange)
        {
            super(x, y, width, height, Component.empty(), value);
            this.label = label;
            this.onChange = onChange;
            updateMessage();
        }

        @Override
        protected void updateMessage()
        {
            setMessage(Component.literal(label + ": " + Math.round(value * 100D) + "%"));
        }

        @Override
        protected void applyValue()
        {
            onChange.accept((float)value);
        }
    }
}
