package me.ichun.mods.hats.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.client.core.EventHandlerClient;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.head.MobHeads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.SnowGolemRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * The hat of an entity that is being rendered.
 *
 * @param inGui draw it no matter what: the entity being invisible, or there being too many hats
 */
public record WornHat(HatsSavedData.HatPart part, EntityType<?> type, boolean isPlayer, boolean inGui)
{
    public static final RenderStateDataKey<WornHat> KEY = RenderStateDataKey.create(() -> "Hat");

    private static final float ARMOUR_SCALE = 1.265625F; //helmets are slightly bigger than the head
    private static final float ARMOUR_OFFSET = 1F / 16F;

    private static final Map<Model<?>, Map<MobHeads.Spot, Optional<HeadFinder.Head>>> HEADS = new WeakHashMap<>();

    public static int renderCount; //how many hats we have drawn this frame

    public static void extract(LivingEntity living, EntityRenderState state)
    {
        if(!HatHandler.hasBeenRandomlyAllocated(living))
        {
            EventHandlerClient.assignClientOnlyHat(living);
        }

        HatsSavedData.HatPart part = HatHandler.getHatPart(living);
        state.setData(KEY, part.isAHat() && !MobHeads.get(living.getType()).disabled() ? new WornHat(part, living.getType(), living instanceof Player, false) : null);
    }

    /**
     * Expects the pose of the model's root, and that the model has already been posed.
     */
    public static void submit(EntityRenderState state, Model<?> model, PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay)
    {
        WornHat hat = state.getData(KEY);
        if(hat == null || !hat.inGui && (state.isInvisible || renderCount >= HatsClient.config.maxHatRenders && !hat.isPlayer))
        {
            return;
        }

        HatInfo info = HatResourceHandler.getInfo(hat.part);
        if(info == null)
        {
            if(HatHandler.clientServerHasMod)
            {
                EventHandlerClient.showSyncToast();
            }
            return;
        }

        boolean isBaby = state instanceof LivingEntityRenderState living && living.isBaby;
        List<MobHeads.Spot> spots = MobHeads.get(hat.type).spots();
        for(MobHeads.Spot spot : spots)
        {
            HeadFinder.Head head = HEADS.computeIfAbsent(model, k -> new HashMap<>()).computeIfAbsent(spot, k -> Optional.ofNullable(HeadFinder.find(model.root(), k, isBaby))).orElse(null);
            if(head == null || !isVisible(head))
            {
                continue;
            }

            poseStack.pushPose();
            for(ModelPart part : head.path())
            {
                part.translateAndRotate(poseStack);
            }

            float scale = head.scale() * 1.005F; //to reduce Z-fighting
            float y = head.y();
            if(state instanceof SnowGolemRenderState golem && !golem.headBlock.isEmpty())
            {
                scale *= 1.25F;
                y -= 2.5F / 16F; //on top of the pumpkin
            }
            poseStack.translate(head.x(), y - 0.00225F, head.z());

            if(isWearingHelmet(state))
            {
                poseStack.translate(0F, -ARMOUR_OFFSET, 0F);
                scale *= ARMOUR_SCALE;
            }

            poseStack.mulPose(Axis.YP.rotationDegrees(spot.yaw()));
            poseStack.mulPose(Axis.XP.rotationDegrees(spot.pitch()));
            poseStack.scale(scale, scale, scale);

            HatRenderer.submit(info, hat.part, poseStack, collector, light, overlay, state.outlineColor);
            poseStack.popPose();

            if(!hat.inGui)
            {
                renderCount++;
            }
        }
    }

    private static boolean isVisible(HeadFinder.Head head)
    {
        return head.path().stream().allMatch(part -> part.visible);
    }

    private static boolean isWearingHelmet(EntityRenderState state)
    {
        if(!(state instanceof HumanoidRenderState humanoid))
        {
            return false;
        }

        ItemStack helmet = humanoid.headEquipment;
        Equippable equippable = helmet.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.HEAD && equippable.assetId().isPresent();
    }
}
