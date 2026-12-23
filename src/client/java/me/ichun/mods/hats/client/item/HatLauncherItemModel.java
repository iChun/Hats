package me.ichun.mods.hats.client.item;

import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.client.core.EventHandlerClient;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.item.ItemHatLauncher;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The hat launcher shows the head of who's holding it, and the hat it will launch.
 */
public class HatLauncherItemModel implements ItemModel
{
    private final HatLauncherRenderer renderer;
    private final ModelRenderProperties properties;
    private final Matrix4fc transformation;
    private final Supplier<Vector3fc[]> extents;

    private static HatsSavedData.@Nullable HatPart randomHat;
    private static long randomHatIndex = -1L;

    private HatLauncherItemModel(HatLauncherRenderer renderer, ModelRenderProperties properties, Matrix4fc transformation)
    {
        this.renderer = renderer;
        this.properties = properties;
        this.transformation = transformation;
        this.extents = Suppliers.memoize(() -> {
            Set<Vector3fc> results = new HashSet<>();
            renderer.getExtents(results::add);
            return results.toArray(new Vector3fc[0]);
        });
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack is, ItemModelResolver resolver, ItemDisplayContext context, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed)
    {
        output.appendModelIdentityElement(this);
        output.setAnimated(); //the magma block is always spinning

        ItemStackRenderState magmaBlock = new ItemStackRenderState();
        resolver.updateForTopItem(magmaBlock, new ItemStack(Items.MAGMA_BLOCK), ItemDisplayContext.FIXED, level, null, seed);

        AbstractClientPlayer player = owner != null && owner.asLivingEntity() instanceof AbstractClientPlayer clientPlayer ? clientPlayer : null;
        HatLauncherRenderer.Launcher launcher = new HatLauncherRenderer.Launcher(context.leftHand(), magmaBlock, player != null ? player.getSkin().body().texturePath() : null, player != null ? getHatToShow(is, player) : null);

        ItemStackRenderState.LayerRenderState layer = output.newLayer();
        if(is.hasFoil())
        {
            layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
        }
        layer.setExtents(extents);
        layer.setLocalTransform(transformation);
        layer.setupSpecialModel(renderer, launcher);
        properties.applyToLayer(layer, context);
    }

    private static HatsSavedData.@Nullable HatPart getHatToShow(ItemStack is, AbstractClientPlayer player)
    {
        HatsSavedData.HatPart part = HatHandler.getHatPart(is);
        if(!part.name.equals(ItemHatLauncher.RANDOM))
        {
            return part.name.isEmpty() || part.count <= 0 ? null : part;
        }
        return player instanceof LocalPlayer localPlayer ? getRandomHat(localPlayer) : null; //we don't know what others have
    }

    private static HatsSavedData.@Nullable HatPart getRandomHat(LocalPlayer player)
    {
        long index = EventHandlerClient.ticks / HatsClient.config.hatLauncherRandomHatSpeed;
        if(index != randomHatIndex)
        {
            randomHatIndex = index;
            List<HatsSavedData.HatPart> source = HatHandler.getHatSource(player).stream().filter(hatPart -> hatPart.count > 0).toList();
            randomHat = source.isEmpty() ? null : source.get(new Random(1342L + index).nextInt(source.size()));
        }
        return randomHat;
    }

    public record Unbaked(Identifier base) implements ItemModel.Unbaked
    {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Identifier.CODEC.fieldOf("base").forGetter(Unbaked::base)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type()
        {
            return MAP_CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver)
        {
            resolver.markDependency(base);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation)
        {
            ModelBaker baker = context.blockModelBaker();
            ResolvedModel model = baker.getModel(base);
            return new HatLauncherItemModel(new HatLauncherRenderer(context.entityModelSet()), ModelRenderProperties.fromResolvedModel(baker, model, model.getTopTextureSlots()), transformation);
        }
    }
}
