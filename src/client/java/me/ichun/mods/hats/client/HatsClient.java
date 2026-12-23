package me.ichun.mods.hats.client;

import com.mojang.blaze3d.platform.InputConstants;
import me.ichun.mods.hats.client.config.ConfigClient;
import me.ichun.mods.hats.client.core.EventHandlerClient;
import me.ichun.mods.hats.client.gui.GuiHatsRenderer;
import me.ichun.mods.hats.client.item.HatLauncherItemModel;
import me.ichun.mods.hats.client.render.LayerHat;
import me.ichun.mods.hats.client.render.ModelHatLauncher;
import me.ichun.mods.hats.client.render.RenderHatEntity;
import me.ichun.mods.hats.common.Hats;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemModels;

public class HatsClient implements ClientModInitializer
{
    public static final KeyMapping KEY_HATS = new KeyMapping("hats.key.hatsMenu", InputConstants.KEY_H, KeyMapping.Category.INVENTORY);

    public static ConfigClient config;

    @Override
    public void onInitializeClient()
    {
        config = ConfigClient.load();

        KeyMappingHelper.registerKeyMapping(KEY_HATS);

        EntityRendererRegistry.register(Hats.EntityTypes.HAT, RenderHatEntity::new);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, registrationHelper, context) -> registrationHelper.register(createLayer(renderer)));
        ModelLayerRegistry.registerModelLayer(ModelHatLauncher.LAYER, ModelHatLauncher::createLayer);
        ModelLayerRegistry.registerModelLayer(ModelHatLauncher.HEAD_LAYER, ModelHatLauncher::createHeadLayer);
        ItemModels.ID_MAPPER.put(Hats.id("hat_launcher"), HatLauncherItemModel.Unbaked.MAP_CODEC);
        PictureInPictureRendererRegistry.register(context -> new GuiHatsRenderer());

        EventHandlerClient.init();
    }

    @SuppressWarnings("unchecked")
    private static <S extends LivingEntityRenderState> LayerHat<S, EntityModel<S>> createLayer(LivingEntityRenderer<?, ?, ?> renderer)
    {
        return new LayerHat<>((RenderLayerParent<S, EntityModel<S>>)(RenderLayerParent<?, ?>)renderer);
    }
}
