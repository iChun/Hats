package me.ichun.mods.hats.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.tabula.Project;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Turns the Tabula projects into models and textures, and draws them. Whatever hasn't been drawn for a while is thrown out.
 */
public class HatRenderer
{
    private static final int KEEP_FOR_TICKS = 600;

    private static final Map<HatInfo, Baked> BAKED = new IdentityHashMap<>();
    private static int ticks;
    private static int nextTextureId;

    private static class Baked
    {
        private final Map<Set<String>, Model.Simple> models = new HashMap<>(); //by the parts that are hidden
        private final Map<Hsb, Texture> textures = new HashMap<>();
        private int lastUsed;
    }

    private record Hsb(float h, float s, float b) {}

    private static class Texture
    {
        private final Identifier id;
        private final boolean translucent;
        private int lastUsed;

        private Texture(Identifier id, boolean translucent)
        {
            this.id = id;
            this.translucent = translucent;
        }
    }

    /**
     * Expects the pose to be upside down (as with entity models), with the bottom of the hat at the origin.
     */
    public static void submit(HatInfo info, HatsSavedData.HatPart part, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, int outlineColor)
    {
        if(!HatInfo.isVisible(part))
        {
            return;
        }

        Set<String> hidden = Set.of();
        for(HatInfo accessory : info.accessories)
        {
            HatsSavedData.HatPart accPart = HatInfo.findVisible(accessory, part);
            if(accPart != null)
            {
                if(!accessory.hideParent.isEmpty())
                {
                    if(hidden.isEmpty())
                    {
                        hidden = new HashSet<>();
                    }
                    hidden.addAll(accessory.hideParent);
                }
                submit(accessory, accPart, poseStack, collector, light, overlay, outlineColor);
            }
        }

        Baked baked = BAKED.computeIfAbsent(info, k -> new Baked());
        baked.lastUsed = ticks;

        Texture texture = baked.textures.computeIfAbsent(new Hsb(part.hsbiser[0], part.hsbiser[1], part.hsbiser[2]), hsb -> loadTexture(info, hsb));
        texture.lastUsed = ticks;

        int tint = ARGB.colorFromFloat(1F - part.colouriser[3], 1F - part.colouriser[0], 1F - part.colouriser[1], 1F - part.colouriser[2]);
        if(ARGB.alpha(tint) == 0)
        {
            return;
        }

        Model.Simple model = baked.models.computeIfAbsent(hidden, names -> bakeModel(info, names));
        RenderType renderType = texture.translucent || ARGB.alpha(tint) < 255 ? RenderTypes.entityTranslucent(texture.id) : RenderTypes.entityCutoutCull(texture.id);
        collector.submitModel(model, Unit.INSTANCE, poseStack, renderType, light, overlay, tint, null, outlineColor, null);
        if(part.enchanted)
        {
            collector.order(1).submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.entityGlint(), light, overlay, -1, null, 0, null);
        }
    }

    public static void tick()
    {
        ticks++;
        if(ticks % 100 == 0)
        {
            BAKED.values().removeIf(baked -> {
                baked.textures.values().removeIf(texture -> {
                    if(ticks - texture.lastUsed > KEEP_FOR_TICKS)
                    {
                        release(texture);
                        return true;
                    }
                    return false;
                });
                return baked.textures.isEmpty() && ticks - baked.lastUsed > KEEP_FOR_TICKS;
            });
        }
    }

    private static void release(Texture texture)
    {
        Minecraft.getInstance().getTextureManager().release(texture.id);
    }

    private static Model.Simple bakeModel(HatInfo info, Set<String> hidden)
    {
        Map<String, ModelPart> children = new HashMap<>();
        addParts(info.project, info.project.parts, hidden, children);
        return new Model.Simple(new ModelPart(List.of(), children), RenderTypes::entityTranslucent);
    }

    private static void addParts(Project project, List<Project.Part> parts, Set<String> hidden, Map<String, ModelPart> children)
    {
        for(Project.Part part : parts)
        {
            if(hidden.contains(part.name)) //this hides the children too
            {
                continue;
            }

            int texWidth = part.matchProject ? project.texWidth : part.texWidth;
            int texHeight = part.matchProject ? project.texHeight : part.texHeight;

            List<ModelPart.Cube> cubes = new ArrayList<>();
            for(Project.Box box : part.boxes)
            {
                cubes.add(new ModelPart.Cube(part.texOffX + box.texOffX, part.texOffY + box.texOffY, box.posX, box.posY, box.posZ, box.dimX, box.dimY, box.dimZ, box.expandX, box.expandY, box.expandZ, part.mirror, texWidth, texHeight, EnumSet.allOf(Direction.class)));
            }

            Map<String, ModelPart> grandchildren = new HashMap<>();
            addParts(project, part.children, hidden, grandchildren);

            ModelPart modelPart = new ModelPart(cubes, grandchildren);
            modelPart.setPos(part.rotPX, part.rotPY, part.rotPZ);
            modelPart.setRotation(part.rotAX * Mth.DEG_TO_RAD, part.rotAY * Mth.DEG_TO_RAD, part.rotAZ * Mth.DEG_TO_RAD);
            modelPart.setInitialPose(modelPart.storePose());
            children.put(Integer.toString(children.size()), modelPart); //names don't have to be unique in Tabula
        }
    }

    private static Texture loadTexture(HatInfo info, Hsb hsb)
    {
        NativeImage image;
        try
        {
            image = NativeImage.read(info.project.textureBytes);
        }
        catch(IOException e)
        {
            Hats.LOGGER.error("Failed to read the texture of {}", info.project.saveFile, e);
            image = new NativeImage(1, 1, true); //just don't show anything
        }

        boolean changeColour = hsb.h != 0F || hsb.s != 0F || hsb.b != 0F;
        boolean translucent = false;
        float[] pixel = new float[3];
        for(int x = 0; x < image.getWidth(); x++)
        {
            for(int y = 0; y < image.getHeight(); y++)
            {
                int colour = image.getPixel(x, y);
                int alpha = ARGB.alpha(colour);
                if(alpha == 0)
                {
                    continue;
                }

                translucent |= alpha < 255;
                if(changeColour)
                {
                    Color.RGBtoHSB(ARGB.red(colour), ARGB.green(colour), ARGB.blue(colour), pixel);
                    image.setPixel(x, y, ARGB.color(alpha, Color.HSBtoRGB(pixel[0] - hsb.h, pixel[1] * (1F - hsb.s), pixel[2] * (1F - hsb.b))));
                }
            }
        }

        Identifier id = Hats.id("dynamic/hat_" + nextTextureId++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Hat " + info.name, image));
        return new Texture(id, translucent);
    }
}
