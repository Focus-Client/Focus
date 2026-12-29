package net.optifine.entity.model;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRabbit;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderRabbit;
import net.minecraft.entity.passive.EntityRabbit;

public class ModelAdapterRabbit extends ModelAdapter
{
    private static Map<String, Integer> mapPartFields = null;

    public ModelAdapterRabbit()
    {
        super(EntityRabbit.class, "rabbit", 0.3F);
    }

    public ModelBase makeModel()
    {
        return new ModelRabbit();
    }

    public ModelRenderer getModelRenderer(ModelBase model, String modelPart)
    {
        if (!(model instanceof ModelRabbit))
        {
            return null;
        }
        else
        {
            ModelRabbit modelrabbit = (ModelRabbit)model;

            if (modelPart.equals("left_foot"))
            {
                return (ModelRenderer)modelrabbit.rabbitLeftFoot;
            }

            if (modelPart.equals("right_foot"))
            {
                return (ModelRenderer)modelrabbit.rabbitRightFoot;
            }

            if (modelPart.equals("left_thigh"))
            {
                return (ModelRenderer)modelrabbit.rabbitLeftThigh;
            }

            if (modelPart.equals("right_thigh"))
            {
                return (ModelRenderer)modelrabbit.rabbitRightThigh;
            }

            if (modelPart.equals("body"))
            {
                return (ModelRenderer)modelrabbit.rabbitBody;
            }

            if (modelPart.equals("left_arm"))
            {
                return (ModelRenderer)modelrabbit.rabbitLeftArm;
            }

            if (modelPart.equals("right_arm"))
            {
                return (ModelRenderer)modelrabbit.rabbitRightArm;
            }

            if (modelPart.equals("head"))
            {
                return (ModelRenderer)modelrabbit.rabbitHead;
            }

            if (modelPart.equals("right_ear"))
            {
                return (ModelRenderer)modelrabbit.rabbitRightEar;
            }

            if (modelPart.equals("left_ear"))
            {
                return (ModelRenderer)modelrabbit.rabbitLeftEar;
            }

            if (modelPart.equals("tail"))
            {
                return (ModelRenderer)modelrabbit.rabbitTail;
            }

            if (modelPart.equals("nose"))
            {
                return (ModelRenderer)modelrabbit.rabbitNose;
            }

            else
            {
                return null;
            }
        }
    }

    public String[] getModelRendererNames()
    {
        return new String[] {"left_foot", "right_foot", "left_thigh", "right_thigh", "body", "left_arm", "right_arm", "head", "right_ear", "left_ear", "tail", "nose"};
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
            mapPartFields.put("left_foot", Integer.valueOf(0));
            mapPartFields.put("right_foot", Integer.valueOf(1));
            mapPartFields.put("left_thigh", Integer.valueOf(2));
            mapPartFields.put("right_thigh", Integer.valueOf(3));
            mapPartFields.put("body", Integer.valueOf(4));
            mapPartFields.put("left_arm", Integer.valueOf(5));
            mapPartFields.put("right_arm", Integer.valueOf(6));
            mapPartFields.put("head", Integer.valueOf(7));
            mapPartFields.put("right_ear", Integer.valueOf(8));
            mapPartFields.put("left_ear", Integer.valueOf(9));
            mapPartFields.put("tail", Integer.valueOf(10));
            mapPartFields.put("nose", Integer.valueOf(11));
            return mapPartFields;
        }
    }

    public IEntityRenderer makeEntityRender(ModelBase modelBase, float shadowSize)
    {
        RenderManager rendermanager = Minecraft.getMinecraft().getRenderManager();
        RenderRabbit renderrabbit = new RenderRabbit(rendermanager, modelBase, shadowSize);
        return renderrabbit;
    }
}
