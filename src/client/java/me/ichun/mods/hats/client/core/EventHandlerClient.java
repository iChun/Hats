package me.ichun.mods.hats.client.core;

import me.ichun.mods.hats.client.HatsClient;
import me.ichun.mods.hats.client.gui.ScreenHatManagement;
import me.ichun.mods.hats.client.gui.ScreenHats;
import me.ichun.mods.hats.client.render.HatRenderer;
import me.ichun.mods.hats.client.render.WornHat;
import me.ichun.mods.hats.client.toast.MessageToast;
import me.ichun.mods.hats.client.toast.NewHatPartToast;
import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.config.ConfigServer;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.head.MobHeads;
import me.ichun.mods.hats.common.item.ItemHatLauncher;
import me.ichun.mods.hats.common.network.HatTransfer;
import me.ichun.mods.hats.common.network.Payloads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public class EventHandlerClient
{
    private static final UUID SERVER_ID = new UUID(0L, 0L); //who we receive files from

    private static @Nullable ConfigServer ownConfig; //our config, while we're using the one of a server
    private static boolean shownSyncToast;
    private static int connectedTicks;
    public static int ticks;

    public static void init()
    {
        ClientPlayConnectionEvents.JOIN.register((listener, sender, client) -> reset());
        ClientTickEvents.END_CLIENT_TICK.register(EventHandlerClient::onClientTick);
        LevelRenderEvents.END_EXTRACTION.register(context -> WornHat.renderCount = 0);

        ClientPlayNetworking.registerGlobalReceiver(Payloads.Ping.TYPE, (payload, context) -> onPing(context.client(), payload));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.UpdateHats.TYPE, (payload, context) -> onUpdateHats(context.client(), payload));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.NewHatPart.TYPE, (payload, context) -> onNewHatPart(context.client(), payload));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Rehatify.TYPE, (payload, context) -> onRehatify(context.player(), payload));
        ClientPlayNetworking.registerGlobalReceiver(Payloads.HatsListResponse.TYPE, (payload, context) -> {
            if(context.client().gui.screen() instanceof ScreenHatManagement screen)
            {
                screen.onSyncResponse(payload);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.HatFragment.TYPE, (payload, context) -> {
            if(HatTransfer.receive(payload, SERVER_ID, "Server"))
            {
                shownSyncToast = false;
                context.client().gui.toastManager().addToast(new MessageToast(Component.translatable("hats.toast.sync.receivedHat"), Component.literal(payload.fileName().substring(0, payload.fileName().length() - 4))));
                refreshScreen(context.client());
            }
        });

        ItemHatLauncher.clientHooks = new ItemHatLauncher.ClientHooks()
        {
            @Override
            public boolean canUse()
            {
                return HatHandler.clientServerHasMod;
            }

            @Override
            public void onLaunch(InteractionHand hand)
            {
                LocalPlayer player = Minecraft.getInstance().player;
                player.xBob -= 200F; //kick
                if(!Minecraft.getInstance().options.getCameraType().isFirstPerson())
                {
                    player.swing(hand);
                }
            }

            @Override
            public void openHatsGui(ItemStack launcher)
            {
                Minecraft.getInstance().gui.setScreen(new ScreenHats(launcher));
            }
        };
    }

    private static void reset()
    {
        HatHandler.clientServerHasMod = false;
        HatHandler.clientHasAllVariants = false;
        HatHandler.clientInventory = null;
        HatTransfer.forget(SERVER_ID);
        MobHeads.setFromServer(null);
        shownSyncToast = false;
        connectedTicks = 0;

        if(ownConfig != null)
        {
            Hats.configServer = ownConfig;
            ownConfig = null;
            Hats.configServer.onConfigLoaded();
        }
    }

    private static void onClientTick(Minecraft mc)
    {
        ticks++;
        HatRenderer.tick();

        if(mc.player == null)
        {
            if(connectedTicks > 0) //We left. The disconnect event isn't always on this thread, and the tasks it schedules get dropped.
            {
                reset();
            }
            return;
        }

        connectedTicks++;
        if(connectedTicks == 100 && !HatHandler.clientServerHasMod && !HatsClient.config.disableClientOnlyModeWarning)
        {
            mc.gui.toastManager().addToast(new MessageToast(Component.translatable("hats.toast.clientOnly.title"), Component.translatable("hats.toast.clientOnly.subtitle")));
        }

        while(HatsClient.KEY_HATS.consumeClick())
        {
            openHatsMenu(mc);
        }
    }

    private static void openHatsMenu(Minecraft mc)
    {
        if(HatHandler.clientServerHasMod && Hats.configServer.enabledGuiStyle <= 0) //disable opening.
        {
            return;
        }

        if(mc.gui.screen() == null && mc.player.isAlive() && !mc.player.isSleeping())
        {
            mc.gui.setScreen(new ScreenHats(ItemStack.EMPTY));
        }
    }

    private static void refreshScreen(Minecraft mc)
    {
        if(mc.gui.screen() instanceof ScreenHats screen)
        {
            screen.refreshHats();
        }
    }

    //======================= from the server =======================//

    private static void onPing(Minecraft mc, Payloads.Ping payload)
    {
        HatHandler.clientServerHasMod = true;
        if(mc.hasSingleplayerServer()) //we share the config with the server
        {
            return;
        }

        MobHeads.setFromServer(payload.heads());
        ConfigServer config = ConfigServer.fromJson(payload.config());
        if(config != null)
        {
            if(ownConfig == null)
            {
                ownConfig = Hats.configServer;
            }
            Hats.configServer = config;
            config.onConfigLoaded();
        }
    }

    private static void onUpdateHats(Minecraft mc, Payloads.UpdateHats payload)
    {
        HatHandler.clientHasAllVariants = payload.hasAllVariants();

        if(payload.isFullInventory())
        {
            HatsSavedData.PlayerHatData hatData = new HatsSavedData.PlayerHatData();
            hatData.read(payload.tag());
            HatHandler.clientInventory = hatData;
        }
        else
        {
            HatsSavedData.HatPart hatPart = HatsSavedData.HatPart.fromTag(payload.tag());
            ArrayList<HatsSavedData.HatPart> inventory = HatHandler.getPlayerInventory(mc.player);
            inventory.removeIf(part -> part.name.equals(hatPart.name));
            inventory.add(hatPart);
            inventory.sort(null);
        }
        refreshScreen(mc);
    }

    private static void onNewHatPart(Minecraft mc, Payloads.NewHatPart payload)
    {
        if(HatsClient.config.newHatToast)
        {
            if(!HatsClient.config.shownTutorial && !(mc.gui.screen() instanceof ScreenHats))
            {
                mc.gui.toastManager().addToast(new MessageToast(Component.translatable("hats.gui.tutorial.toast.title"), Component.translatable("hats.gui.tutorial.toast.subtitle", HatsClient.KEY_HATS.getTranslatedKeyMessage())));
            }
            mc.gui.toastManager().addToast(new NewHatPartToast(payload.details(), payload.newHat(), payload.names()));
        }
    }

    private static void onRehatify(LocalPlayer player, Payloads.Rehatify payload)
    {
        Entity entity = player.level().getEntity(payload.entityId());
        if(entity instanceof LivingEntity living)
        {
            living.level().playLocalSound(living, Hats.Sounds.POOF, living.getSoundSource(), 1.0F, 1F + (living.getRandom().nextFloat() * 2F - 1F) * 0.15F);
            for(int i = 0; i < 30; ++i)
            {
                double speed = i < 20 ? 0.02D : 0.03D;
                living.level().addParticle(i < 20 ? ParticleTypes.POOF : ParticleTypes.FIREWORK, living.getRandomX(1.0D), living.getRandomY(), living.getRandomZ(1.0D),
                        living.getRandom().nextGaussian() * speed, living.getRandom().nextGaussian() * speed, living.getRandom().nextGaussian() * speed);
            }
        }
    }

    //===============================================================//

    public static void showSyncToast()
    {
        if(!shownSyncToast)
        {
            shownSyncToast = true;
            Minecraft.getInstance().gui.toastManager().addToast(new MessageToast(Component.translatable("hats.toast.sync.title"), Component.translatable("hats.toast.sync.subtitle")));
        }
    }

    /**
     * On servers without the mod, we hand out the hats ourselves. Nobody else will see these.
     */
    public static void assignClientOnlyHat(LivingEntity living)
    {
        if(HatHandler.clientServerHasMod || connectedTicks <= 100) //the server might still tell us that it has the mod
        {
            return;
        }

        Random rand = new Random(Math.abs((Minecraft.getInstance().getUser().getName() + living.getUUID()).hashCode()) * 425480085L); //Chat contributed random
        List<HatInfo> infos = HatResourceHandler.HATS.values().stream().sorted((a, b) -> a.name.compareTo(b.name)).toList();
        if(infos.isEmpty() || rand.nextDouble() >= HatsClient.config.hatChance)
        {
            HatHandler.assignNoHat(living);
            return;
        }

        HatInfo info = infos.get(rand.nextInt(infos.size()));
        HatsSavedData.HatPart hatPart = new HatsSavedData.HatPart(info.name);
        hatPart.count = 1;
        hatPart.isShowing = true;
        info.assignAccessoriesToPart(hatPart, living);
        HatHandler.setHatPart(living, hatPart);
    }
}
