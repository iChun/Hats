package me.ichun.mods.hats.client.item;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.ichun.mods.hats.client.render.HatRenderer;
import me.ichun.mods.hats.client.render.ModelHatLauncher;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public class HatLauncherRenderer implements SpecialModelRenderer<HatLauncherRenderer.Launcher>
{
    private static final Identifier TEXTURE = Hats.id("textures/model/hat_launcher.png");

    public record Launcher(boolean leftHand, ItemStackRenderState magmaBlock, @Nullable Identifier skin, HatsSavedData.@Nullable HatPart hat) {}

    //the poses are read when the submits are drawn, each hand needs models of its own
    private final Model.Simple[] launcher = new Model.Simple[2];
    private final Model.Simple[] head = new Model.Simple[2];

    public HatLauncherRenderer(EntityModelSet models)
    {
        for(int i = 0; i < 2; i++)
        {
            String otherSide = i == 1 ? "right" : "left";

            ModelPart launcherRoot = models.bakeLayer(ModelHatLauncher.LAYER);
            launcherRoot.getChild("barrel").getChild("gas_" + otherSide).visible = false;
            launcher[i] = new Model.Simple(launcherRoot, RenderTypes::entityTranslucent);

            ModelPart headRoot = models.bakeLayer(ModelHatLauncher.HEAD_LAYER);
            headRoot.getChild("barrel").getChild("head_" + otherSide).visible = false;
            head[i] = new Model.Simple(headRoot, RenderTypes::entityCutout);
        }
    }

    private static void setToOrigin(PoseStack poseStack)
    {
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.scale(-1F, -1F, 1F); //the model is upside down
    }

    @Override
    public void submit(@Nullable Launcher argument, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor)
    {
        if(argument == null)
        {
            return;
        }

        boolean leftHand = argument.leftHand();
        float side = leftHand ? 1F : -1F;
        int hand = leftHand ? 1 : 0;

        poseStack.pushPose();
        setToOrigin(poseStack);

        //the magma block in the glass on the side
        float time = Minecraft.getInstance().level != null ? Math.floorMod(Minecraft.getInstance().level.getGameTime(), 263958L) + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false) : 0F; //41 * 37 * 87 * 2, so it doesn't skip
        poseStack.pushPose();
        poseStack.translate(0F, 0F, -0.14F);
        poseStack.scale(0.15F, 0.15F, 0.15F);
        poseStack.mulPose(Axis.ZP.rotation(-side * ModelHatLauncher.BARREL_ROLL));
        poseStack.translate(side * (1.75F + wave(time, 41F) * 0.35F), 0F, 0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(wave(time, 37F) * 180F));
        poseStack.mulPose(Axis.XP.rotationDegrees(wave(time, 87F) * 180F));
        argument.magmaBlock().submit(poseStack, collector, light, overlay, outlineColor);
        poseStack.popPose();

        if(argument.skin() != null)
        {
            collector.submitModel(head[hand], Unit.INSTANCE, poseStack, RenderTypes.entityCutout(argument.skin()), light, overlay, outlineColor, null);
        }

        HatInfo info = argument.hat() != null ? HatResourceHandler.getInfo(argument.hat()) : null;
        if(info != null)
        {
            poseStack.pushPose();
            poseStack.translate(0F, 0F, -0.0625F);
            poseStack.scale(0.1876F, 0.1876F, 0.1876F);
            poseStack.mulPose(Axis.ZP.rotation(-side * ModelHatLauncher.BARREL_ROLL));
            poseStack.translate(0F, -1.1875F, 0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(180F));
            HatRenderer.submit(info, argument.hat(), poseStack, collector, light, overlay, outlineColor);
            poseStack.popPose();
        }

        //the glass goes last, we need to see what's inside
        collector.order(1).submitModel(launcher[hand], Unit.INSTANCE, poseStack, RenderTypes.entityTranslucent(TEXTURE), light, overlay, outlineColor, null);
        if(hasFoil)
        {
            collector.order(2).submitModel(launcher[hand], Unit.INSTANCE, poseStack, RenderTypes.entityGlint(), light, overlay, 0, null);
        }
        poseStack.popPose();
    }

    private static float wave(float time, float speed)
    {
        return Mth.sin(time / speed * Mth.PI);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output)
    {
        PoseStack poseStack = new PoseStack();
        setToOrigin(poseStack);
        launcher[0].root().getExtentsForGui(poseStack, output);
    }

    @Override
    public @Nullable Launcher extractArgument(ItemStack stack)
    {
        return null; //HatLauncherItemModel does this
    }
}
