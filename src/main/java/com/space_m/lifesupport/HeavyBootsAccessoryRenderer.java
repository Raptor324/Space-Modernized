package com.space_m.lifesupport;

import com.hbm_m.client.render.armor.ArmorAccessoryRegistry;
import com.hbm_m.client.render.armor.ArmorAccessoryRenderer;
import com.hbm_m.platform.RenderHooks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.space_m.SpaceMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * 1:1 NTM Space {@code ItemModHeavyBoots.armorRender}: renders the standalone-worn heavy boots
 * using vanilla outer armor leg geometry with {@code space_m:textures/armor/heavy_boots.png}.
 */
public final class HeavyBootsAccessoryRenderer implements ArmorAccessoryRenderer {

    public static final HeavyBootsAccessoryRenderer INSTANCE = new HeavyBootsAccessoryRenderer();

    private static final ResourceLocation TEX_HEAVY_BOOTS = SpaceMod.id("textures/armor/heavy_boots.png");

    private record BakedBoots(ModelPart leftLeg, ModelPart rightLeg) {}

    private volatile BakedBoots baked;

    private HeavyBootsAccessoryRenderer() {
        ArmorAccessoryRegistry.registerCacheInvalidator(this::invalidate);
    }

    public void invalidate() {
        baked = null;
    }

    private BakedBoots ensureBaked() {
        BakedBoots current = baked;
        if (current != null) {
            return current;
        }
        ModelPart root = Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR);
        BakedBoots created = new BakedBoots(root.getChild("left_leg"), root.getChild("right_leg"));
        baked = created;
        return created;
    }

    @Override
    public boolean requiresModStack() {
        return false;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light,
                       LivingEntity entity, HumanoidModel<?> parentModel,
                       EquipmentSlot slot, ItemStack stack, float partialTick) {
        BakedBoots boots = ensureBaked();
        boots.leftLeg().copyFrom(parentModel.leftLeg);
        boots.rightLeg().copyFrom(parentModel.rightLeg);

        VertexConsumer vc = buffer.getBuffer(RenderType.armorCutoutNoCull(TEX_HEAVY_BOOTS));
        pose.pushPose();
        RenderHooks.applyHumanoidBabyScale(pose, parentModel, false);
        boots.leftLeg().render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        boots.rightLeg().render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
