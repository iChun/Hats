package me.ichun.mods.hats.client.gui;

import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * An entity, an item, or just a hat, drawn in a gui. We need this for things that vanilla only has a single renderer of per frame.
 */
public record GuiHatsRenderState(@Nullable EntityRenderState entity, @Nullable ItemStackRenderState item, HatsSavedData.@Nullable HatPart hat,
                                 float offsetX, float offsetY, Quaternionf rotation, Matrix3x2f pose,
                                 int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements PictureInPictureRenderState
{
    /**
     * @param offsetX where the feet of the entity go, in blocks from the centre of the area
     */
    public static void submitEntity(GuiGraphicsExtractor graphics, EntityRenderState entity, int x0, int y0, int x1, int y1, float scale, float offsetX, float offsetY, Quaternionf rotation)
    {
        entity.lightCoords = LightCoordsUtil.FULL_BRIGHT;
        submit(graphics, entity, null, null, x0, y0, x1, y1, scale, offsetX, offsetY, rotation);
    }

    public static void submitItem(GuiGraphicsExtractor graphics, ItemStackRenderState item, int x0, int y0, int x1, int y1, float scale, float offsetX, float offsetY, Quaternionf rotation)
    {
        submit(graphics, null, item, null, x0, y0, x1, y1, scale, offsetX, offsetY, rotation);
    }

    public static void submitHat(GuiGraphicsExtractor graphics, HatsSavedData.HatPart hat, int x0, int y0, int x1, int y1, float scale, float yaw)
    {
        submit(graphics, null, null, hat, x0, y0, x1, y1, scale, 0F, 0.2F, new Quaternionf().rotateX(-15F * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD));
    }

    private static void submit(GuiGraphicsExtractor graphics, @Nullable EntityRenderState entity, @Nullable ItemStackRenderState item, HatsSavedData.@Nullable HatPart hat, int x0, int y0, int x1, int y1, float scale, float offsetX, float offsetY, Quaternionf rotation)
    {
        if(x1 <= x0 || y1 <= y0)
        {
            return;
        }
        Matrix3x2f pose = new Matrix3x2f(graphics.pose());
        ScreenRectangle scissor = graphics.scissorStack.peek();
        ScreenRectangle bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
        graphics.guiRenderState.addPicturesInPictureState(new GuiHatsRenderState(entity, item, hat, offsetX, offsetY, rotation, pose, x0, y0, x1, y1, scale, scissor, scissor != null ? scissor.intersection(bounds) : bounds));
    }
}
