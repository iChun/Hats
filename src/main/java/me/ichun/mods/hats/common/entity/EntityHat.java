package me.ichun.mods.hats.common.entity;

import me.ichun.mods.hats.common.Hats;
import me.ichun.mods.hats.common.advancement.Advancements;
import me.ichun.mods.hats.common.hats.HatHandler;
import me.ichun.mods.hats.common.hats.HatInfo;
import me.ichun.mods.hats.common.hats.HatResourceHandler;
import me.ichun.mods.hats.common.network.Payloads;
import me.ichun.mods.hats.common.world.HatsSavedData;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class EntityHat extends Entity
{
    private static final EntityDimensions NO_HAT_SIZE = EntityDimensions.fixed(0.1F, 0.1F);

    private EntityDimensions hatSize = NO_HAT_SIZE;
    public float[] hatDims = new float[] { 0F, 0F, 0F, 0F, 0F, 0F };

    private @Nullable UUID lastInteractedEntity;
    private boolean leftEntity;
    private int age;
    private int knockback;
    private boolean isRogue; //the hat came off another entity after being launched

    //client side rotation, purely visual
    public float lastRotX;
    public float lastRotY;

    public float rotX;
    public float rotY;

    public float rotFactorX;
    public float rotFactorY;

    public EntityHat(EntityType<? extends EntityHat> type, Level level)
    {
        super(type, level);

        rotFactorX = (random.nextFloat() * 2F - 1F) * 45F;
        rotFactorY = (random.nextFloat() * 2F - 1F) * 45F;

        onAttachedSet(Hats.HAT_ATTACHMENT).register((oldPart, newPart) -> calculateNewHatSize());
    }

    /**
     * Pops the hat off the entity, the entity won't have a hat after.
     */
    public static void takeHatFrom(LivingEntity target)
    {
        EntityHat hat = new EntityHat(Hats.EntityTypes.HAT, target.level()).setHatPart(HatHandler.getHatPart(target)).setLastInteracted(target);
        hat.moveToHead(target, target.getX(), target.getZ());
        hat.setDeltaMovement(popMotion(target));
        target.level().addFreshEntity(hat);

        HatHandler.setHatPart(target, new HatsSavedData.HatPart());
        Payloads.sendRehatify(target);
    }

    private static Vec3 popMotion(Entity entity)
    {
        return new Vec3(entity.getRandom().nextGaussian() * 0.2F, 0.2F + entity.getRandom().nextFloat() * 0.2F, entity.getRandom().nextGaussian() * 0.2F);
    }

    public static void playSound(Entity entity, SoundEvent sound, SoundSource source, float volume, float pitch)
    {
        entity.level().playSound(null, entity.getX(), entity.getEyeY(), entity.getZ(), sound, source, volume, pitch + (entity.getRandom().nextFloat() * 2F - 1F) * 0.075F);
    }

    public void moveToHead(LivingEntity living, double x, double z)
    {
        snapTo(x, living.getEyeY() - ((hatDims[1] - hatDims[0]) / 32F) / 1.8F, z, living.getYRot(), living.getXRot());
    }

    public EntityHat setHatPart(HatsSavedData.HatPart part)
    {
        HatHandler.setHatPart(this, part);
        return this;
    }

    public HatsSavedData.HatPart getHatPart()
    {
        return HatHandler.getHatPart(this);
    }

    public int getAge()
    {
        return age;
    }

    public EntityHat setLastInteracted(LivingEntity living)
    {
        lastInteractedEntity = living.getUUID();
        leftEntity = false;
        age = 0;
        return this;
    }

    public void setKnockbackStrength(int i)
    {
        this.knockback = i;
    }

    public void calculateNewHatSize()
    {
        HatsSavedData.HatPart part = getHatPart();
        HatInfo info = HatResourceHandler.getInfo(part);
        if(info != null)
        {
            hatDims = info.getDimensions(part);
            hatSize = EntityDimensions.fixed(Math.max(Math.abs(hatDims[1] - hatDims[0]), Math.abs(hatDims[5] - hatDims[4])) / 16F, Math.abs(hatDims[3] - hatDims[2]) / 16F);
        }
        else
        {
            hatSize = NO_HAT_SIZE;
        }
        refreshDimensions();
    }

    public void shoot(Entity shooter, float magnitude, float inaccuracy)
    {
        Vec3 motion = shooter.getLookAngle()
                .add(random.nextGaussian() * 0.0075D * inaccuracy, random.nextGaussian() * 0.0075D * inaccuracy, random.nextGaussian() * 0.0075D * inaccuracy)
                .scale(magnitude);
        setDeltaMovement(motion);
        setYRot((float)(Mth.atan2(motion.x, motion.z) * Mth.RAD_TO_DEG));
        setXRot((float)(Mth.atan2(motion.y, motion.horizontalDistance()) * Mth.RAD_TO_DEG));
        yRotO = getYRot();
        xRotO = getXRot();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        return hatSize != null ? hatSize : NO_HAT_SIZE; //called by the super constructor
    }

    @Override
    public void tick()
    {
        super.tick();

        if(isRemoved())
        {
            return;
        }

        age++;
        if(age > Hats.configServer.hatEntityLifespan && !level().isClientSide())
        {
            discard();
            return;
        }

        //Remember the prevs
        xo = getX();
        yo = getY();
        zo = getZ();

        lastRotX = rotX;
        lastRotY = rotY;

        boolean wasCollided = horizontalCollision || verticalCollision;

        //taken from ItemEntity
        if(isInWater() && getFluidHeight(FluidTags.WATER) > getEyeHeight())
        {
            applyFloatMotion(0.99F);
        }
        else if(isInLava() && getFluidHeight(FluidTags.LAVA) > getEyeHeight())
        {
            applyFloatMotion(0.95F);
        }

        if(level() instanceof ServerLevel level)
        {
            LivingEntity hit = findEntityToHat(level);
            if(hit != null && !putHatOn(level, hit))
            {
                discard();
                return;
            }
        }

        //Move entity
        move(MoverType.SELF, getDeltaMovement());

        if(!wasCollided && (horizontalCollision || verticalCollision) && !getHatPart().name.isEmpty())
        {
            if(!level().isClientSide())
            {
                playSound(this, Hats.Sounds.BONK, SoundSource.AMBIENT, 0.5F, 0.85F);
                isRogue = false;
            }
            else
            {
                rotFactorX += (random.nextFloat() * 2F - 1F) * 45F;
                rotFactorY += (random.nextFloat() * 2F - 1F) * 45F;
            }
        }

        //gravity, and air resistance (or friction)
        float drag = onGround() ? 0.8F : 0.98F;
        setDeltaMovement(getDeltaMovement().add(0D, -0.02D, 0D).scale(drag));
        rotFactorX *= drag;
        rotFactorY *= drag;

        rotX += rotFactorX;
        rotY += rotFactorY;
    }

    private @Nullable LivingEntity findEntityToHat(ServerLevel level)
    {
        //Check to see if the origin entity is still colliding with us
        List<Entity> list = level.getEntities(this, getBoundingBox(), e -> e instanceof LivingEntity && !e.isSpectator());
        if(!leftEntity)
        {
            leftEntity = list.stream().noneMatch(entity -> entity.getUUID().equals(lastInteractedEntity));
        }

        //Check for other colliding entities that we can use
        for(Entity entity : list)
        {
            if(canPutOnHat(entity))
            {
                return (LivingEntity)entity;
            }
        }

        //No colliding entities, ray trace our motion
        Vec3 posEye = getEyePosition();
        AABB searchArea = getBoundingBox().expandTowards(getDeltaMovement()).inflate(1D);
        EntityHitResult result = ProjectileUtil.getEntityHitResult(level, this, posEye, posEye.add(getDeltaMovement()), searchArea, this::canPutOnHat, 0.3F);
        return result != null ? (LivingEntity)result.getEntity() : null;
    }

    //returns false if there's no hat left to throw around
    private boolean putHatOn(ServerLevel level, LivingEntity target)
    {
        if(isOnFire())
        {
            target.igniteForSeconds(100F);
        }

        if(knockback > 0)
        {
            Vec3 push = getDeltaMovement().multiply(1D, 0D, 1D).normalize().scale(knockback * 0.6D);
            if(push.lengthSqr() > 0D)
            {
                target.push(push.x, knockback * 0.2D, push.z);
                knockback = 0;
                syncMotion(level, target);
            }
        }

        if(lastInteractedEntity != null && level.getEntity(lastInteractedEntity) instanceof ServerPlayer shooter)
        {
            Advancements.CHANGE_MOB_HAT.trigger(shooter);

            if(target instanceof Pig && target.hasCustomName() && "iChun".equals(target.getCustomName().getString()))
            {
                Advancements.PIG_CHUN_HAT.trigger(shooter);
            }
        }

        HatsSavedData.HatPart newHat = getHatPart().createCopy();
        HatsSavedData.HatPart oldHat = HatHandler.getHatPart(target).createCopy();

        HatHandler.setHatPart(target, newHat);
        if(!(newHat.name.isEmpty() && oldHat.name.isEmpty()))
        {
            Payloads.sendRehatify(target);
        }

        if(target instanceof ServerPlayer player)
        {
            if(HatHandler.useInventory(player))
            {
                //Add the new hat to our inventory
                HatHandler.addHat(player, newHat);

                //Remove old hat from inventory
                if(Hats.configServer.hatLauncherDoesNotRemoveHatFromInventory)
                {
                    oldHat = new HatsSavedData.HatPart(); //prevents from taking over the ori hat
                }
                else
                {
                    HatHandler.removeOneFromInventory(player, oldHat); //remove one hat from the inventory and update inventory
                }
            }

            if(isRogue)
            {
                Advancements.ROGUE_HAT.trigger(player);
            }
        }

        if(oldHat.name.isEmpty() || oldHat.count <= 0)
        {
            return false;
        }

        //We've got the entity's old hat now
        setLastInteracted(target);
        isRogue = true;
        setHatPart(oldHat);
        setDeltaMovement(popMotion(this));
        syncMotion(level, this);
        return true;
    }

    private static void syncMotion(ServerLevel level, Entity entity)
    {
        level.getChunkSource().sendToTrackingPlayersAndSelf(entity, new ClientboundSetEntityMotionPacket(entity));
    }

    private boolean canPutOnHat(Entity e)
    {
        return e instanceof LivingEntity living
                && living.isAlive() && !living.isSpectator()
                && HatHandler.canWearHat(living) //can wear hat?
                && !(e.getUUID().equals(lastInteractedEntity) && !leftEntity) //is it the origin entity
                && !(e instanceof Player && !Hats.configServer.hatLauncherReplacesPlayerHat); //can we hit players
    }

    private void applyFloatMotion(float drag)
    {
        Vec3 motion = getDeltaMovement();
        setDeltaMovement(motion.x * drag, motion.y + (motion.y < 0.06F ? 5.0E-4F : 0.0F), motion.z * drag);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        double size = getBoundingBox().getSize();
        if(Double.isNaN(size))
        {
            size = 1.0D;
        }

        size *= 64.0D * getViewScale() * 2D; //render twice as far?
        return distance < size * size;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder){} //the hat is an attachment

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        lastInteractedEntity = input.read("lastInteractedEntity", UUIDUtil.CODEC).orElse(null);
        leftEntity = input.getBooleanOr("leftEntity", false);
        age = input.getIntOr("age", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        output.storeNullable("lastInteractedEntity", UUIDUtil.CODEC, lastInteractedEntity);
        output.putBoolean("leftEntity", leftEntity);
        output.putInt("age", age);
    }
}
