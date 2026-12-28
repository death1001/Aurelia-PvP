package pvp.malga;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import software.bernie.geckolib.model.GeoModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/** Deterministic studio sampler. Render one actual pose for each 20 Hz source sample. */
final class Reel {
    record Take(String name,int t,JsonObject channels,float heat){}
    static final List<Take> takes=new ArrayList<>();
    static final Set<String> joints=new TreeSet<>();
    static int cursor,drawn=-1;
    static volatile boolean ready,started;
    static long start;
    static float emission=1;
    static JsonObject read(String path){
        try(var in=Reel.class.getResourceAsStream("/assets/malga/"+path)){
            return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static void init(){
        var data=read("animations/malga.animation.json").getAsJsonObject("animations");
        var marks=read("motion.json");
        for(var entry:marks.entrySet()){
            String name=entry.getKey();
            var mark=entry.getValue().getAsJsonObject();
            var channels=data.getAsJsonObject("animation.malga."+name).getAsJsonObject("bones");
            joints.addAll(channels.keySet());
            for(int i=0;i<=mark.get("duration").getAsInt();i++){
                takes.add(new Take(name,i,channels,mark.getAsJsonArray("heat").get(i).getAsFloat()));
            }
        }
        started=true;
    }
    static void sample(GeoModel<Studio.Stand> model){
        if(!ready)return;
        if(!started)init();
        if(cursor>=takes.size())return;
        var take=takes.get(cursor);
        var key=Double.toString(take.t()/20.0);
        Studio.hot=take.name().equals("inferno_star")||take.name().equals("death")||
          take.name().equals("phase2_transition")&&take.t()>=24||take.heat()>.84f;
        emission=take.name().equals("death")?Math.min(1,(60-take.t())/16f):Math.min(1,.75f+take.heat()*.25f);
        for(String name:joints){
            var bone=model.getBone(name).orElseThrow();
            var ch=take.channels().getAsJsonObject(name);
            bone.setRotX(0);bone.setRotY(0);bone.setRotZ(0);
            bone.setPosX(0);bone.setPosY(0);bone.setPosZ(0);
            if(ch==null)continue;
            if(ch.has("rotation")){
                var r=ch.getAsJsonObject("rotation").getAsJsonArray(key);
                bone.setRotX((float)Math.toRadians(-r.get(0).getAsDouble()));
                bone.setRotY((float)Math.toRadians(-r.get(1).getAsDouble()));
                bone.setRotZ((float)Math.toRadians(r.get(2).getAsDouble()));
            }
            if(ch.has("position")){
                var p=ch.getAsJsonObject("position").getAsJsonArray(key);
                bone.setPosX(p.get(0).getAsFloat());bone.setPosY(p.get(1).getAsFloat());bone.setPosZ(p.get(2).getAsFloat());
            }
        }
        drawn=cursor;
    }
    static void record(Minecraft mc){
        if(!ready||!started||drawn!=cursor||cursor>=takes.size())return;
        var take=takes.get(cursor);
        String file=String.format(Locale.ROOT,"%04d_%s_%03d.png",cursor,take.name(),take.t());
        if(take.t()==0)System.out.println("[REEL] "+file+" "+mc.options.graphicsMode().get());
        Screenshot.grab(new File(Studio.OUT),file,mc.getMainRenderTarget(),msg->{});
        if(++cursor==takes.size()){
            start=System.currentTimeMillis();
            System.out.println("[REEL] finished "+cursor);
        }
    }
}

