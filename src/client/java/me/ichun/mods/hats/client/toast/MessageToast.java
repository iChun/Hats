package me.ichun.mods.hats.client.toast;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

public class MessageToast implements Toast
{
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("toast/system");
    private static final long DISPLAY_TIME = 5000L;

    private final Component title;
    private final List<FormattedCharSequence> lines;
    private Visibility visibility = Visibility.HIDE;

    public MessageToast(Component title, Component subtitle)
    {
        this.title = title;
        this.lines = Minecraft.getInstance().font.split(subtitle, 130);
    }

    @Override
    public int height()
    {
        return 32 + Math.max(0, lines.size() - 1) * 12;
    }

    @Override
    public Visibility getWantedVisibility()
    {
        return visibility;
    }

    @Override
    public void update(ToastManager manager, long fullyVisibleForMs)
    {
        visibility = fullyVisibleForMs < DISPLAY_TIME * manager.getNotificationDisplayTimeMultiplier() ? Visibility.SHOW : Visibility.HIDE;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long fullyVisibleForMs)
    {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BACKGROUND, 0, 0, width(), height());
        graphics.text(font, title, 18, 7, 0xffffff00, false);
        for(int i = 0; i < lines.size(); i++)
        {
            graphics.text(font, lines.get(i), 18, 18 + i * 12, 0xffffffff, false);
        }
    }
}
