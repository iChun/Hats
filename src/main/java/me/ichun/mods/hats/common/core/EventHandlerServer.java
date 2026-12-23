package me.ichun.mods.hats.common.core;

import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.advancement.Advancements;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.head.MobHeads;
import me.ichun.mods.hats.common.network.HatTransfer;
import me.ichun.mods.hats.common.network.Payloads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public class EventHandlerServer
{
    public static void init()
    {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> HatHandler.setSaveData(HatsSavedData.get(server)));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HatHandler.setSaveData(null));

        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> onEntityLoad(entity));
        ServerLivingEntityEvents.AFTER_DEATH.register(EventHandlerServer::onLivingDeath);
        ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, conversionContext) -> {
            if(HatHandler.hasBeenRandomlyAllocated(previous)) //zombies don't lose their hat when they drown
            {
                HatHandler.setHatPart(converted, HatHandler.getHatPart(previous));
            }
        });

        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> HatHandler.setHatPart(newPlayer, HatHandler.getHatPart(oldPlayer)));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            Payloads.sendPing(handler.getPlayer());
            Payloads.sendFullInventory(handler.getPlayer());
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> HatTransfer.forget(handler.getPlayer().getUUID()));
    }

    private static void onEntityLoad(Entity entity)
    {
        if(entity instanceof LivingEntity living && !(entity instanceof Player)) //don't allocate player hats.
        {
            if(HatHandler.hasBeenRandomlyAllocated(living))
            {
                HatHandler.checkValidity(living);
            }

            if(!HatHandler.hasBeenRandomlyAllocated(living))
            {
                if(HatHandler.canWearHat(living) && living.getRandom().nextDouble() < HatHandler.getHatChance(living))
                {
                    HatHandler.assignHat(living);
                }
                else
                {
                    HatHandler.assignNoHat(living);
                }
            }
        }
    }

    private static void onLivingDeath(LivingEntity living, DamageSource source)
    {
        if(living.level().isClientSide() || living instanceof Player)
        {
            return;
        }

        HatsSavedData.HatPart hatPart = HatHandler.getHatPart(living);
        if(!hatPart.isAHat())
        {
            return;
        }

        if(source.getEntity() instanceof ServerPlayer player)
        {
            if(player instanceof FakePlayer)
            {
                return;
            }

            HatHandler.addHat(player, hatPart);

            if(MobHeads.get(living.getType()).boss())
            {
                Advancements.KILL_BOSS_WITH_HAT.trigger(player);
            }

            if(!BuiltInRegistries.ENTITY_TYPE.getKey(living.getType()).getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
            {
                Advancements.NON_VANILLA_HAT.trigger(player);
            }
        }
        else if(source.getEntity() instanceof LivingEntity killer && killer.isAlive() && Hats.configServer.mobHatTakeover)
        {
            if(HatHandler.canWearHat(killer) && !HatHandler.getHatPart(killer).isAHat())
            {
                HatHandler.setHatPart(killer, hatPart);
                Payloads.sendRehatify(killer);
            }
        }
    }
}
