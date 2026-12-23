package me.ichun.mods.hats.client.gui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.ichun.mods.hats.client.render.HatRenderer;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;

public class GuiHatsRenderer extends PictureInPictureRenderer<GuiHatsRenderState>
{
    @Override
    public Class<GuiHatsRenderState> getRenderStateClass()
    {
        return GuiHatsRenderState.class;
    }

    @Override
    protected void renderToTexture(GuiHatsRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        Minecraft mc = Minecraft.getInstance();
        poseStack.translate(state.offsetX(), state.offsetY(), 0F);
        if(state.entity() != null)
        {
            mc.gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180F)); //entities aren't upside down, the gui is.
            poseStack.mulPose(state.rotation());
            mc.getEntityRenderDispatcher().submit(state.entity(), new CameraRenderState(), 0D, 0D, 0D, poseStack, collector);
        }
        else if(state.item() != null)
        {
            mc.gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
            poseStack.mulPose(Axis.ZP.rotationDegrees(180F));
            poseStack.mulPose(state.rotation());
            state.item().submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        }
        else if(state.hat() != null)
        {
            HatInfo info = HatResourceHandler.getInfo(state.hat());
            if(info != null)
            {
                mc.gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
                poseStack.mulPose(state.rotation());
                HatRenderer.submit(info, state.hat(), poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            }
        }
    }

    @Override
    protected float getTranslateY(int height, int guiScale)
    {
        return height / 2F;
    }

    @Override
    protected String getTextureLabel()
    {
        return "hats";
    }
}
