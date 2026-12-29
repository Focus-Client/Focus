package net.optifine.entity.model;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelOcelot;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderOcelot;
import net.minecraft.entity.passive.EntityOcelot;

public class ModelAdapterOcelot extends ModelAdapter
{
    private static Map<String, Integer> mapPartFields = null;

    public ModelAdapterOcelot()
    {
        super(EntityOcelot.class, "ocelot", 0.4F);
    }

    public ModelBase makeModel()
    {
        return new ModelOcelot();
    }

    public ModelRenderer getModelRenderer(ModelBase model, String modelPart)
    {
        if (!(model instanceof ModelOcelot))
        {
            return null;
        }
        else
        {
            ModelOcelot modelocelot = (ModelOcelot)model;

            if (modelPart.equals("back_left_leg"))
            {
                return (ModelRenderer)modelocelot.ocelotBackLeftLeg;
            }

            if (modelPart.equals("back_right_leg"))
            {
                return (ModelRenderer)modelocelot.ocelotBackRightLeg;
            }

            if (modelPart.equals("front_left_leg"))
            {
                return (ModelRenderer)modelocelot.ocelotFrontLeftLeg;
            }

            if (modelPart.equals("front_right_leg"))
            {
                return (ModelRenderer)modelocelot.ocelotFrontRightLeg;
            }

            if (modelPart.equals("tail"))
            {
                return (ModelRenderer)modelocelot.ocelotTail;
            }

            if (modelPart.equals("tail2"))
            {
                return (ModelRenderer)modelocelot.ocelotTail2;
            }

            if (modelPart.equals("head"))
            {
                return (ModelRenderer)modelocelot.ocelotHead;
            }

            if (modelPart.equals("body"))
            {
                return (ModelRenderer)modelocelot.ocelotBody;
            }

            else
            {
                return null;
            }
        }
    }

    public String[] getModelRendererNames()
    {
        return new String[] {"back_left_leg", "back_right_leg", "front_left_leg", "front_right_leg", "tail", "tail2", "head", "body"};
    }

    private static Map<String, Integer> getMapPartFields()
    {
        if (mapPartFields != null)
        {
            return mapPartFields;
        }
        else
        {
            mapPartFields = new HashMap();
            mapPartFields.put("back_left_leg", Integer.valueOf(0));
            mapPartFields.put("back_right_leg", Integer.valueOf(1));
            mapPartFields.put("front_left_leg", Integer.valueOf(2));
            mapPartFields.put("front_right_leg", Integer.valueOf(3));
            mapPartFields.put("tail", Integer.valueOf(4));
            mapPartFields.put("tail2", Integer.valueOf(5));
            mapPartFields.put("head", Integer.valueOf(6));
            mapPartFields.put("body", Integer.valueOf(7));
            return mapPartFields;
        }
    }

    public IEntityRenderer makeEntityRender(ModelBase modelBase, float shadowSize)
    {
        RenderManager rendermanager = Minecraft.getMinecraft().getRenderManager();
        RenderOcelot renderocelot = new RenderOcelot(rendermanager, modelBase, shadowSize);
        return renderocelot;
    }
}
