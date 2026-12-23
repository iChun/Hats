package me.ichun.mods.hats.client.mixin;

import me.ichun.mods.hats.client.render.WornHat;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class EntityRendererMixin
{
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void hats$extractHat(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci)
    {
        if(entity instanceof LivingEntity living)
        {
            WornHat.extract(living, state);
        }
    }
}
