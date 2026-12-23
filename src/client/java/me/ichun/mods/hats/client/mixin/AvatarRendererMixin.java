package me.ichun.mods.hats.client.mixin;

import me.ichun.mods.hats.common.item.ItemHatLauncher;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//Hold the hat launcher with both hands
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin
{
    @Inject(method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;", at = @At("HEAD"), cancellable = true)
    private static void hats$holdLauncher(Avatar avatar, ItemStack is, InteractionHand hand, CallbackInfoReturnable<HumanoidModel.ArmPose> cir)
    {
        if(is.getItem() instanceof ItemHatLauncher && ItemHatLauncher.getUsableLauncher(avatar) == is)
        {
            cir.setReturnValue(HumanoidModel.ArmPose.BOW_AND_ARROW);
        }
    }
}
