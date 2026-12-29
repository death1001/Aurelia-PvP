
package pvp.malga;

import java.util.Map;
import java.lang.reflect.Field;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

/** Entity-local vanilla max-health slot; never alters the global RangedAttribute cap.
 * The stock combat code, GUI, /attribute, NBT and client packets all use this same map. */
final class DukeVitality {
    static final int HP=1200;
    private static Field instances(){
        // Mojmap in the mapped GameTest JVM; SRG in the shipping Forge runtime.
        try {Field f=AttributeMap.class.getDeclaredField("attributes");f.setAccessible(true);return f;}
        catch(NoSuchFieldException prod){return ObfuscationReflectionHelper.findField(AttributeMap.class,"f_22139_");}
    }
    private static final Field INSTANCES=instances();
    @SuppressWarnings("unchecked")
    static void attach(AttributeMap map){
        try {
            Map<Attribute,AttributeInstance> slots=(Map<Attribute,AttributeInstance>)INSTANCES.get(map);
            AttributeInstance fixed=new AttributeInstance(Attributes.MAX_HEALTH,map.getDirtyAttributes()::add){
                @Override public double getValue(){return HP;}
                @Override public void load(net.minecraft.nbt.CompoundTag tag){super.load(tag);setBaseValue(HP);}
                @Override public void setBaseValue(double ignored){super.setBaseValue(HP);}
            };
            AttributeInstance previous=slots.put(Attributes.MAX_HEALTH,fixed);
            if(previous!=null)map.getDirtyAttributes().remove(previous);
            fixed.setBaseValue(HP);
        } catch(IllegalAccessException e){throw new IllegalStateException("Cannot attach Malga's fixed health",e);}
    }
}
