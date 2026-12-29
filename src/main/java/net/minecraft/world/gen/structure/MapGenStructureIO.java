package net.minecraft.world.gen.structure;

import com.google.common.collect.Maps;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class MapGenStructureIO
{
    private static final Logger logger = LogManager.getLogger();
    private static Map < String, Class <? extends StructureStart >> startNameToClassMap = Maps. < String, Class <? extends StructureStart >> newHashMap();
    private static Map < Class <? extends StructureStart > , String > startClassToNameMap = Maps. < Class <? extends StructureStart > , String > newHashMap();
    private static Map < String, Class <? extends StructureComponent >> componentNameToClassMap = Maps. < String, Class <? extends StructureComponent >> newHashMap();
    private static Map < Class <? extends StructureComponent > , String > componentClassToNameMap = Maps. < Class <? extends StructureComponent > , String > newHashMap();

    // constructors by id, so loading structures doesn't need Class.newInstance
    private static Map < String, Supplier <? extends StructureStart >> startNameToFactoryMap = Maps. < String, Supplier <? extends StructureStart >> newHashMap();
    private static Map < String, Supplier <? extends StructureComponent >> componentNameToFactoryMap = Maps. < String, Supplier <? extends StructureComponent >> newHashMap();

    private static <T extends StructureStart> void registerStructure(Class<T> startClass, Supplier<T> factory, String structureName)
    {
        startNameToFactoryMap.put(structureName, factory);
        startNameToClassMap.put(structureName, startClass);
        startClassToNameMap.put(startClass, structureName);
    }

    static <T extends StructureComponent> void registerStructureComponent(Class<T> componentClass, Supplier<T> factory, String componentName)
    {
        componentNameToFactoryMap.put(componentName, factory);
        componentNameToClassMap.put(componentName, componentClass);
        componentClassToNameMap.put(componentClass, componentName);
    }

    public static String getStructureStartName(StructureStart start)
    {
        return (String)startClassToNameMap.get(start.getClass());
    }

    public static String getStructureComponentName(StructureComponent component)
    {
        return (String)componentClassToNameMap.get(component.getClass());
    }

    public static StructureStart getStructureStart(NBTTagCompound tagCompound, World worldIn)
    {
        StructureStart structurestart = null;

        try
        {
            Supplier <? extends StructureStart > factory = startNameToFactoryMap.get(tagCompound.getString("id"));

            if (factory != null)
            {
                structurestart = factory.get();
            }
        }
        catch (Exception exception)
        {
            logger.warn("Failed Start with id " + tagCompound.getString("id"));
            exception.printStackTrace();
        }

        if (structurestart != null)
        {
            structurestart.readStructureComponentsFromNBT(worldIn, tagCompound);
        }
        else
        {
            logger.warn("Skipping Structure with id " + tagCompound.getString("id"));
        }

        return structurestart;
    }

    public static StructureComponent getStructureComponent(NBTTagCompound tagCompound, World worldIn)
    {
        StructureComponent structurecomponent = null;

        try
        {
            Supplier <? extends StructureComponent > factory = componentNameToFactoryMap.get(tagCompound.getString("id"));

            if (factory != null)
            {
                structurecomponent = factory.get();
            }
        }
        catch (Exception exception)
        {
            logger.warn("Failed Piece with id " + tagCompound.getString("id"));
            exception.printStackTrace();
        }

        if (structurecomponent != null)
        {
            structurecomponent.readStructureBaseNBT(worldIn, tagCompound);
        }
        else
        {
            logger.warn("Skipping Piece with id " + tagCompound.getString("id"));
        }

        return structurecomponent;
    }

    static
    {
        registerStructure(StructureMineshaftStart.class, StructureMineshaftStart::new, "Mineshaft");
        registerStructure(MapGenVillage.Start.class, MapGenVillage.Start::new, "Village");
        registerStructure(MapGenNetherBridge.Start.class, MapGenNetherBridge.Start::new, "Fortress");
        registerStructure(MapGenStronghold.Start.class, MapGenStronghold.Start::new, "Stronghold");
        registerStructure(MapGenScatteredFeature.Start.class, MapGenScatteredFeature.Start::new, "Temple");
        registerStructure(StructureOceanMonument.StartMonument.class, StructureOceanMonument.StartMonument::new, "Monument");
        StructureMineshaftPieces.registerStructurePieces();
        StructureVillagePieces.registerVillagePieces();
        StructureNetherBridgePieces.registerNetherFortressPieces();
        StructureStrongholdPieces.registerStrongholdPieces();
        ComponentScatteredFeaturePieces.registerScatteredFeaturePieces();
        StructureOceanMonumentPieces.registerOceanMonumentPieces();
    }
}
