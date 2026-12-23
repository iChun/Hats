package me.ichun.mods.hats.common.item;

import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.entity.EntityHat;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.jspecify.annotations.Nullable;

public class ItemHatLauncher extends Item
{
    public static final String RANDOM = ":random";
    public static final CustomData RANDOM_HAT = randomHat();

    public static ClientHooks clientHooks; //only set on clients

    public interface ClientHooks
    {
        boolean canUse();
        void onLaunch(InteractionHand hand);
        void openHatsGui(ItemStack launcher);
    }

    public ItemHatLauncher(Properties properties)
    {
        super(properties);
    }

    private static CustomData randomHat()
    {
        HatsSavedData.HatPart part = new HatsSavedData.HatPart(RANDOM);
        part.isShowing = true;
        return CustomData.of(part.write(new CompoundTag()));
    }

    /**
     * The launcher takes both hands, so only one can be used at a time. ItemStack.EMPTY if there's none.
     */
    public static ItemStack getUsableLauncher(LivingEntity living)
    {
        if(living.getMainHandItem().getItem() instanceof ItemHatLauncher)
        {
            return living.getMainHandItem();
        }
        return living.getOffhandItem().getItem() instanceof ItemHatLauncher ? living.getOffhandItem() : ItemStack.EMPTY;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        ItemStack is = player.getItemInHand(hand);
        if(level.isClientSide() && !clientHooks.canUse() || getUsableLauncher(player) != is)
        {
            return InteractionResult.PASS;
        }

        HatsSavedData.HatPart part = player.isShiftKeyDown() ? null : getHatToLaunch(player, is); //sneaking forces open the UI
        if(part != null && !part.name.isEmpty() && part.count > 0)
        {
            if(level.isClientSide())
            {
                clientHooks.onLaunch(hand);
            }
            else
            {
                launch(level, player, hand, is, part);
            }
            return InteractionResult.CONSUME;
        }

        EntityHitResult look = ProjectileUtil.getHitResultOnViewVector(player, entity -> entity instanceof LivingEntity && entity.isPickable() && !entity.isSpectator(), 4D) instanceof EntityHitResult result ? result : null;
        if(look != null && look.getEntity() instanceof LivingEntity target && canTakeHatFrom(target))
        {
            if(!level.isClientSide())
            {
                EntityHat.playSound(player, Hats.Sounds.TUBE, SoundSource.PLAYERS, 1.0F, 0.9F);
                EntityHat.takeHatFrom(target);
            }
            return InteractionResult.SUCCESS;
        }

        if(level.isClientSide())
        {
            clientHooks.openHatsGui(is);
        }
        else
        {
            EntityHat.playSound(player, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6F, 0.9F);
        }
        return InteractionResult.CONSUME;
    }

    private static HatsSavedData.@Nullable HatPart getHatToLaunch(Player player, ItemStack is)
    {
        HatsSavedData.HatPart part = HatHandler.getHatPart(is);
        if(!part.name.equals(RANDOM))
        {
            return HatHandler.playerHasHat(player, part, true) ? part : null;
        }

        if(!player.level().isClientSide())
        {
            return HatHandler.getRandomHat(player);
        }

        //The server picks the hat, just check that there is one.
        return HatHandler.getHatSource(player).stream().filter(hatPart -> hatPart.count > 0).findFirst().orElse(null);
    }

    private static void launch(Level level, Player player, InteractionHand hand, ItemStack is, HatsSavedData.HatPart part)
    {
        EntityHat.playSound(player, Hats.Sounds.TUBE, SoundSource.PLAYERS, 1.0F, 0.9F);
        EntityHat hat = new EntityHat(Hats.EntityTypes.HAT, level).setHatPart(part).setLastInteracted(player);

        //fire from the side of the arm holding the launcher
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        float side = arm == HumanoidArm.RIGHT ? -0.25F : 0.25F;
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        hat.moveToHead(player, player.getX() + Mth.cos(yaw) * side, player.getZ() + Mth.sin(yaw) * side);

        hat.setKnockbackStrength(getLevel(level, is, Enchantments.PUNCH));
        if(getLevel(level, is, Enchantments.FLAME) > 0)
        {
            hat.igniteForSeconds(100F);
        }
        hat.shoot(player, 0.5F + getLevel(level, is, Enchantments.POWER) * 0.25F, 0.4F);

        level.addFreshEntity(hat);

        if(HatHandler.useInventory(player))
        {
            HatHandler.removeOneFromInventory((ServerPlayer)player, part);
        }
    }

    private static int getLevel(Level level, ItemStack is, ResourceKey<Enchantment> key)
    {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key).map(enchantment -> EnchantmentHelper.getItemEnchantmentLevel(enchantment, is)).orElse(0);
    }

    private static boolean canTakeHatFrom(LivingEntity target)
    {
        return !HatHandler.getHatPart(target).name.isEmpty() && !(target instanceof Player && !Hats.configServer.hatLauncherReplacesPlayerHat);
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker)
    {
        if(!attacker.level().isClientSide() && canTakeHatFrom(target))
        {
            EntityHat.playSound(attacker, Hats.Sounds.TUBE, SoundSource.PLAYERS, 1.0F, 0.9F);
            EntityHat.takeHatFrom(target);
        }
    }

    @Override
    public boolean canBeEnchantedWith(ItemStack stack, Holder<Enchantment> enchantment, EnchantingContext context)
    {
        return enchantment.is(Enchantments.POWER) || enchantment.is(Enchantments.PUNCH) || enchantment.is(Enchantments.FLAME);
    }
}
