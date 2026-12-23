package me.ichun.mods.hats.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import me.ichun.mods.hats.client.render.WornHat;
import net.minecraft.client.model.monster.dragon.EnderDragonModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

//The dragon isn't rendered by a LivingEntityRenderer, so it can't have our layer.
@Mixin(EnderDragonRenderer.class)
public class EnderDragonRendererMixin
{
    @Shadow
    @Final
    private EnderDragonModel model;

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal = 1, shift = At.Shift.AFTER))
    private void hats$submitHat(EnderDragonRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci)
    {
        if(state.deathTime <= 0F && state.getData(WornHat.KEY) != null)
        {
            model.setupAnim(state);
            WornHat.submit(state, model, poseStack, collector, state.lightCoords, OverlayTexture.pack(0.0F, state.hasRedOverlay));
        }
    }
}
