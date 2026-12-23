package me.ichun.mods.hats.client.render;

import me.ichun.mods.hats.common.Hats;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * The hat launcher, made in Tabula by iChun. The head in the glass has a layer of its own as it uses the player's skin.
 */
public class ModelHatLauncher
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Hats.id("hat_launcher"), "main");
    public static final ModelLayerLocation HEAD_LAYER = new ModelLayerLocation(Hats.id("hat_launcher"), "head");

    public static final float BARREL_ROLL = Mth.PI / 4F;

    public static LayerDefinition createLayer()
    {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("grip", CubeListBuilder.create().texOffs(50, 0).addBox(-1F, 0F, -1F, 2F, 6F, 2F), PartPose.ZERO);

        PartDefinition barrel = root.addOrReplaceChild("barrel", CubeListBuilder.create().texOffs(32, 11).addBox(-2F, -2F, -4.5F, 4F, 4F, 7F), PartPose.rotation(0F, 0F, BARREL_ROLL));

        CubeListBuilder gas = CubeListBuilder.create().texOffs(30, 0).addBox(-6F, -1F, -3.2F, 4F, 2F, 2F);
        barrel.addOrReplaceChild("gas_right", gas, PartPose.ZERO);
        barrel.addOrReplaceChild("gas_left", gas, PartPose.rotation(0F, 0F, Mth.HALF_PI));

        CubeDeformation thin = new CubeDeformation(0F, -0.25F, 0F);
        CubeListBuilder glass = CubeListBuilder.create().texOffs(32, 0).addBox(-2F, -2.75F, -14F, 4F, 1F, 10F, thin);
        barrel.addOrReplaceChild("glass1", CubeListBuilder.create().texOffs(32, 0).addBox(-2F, 1.75F, -14F, 4F, 1F, 10F, thin), PartPose.ZERO);
        barrel.addOrReplaceChild("glass2", glass, PartPose.ZERO);
        barrel.addOrReplaceChild("glass3", glass, PartPose.rotation(0F, 0F, -Mth.HALF_PI));
        barrel.addOrReplaceChild("glass4", glass, PartPose.rotation(0F, 0F, Mth.HALF_PI));

        return LayerDefinition.create(mesh, 64, 32);
    }

    public static LayerDefinition createHeadLayer()
    {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition barrel = mesh.getRoot().addOrReplaceChild("barrel", CubeListBuilder.create(), PartPose.rotation(0F, 0F, BARREL_ROLL));
        CubeListBuilder head = CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4F, -6.75F, -3F, 8F, 8F, 8F, new CubeDeformation(-3.25F))
                .texOffs(32, 0).addBox(-4F, -6.75F, -3F, 8F, 8F, 8F, new CubeDeformation(-3.15625F));
        barrel.addOrReplaceChild("head_right", head, PartPose.rotation(0F, Mth.PI, 0F));
        barrel.addOrReplaceChild("head_left", head, PartPose.rotation(0F, Mth.PI, -Mth.HALF_PI));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
