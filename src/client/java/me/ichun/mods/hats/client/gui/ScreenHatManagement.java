package me.ichun.mods.hats.client.gui;

import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.network.HatTransfer;
import me.ichun.mods.hats.common.network.Payloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.FittingMultiLineTextWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashSet;
import java.util.TreeSet;

public class ScreenHatManagement extends Screen
{
    private final ScreenHats parent;

    private @Nullable Component message;
    private Payloads.@Nullable HatsListResponse differences; //waiting for the player to confirm the sync

    public ScreenHatManagement(ScreenHats parent)
    {
        super(Component.translatable("hats.gui.window.management.title"));
        this.parent = parent;
    }

    @Override
    protected void init()
    {
        int w = Math.min(300, width - 20);
        int x = (width - w) / 2;
        if(message != null)
        {
            addRenderableWidget(new FittingMultiLineTextWidget(x, 30, w, height - 70, message, font));
            if(differences != null)
            {
                addRenderableWidget(Button.builder(CommonComponents.GUI_YES, btn -> synchronise()).bounds(width / 2 - 65, height - 30, 60, 20).build());
                addRenderableWidget(Button.builder(CommonComponents.GUI_NO, btn -> showMessage(null)).bounds(width / 2 + 5, height - 30, 60, 20).build());
            }
            else
            {
                addRenderableWidget(Button.builder(CommonComponents.GUI_OK, btn -> showMessage(null)).bounds(width / 2 - 30, height - 30, 60, 20).build());
            }
            return;
        }

        int y = 40;
        addRenderableWidget(Button.builder(Component.translatable("hats.gui.window.management.reloadAllHats"), btn -> {
            HatResourceHandler.loadAllHats();
            HatHandler.allocateHatPools();
            showMessage(Component.translatable("hats.gui.window.management.reloadedAllHats"));
        }).bounds(x, y, w, 20).build());
        y += 24;

        if(HatHandler.clientServerHasMod && !minecraft.hasSingleplayerServer()) //in singleplayer the hats are the same
        {
            addRenderableWidget(Button.builder(Component.translatable("hats.gui.window.management.synchroniseWithServer"), btn -> {
                showMessage(Component.translatable("hats.gui.window.management.sync.waiting"));
                ClientPlayNetworking.send(new Payloads.HatsList(HatResourceHandler.compileHatNames(), false));
            }).bounds(x, y, w, 20).build());
            y += 24;
        }

        addRenderableWidget(Button.builder(Component.translatable("hats.gui.tutorial.restart"), btn -> {
            parent.restartTutorial();
            onClose();
        }).bounds(x, y, w, 20).build());

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> onClose()).bounds(width / 2 - 30, height - 30, 60, 20).build());
    }

    private void showMessage(@Nullable Component message)
    {
        this.message = message;
        this.differences = null;
        rebuildWidgets();
    }

    public void onSyncResponse(Payloads.HatsListResponse response)
    {
        if(response.serverMissing().isEmpty() && response.clientMissing().isEmpty())
        {
            showMessage(Component.translatable("hats.gui.window.management.sync.noDifferences"));
            return;
        }

        StringBuilder sb = new StringBuilder(Component.translatable("hats.gui.window.management.sync.issue").getString()).append("\n\n");
        appendNames(sb, "hats.gui.window.management.sync.serverMissing", response.serverMissing());
        appendNames(sb, "hats.gui.window.management.sync.clientMissing", response.clientMissing());
        sb.append(Component.translatable("hats.gui.window.management.sync.syncReq").getString());

        message = Component.literal(sb.toString());
        differences = response;
        rebuildWidgets();
    }

    private static void appendNames(StringBuilder sb, String key, Collection<String> names)
    {
        if(!names.isEmpty())
        {
            sb.append(Component.translatable(key).getString()).append("\n");
            new TreeSet<>(names).forEach(name -> sb.append(name).append("\n"));
            sb.append("\n");
        }
    }

    private void synchronise()
    {
        if(!differences.clientMissing().isEmpty())
        {
            ClientPlayNetworking.send(new Payloads.HatsList(new HashSet<>(differences.clientMissing()), true));
        }
        differences.serverMissing().forEach(name -> HatTransfer.send(name, ClientPlayNetworking::send));
        onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        extractTransparentBackground(graphics);
        graphics.centeredText(font, title, width / 2, 12, 0xffffffff);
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
