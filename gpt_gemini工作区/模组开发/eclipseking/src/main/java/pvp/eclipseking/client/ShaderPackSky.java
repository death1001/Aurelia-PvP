package pvp.eclipseking.client;

import java.lang.reflect.Method;
import net.minecraftforge.fml.ModList;

// Optional public Iris API, cached; no hard Oculus dependency on either physical side.
final class ShaderPackSky {
    private static boolean checked;
    private static Object api;
    private static Method enabled;
    static boolean active(){
        if(!checked){
            checked=true;
            if(ModList.get().isLoaded("oculus") || ModList.get().isLoaded("iris"))try {
                Class<?> cls=Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                api=cls.getMethod("getInstance").invoke(null);enabled=cls.getMethod("isShaderPackInUse");
            }catch(ReflectiveOperationException | LinkageError unavailable){enabled=null;}
        }
        if(enabled!=null)try{return Boolean.TRUE.equals(enabled.invoke(api));}
        catch(ReflectiveOperationException unavailable){enabled=null;}
        return false;
    }
}
