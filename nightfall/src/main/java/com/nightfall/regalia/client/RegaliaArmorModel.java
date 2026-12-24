package com.nightfall.regalia.client;

import com.nightfall.regalia.NightfallRegalia;
import com.nightfall.regalia.item.RegaliaArmorItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Model/texture/animation are intentionally independent of armor registration and stats. */
public final class RegaliaArmorModel extends GeoModel<RegaliaArmorItem> {
    private static final ResourceLocation MODEL =
        new ResourceLocation(NightfallRegalia.MOD_ID, "geo/nightfall_regalia.geo.json");
    private static final ResourceLocation TEXTURE =
        new ResourceLocation(NightfallRegalia.MOD_ID, "textures/armor/nightfall_regalia.png");
    private static final ResourceLocation ANIMATION =
        new ResourceLocation(NightfallRegalia.MOD_ID, "animations/nightfall_regalia.animation.json");

    @Override public ResourceLocation getModelResource(RegaliaArmorItem item) { return MODEL; }
    @Override public ResourceLocation getTextureResource(RegaliaArmorItem item) { return TEXTURE; }
    @Override public ResourceLocation getAnimationResource(RegaliaArmorItem item) { return ANIMATION; }
}
