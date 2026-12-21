package com.hat.apbasesmod.client;

import java.util.Locale;
import java.util.Map;

import com.hat.apbasesmod.APBasesMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.CowModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Cow;

/**
 * Easter egg: según el nombre que se le ponga con una etiqueta, la vaca lleva un sombrero (ver HATS).
 * Solo es visual y lo dibuja cada cliente. Los modelos están en models/item: se pueden reemplazar por otros
 * de Blockbench. El centro de la base del sombrero va en X 8, Y 0, Z 8.
 */
public class CowHatLayer extends RenderLayer<Cow, CowModel<Cow>> {
    /** Nombre de la vaca (en minúsculas) -> modelo del sombrero. Para agregar otro, se suma una línea acá. */
    public static final Map<String, ModelResourceLocation> HATS = Map.of(
            "hat", model("cow_hat"),   // sombrero de copa
            "li", model("li_hat"));    // sombrero cónico de paja

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(APBasesMod.MODID, "item/" + name));
    }

    public CowHatLayer(RenderLayerParent<Cow, CowModel<Cow>> renderer) {
        super(renderer);
    }

    /** El sombrero que le corresponde a la vaca por su nombre, o null si no lleva ninguno. */
    private static ModelResourceLocation hatFor(Cow cow) {
        Component name = cow.getCustomName();
        return name == null ? null : HATS.get(name.getString().trim().toLowerCase(Locale.ROOT));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int packedLight, Cow cow, float limbSwing,
                       float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        ModelResourceLocation hatModel = hatFor(cow);
        if (cow.isInvisible() || hatModel == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel hat = minecraft.getModelManager().getModel(hatModel);

        pose.pushPose();
        if (cow.isBaby()) {
            // Mismo desplazamiento que CowModel le aplica a la cabeza de los terneros.
            pose.translate(0.0F, 10.0F / 16.0F, 4.0F / 16.0F);
        }
        getParentModel().getHead().translateAndRotate(pose); // sigue el movimiento de la cabeza
        pose.translate(0.0F, -4.0F / 16.0F, -3.0F / 16.0F);  // centro de la parte de arriba de la cabeza
        pose.scale(-1.0F, -1.0F, 1.0F);                      // los modelos de entidad están con el eje Y invertido
        pose.translate(-0.5F, 0.0F, -0.5F);

        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS)), null, hat,
                1.0F, 1.0F, 1.0F, packedLight, LivingEntityRenderer.getOverlayCoords(cow, 0.0F));
        pose.popPose();
    }
}
