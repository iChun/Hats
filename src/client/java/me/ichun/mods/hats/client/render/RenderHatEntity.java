package me.ichun.mods.hats.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.entity.EntityHat;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

public class RenderHatEntity extends EntityRenderer<EntityHat, RenderHatEntity.State>
{
    public static class State extends EntityRenderState
    {
        public HatsSavedData.HatPart hatPart = new HatsSavedData.HatPart();
        public float[] hatDims = new float[6];
        public float rotX;
        public float rotY;
        public float scale;
    }

    public RenderHatEntity(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(EntityHat hat, State state, float partialTick)
    {
        super.extractRenderState(hat, state, partialTick);
        state.hatPart = hat.getHatPart();
        state.hatDims = hat.hatDims;
        state.rotX = Mth.lerp(partialTick, hat.lastRotX, hat.rotX);
        state.rotY = Mth.lerp(partialTick, hat.lastRotY, hat.rotY);

        float age = hat.getAge() + partialTick;
        state.scale = hat.getAge() < 1 ? 0F : 0.2F + Mth.clamp((age - 2F) / 10F, 0F, 0.8F);
        float shrinkAt = Hats.configServer.hatEntityLifespan - 20;
        if(age >= shrinkAt)
        {
            state.scale = 1F - Mth.clamp((age - shrinkAt) / 20F, 0F, 1F);
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        HatInfo info = HatResourceHandler.getInfo(state.hatPart);
        if(info != null && state.scale > 0F && WornHat.renderCount < HatsClient.config.maxHatRenders)
        {
            poseStack.pushPose();
            poseStack.scale(-state.scale, -state.scale, state.scale); //flip the models so it renders upright

            float halfHeight = (state.hatDims[3] - state.hatDims[2]) / 32F;
            poseStack.translate(0F, -halfHeight, 0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(state.rotX));
            poseStack.mulPose(Axis.YP.rotationDegrees(state.rotY));
            poseStack.translate(0F, halfHeight - state.hatDims[3] / 16F, 0F);

            HatRenderer.submit(info, state.hatPart, poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();

            WornHat.renderCount++;
        }
        super.submit(state, poseStack, collector, camera);
    }
}
