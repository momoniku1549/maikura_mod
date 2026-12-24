package com.nightfall.regalia.client;

import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.item.MantleArmorItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Model/texture/animation are intentionally independent of armor registration and stats. */
public final class MantleArmorModel extends GeoModel<MantleArmorItem> {
    private static final ResourceLocation MODEL =
        new ResourceLocation(NightfallRegalia.MOD_ID, "geo/ankle_hooded_mantle.geo.json");
    private static final ResourceLocation TEXTURE =
        new ResourceLocation(NightfallRegalia.MOD_ID, "textures/armor/ankle_hooded_mantle.png");
    private static final ResourceLocation ANIMATION =
        new ResourceLocation(NightfallRegalia.MOD_ID, "animations/ankle_hooded_mantle.animation.json");

    @Override public ResourceLocation getModelResource(MantleArmorItem item) { return MODEL; }
    @Override public ResourceLocation getTextureResource(MantleArmorItem item) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(MantleArmorItem item) { return ANIMATION; }
}
