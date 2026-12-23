package me.ichun.mods.hats.client.toast;

import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.client.gui.GuiHatsRenderState;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Random;

public class NewHatPartToast implements Toast
{
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("toast/advancement");
    private static final long DISPLAY_TIME = 5000L;

    private final HatsSavedData.HatPart hat;
    private final Component title;
    private final List<String> names;
    private Visibility visibility = Visibility.HIDE;

    public NewHatPartToast(HatsSavedData.HatPart hat, boolean newHat, List<String> names)
    {
        this.hat = hat.createCopy();
        this.hat.count = Math.max(1, hat.count);
        this.hat.isShowing = true;
        this.names = names;

        int template = HatsClient.config.hatUnlockString == 0 ? new Random().nextInt(5) + 1 : HatsClient.config.hatUnlockString;
        this.title = Component.translatable("hats.toast.unlock.template" + template, Component.translatable(newHat ? "hats.toast.unlock.hat" : "hats.toast.unlock.accessory"));
    }

    @Override
    public int height()
    {
        return 32 + Math.max(0, names.size() - 1) * 12;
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
        graphics.text(font, title, 28, 7, 0xffffff00, false);
        for(int i = 0; i < names.size(); i++)
        {
            graphics.text(font, names.get(i), 28, 18 + i * 12, 0xffffffff, false);
        }
        GuiHatsRenderState.submitHat(graphics, hat, 3, height() / 2 - 13, 27, height() / 2 + 13, 16F, 225F - fullyVisibleForMs / 10F);
    }
}
