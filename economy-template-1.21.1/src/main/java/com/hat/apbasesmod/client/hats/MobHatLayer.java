package com.hat.apbasesmod.client.hats;

import java.util.List;

import com.hat.apbasesmod.APBasesMod;
import com.hat.apbasesmod.hats.HatNames;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Dibuja los sombreros de los easter eggs (ver HatNames) sobre la cabeza de cualquier mob, ajustados a su ancho.
 * Los modelos están en models/item y se pueden reemplazar por otros de Blockbench: el centro de la base del
 * sombrero va en X 8, Y 0, Z 8, pensado para una cabeza de 8 píxeles de ancho.
 */
public class MobHatLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final ModelResourceLocation TOP_HAT = model("cow_hat");
    private static final ModelResourceLocation HOT_HAT = model("hot_hat"); // blanco con lazo negro
    private static final ModelResourceLocation LI_HAT = model("li_hat");
    public static final List<ModelResourceLocation> MODELS = List.of(TOP_HAT, HOT_HAT, LI_HAT);

    private static final float GROWTH_PER_STAGE = 0.4F; // la cuarta vez mide 2,2 veces el tamaño original
    private static final int HOT_COLOR = 0xFFFF5050;

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(APBasesMod.MODID, "item/" + name));
    }

    public MobHatLayer(RenderLayerParent<T, M> renderer) {
        super(renderer);
    }

    /** Agrega el sombrero a un tipo de mob, sin importar cuál sea su modelo. */
    public static <T extends LivingEntity, M extends EntityModel<T>> void addTo(LivingEntityRenderer<T, M> renderer) {
        renderer.addLayer(new MobHatLayer<>(renderer));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
        Component name = entity.getCustomName();
        if (name == null || !(entity instanceof Mob) || entity.isInvisible()) {
            return;
        }
        if (HatNames.isHot(name)) {
            // El mismo mob otra vez, teñido de rojo, encima del original.
            renderColoredCutoutModel(getParentModel(), getTextureLocation(entity), pose, buffer, light, entity, HOT_COLOR);
        }
        int stage = HatNames.stage(name);
        if (stage == HatNames.HOT_STAGE) {
            renderHat(HOT_HAT, 1.0F, pose, buffer, light); // al llegar a "hot" vuelve al tamaño inicial
        } else if (stage > 0) {
            renderHat(TOP_HAT, 1.0F + (stage - 1) * GROWTH_PER_STAGE, pose, buffer, light);
        } else if (HatNames.isLi(name)) {
            renderHat(LI_HAT, 1.0F, pose, buffer, light);
        }
    }

    private void renderHat(ModelResourceLocation model, float size, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        float headWidth = MobHead.moveToTop(getParentModel(), pose);
        if (headWidth > 0) {
            float scale = size * headWidth / 8.0F;
            pose.scale(-scale, -scale, scale); // los modelos de entidad están con el eje Y invertido
            pose.translate(-0.5F, 0.0F, -0.5F);
            Minecraft minecraft = Minecraft.getInstance();
            BakedModel hat = minecraft.getModelManager().getModel(model);
            minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                    buffer.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)), null, hat,
                    1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }
}
