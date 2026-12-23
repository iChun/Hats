package me.ichun.mods.hats.client.render;

import me.ichun.mods.hats.client.mixin.ModelPartAccessor;
import me.ichun.mods.hats.common.head.MobHeads;
import net.minecraft.client.model.geom.ModelPart;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds where the hat goes on a model.
 */
public class HeadFinder
{
    private static final String[] HEAD_NAMES = { "head", "body", "cube", "segment0", "cube0" };

    /**
     * @param path the parts from the root to the head
     * @param x the top centre of the head, in blocks from the pivot of the last part
     */
    public record Head(List<ModelPart> path, float x, float y, float z, float scale) {}

    public static @Nullable Head find(ModelPart root, MobHeads.Spot spot, boolean isBaby)
    {
        List<ModelPart> path = findPath(root, spot);
        if(path == null)
        {
            return null;
        }

        ModelPart.Cube cube = biggestCube(path.getLast());
        while(cube == null) //the part is only a container for the actual head
        {
            ModelPart next = children(path.getLast()).values().stream().filter(HeadFinder::hasCubes).findFirst().orElse(null);
            if(next == null)
            {
                return null;
            }
            path.add(next);
            cube = biggestCube(next);
        }

        float x = (cube.minX + cube.maxX) / 2F;
        float y = cube.minY;
        float z = (cube.minZ + cube.maxZ) / 2F;
        float scale = Math.max(cube.maxX - cube.minX, cube.maxZ - cube.minZ) / 8F; //a player head is 8 wide

        if(!isBaby) //babies have models of their own, configured values won't match
        {
            if(spot.offset() != null)
            {
                x = spot.offset()[0];
                y = spot.offset()[1];
                z = spot.offset()[2];
            }
            if(spot.scale() != null)
            {
                scale = spot.scale();
            }
        }
        return new Head(List.copyOf(path), x / 16F, y / 16F, z / 16F, scale);
    }

    private static @Nullable List<ModelPart> findPath(ModelPart root, MobHeads.Spot spot)
    {
        if(spot.part() != null)
        {
            //The first part can be anywhere in the model, the ones after have to be direct children
            String[] names = spot.part().split("/");
            List<ModelPart> path = search(root, names[0]);
            for(int i = 1; path != null && i < names.length; i++)
            {
                ModelPart child = children(path.getLast()).get(names[i]);
                if(child == null)
                {
                    path = null;
                }
                else
                {
                    path.add(child);
                }
            }
            if(path != null)
            {
                return path;
            }
        }

        for(String name : HEAD_NAMES)
        {
            List<ModelPart> path = search(root, name);
            if(path != null)
            {
                return path;
            }
        }
        return hasCubes(root) ? new ArrayList<>(List.of(root)) : null;
    }

    //breadth first, the shallowest part is the most likely one
    private static @Nullable List<ModelPart> search(ModelPart root, String name)
    {
        Map<ModelPart, ModelPart> parents = new IdentityHashMap<>();
        ArrayDeque<ModelPart> queue = new ArrayDeque<>();
        queue.add(root);
        while(!queue.isEmpty())
        {
            ModelPart part = queue.remove();
            for(Map.Entry<String, ModelPart> entry : children(part).entrySet())
            {
                parents.put(entry.getValue(), part);
                if(entry.getKey().equals(name) && hasCubes(entry.getValue()))
                {
                    List<ModelPart> path = new ArrayList<>();
                    for(ModelPart p = entry.getValue(); p != null; p = parents.get(p))
                    {
                        path.addFirst(p);
                    }
                    return path;
                }
                queue.add(entry.getValue());
            }
        }
        return null;
    }

    private static boolean hasCubes(ModelPart part)
    {
        return !((ModelPartAccessor)(Object)part).hats$getCubes().isEmpty() || children(part).values().stream().anyMatch(HeadFinder::hasCubes);
    }

    private static ModelPart.@Nullable Cube biggestCube(ModelPart part)
    {
        ModelPart.Cube biggest = null;
        float biggestVolume = -1F;
        for(ModelPart.Cube cube : ((ModelPartAccessor)(Object)part).hats$getCubes())
        {
            float volume = (cube.maxX - cube.minX) * (cube.maxY - cube.minY) * (cube.maxZ - cube.minZ);
            if(volume > biggestVolume)
            {
                biggest = cube;
                biggestVolume = volume;
            }
        }
        return biggest;
    }

    private static Map<String, ModelPart> children(ModelPart part)
    {
        return ((ModelPartAccessor)(Object)part).hats$getChildren();
    }
}
