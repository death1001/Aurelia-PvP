"""Generate a private opt-in extension of the prior real keyboard suite."""
from pathlib import Path
s=Path('src/court/java/test/CourtWitness.java').read_text()
def patch(a,b):
 global s
 assert s.count(a)==1,a
 s=s.replace(a,b)
patch("tick>3000","tick>4000")
patch("if(i==6&&j>=150&&j<450)", """if(i==6&&j==1090){d.remove("cdQ");d.putInt("sun",8);keys.add(90);}
        if(i==6&&j==1091)keys.add(-90);
        if(i==6&&j>=150&&j<450)""")
patch('++clientTick;','++clientTick;\n            if(clientTick==2){\n                must("null".equals(System.getenv("ALSOFT_DRIVERS")),"QA audio must stay on null backend");\n                mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(1.0);\n                mc.getSoundManager().updateSourceVolume(net.minecraft.sounds.SoundSource.MASTER,1f);\n            }')

patch('790,1280,1360,1440,1520,1600,1690,1790,1900','790,1940,2020,2100,2180,2260,2760,2860,2970,2360')
patch('while(i+1<starts.length&&t>=starts[i+1])i++;','while(i+1<15&&t>=starts[i+1])i++;if(t>=2360&&t<2760)i=15;')
patch('ZXCBVVCXXXXBXBB','ZXCBVVCXXXXBXBBR')
patch('if(i==14&&j==35)', '''if(i==6&&j>=460&&j<1060){
            int k=(j-460)%30;
            if(k==0||k==24)overlap(j<760?4:8,k==24);
        }
        if(i==14&&j==35)''')
patch('    static void reinforce()', '''    // Synthetic actors, actual protocol 14 S2C through the integrated server channel.
    static void overlap(int count,boolean stop)throws Exception{
        var f=pvp.eclipseking.KingSync.class.getDeclaredField("NET");f.setAccessible(true);
        var channel=(net.minecraftforge.network.simple.SimpleChannel)f.get(null);
        long t=king.level().getGameTime();
        long before=System.nanoTime();
        for(int n=0;n<count;n++){
            double a=2*Math.PI*n/count;
            var origin=king.position().add(5*Math.sin(a),0,5*Math.cos(a));
            var packet=new pvp.eclipseking.KingSync.SkillView(new UUID(500,n),new UUID(501,n),6,t,origin,origin,0,-1,2,List.of(),stop,"minecraft:overworld");
            channel.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(()->king),packet);
        }
        System.out.println("BATCH "+count+" "+stop+" "+(System.nanoTime()-before));
    }
    @SubscribeEvent public static void audio(net.minecraftforge.client.event.sound.PlaySoundEvent e){
        var a=e.getOriginalSound();
        if(a!=null&&"eclipseking".equals(a.getLocation().getNamespace()))
            System.out.println("CUE "+scenario+" "+(scenario<0?0:tick-idleTick-starts[scenario])+" "+a.getLocation().getPath());
    }
    @SubscribeEvent public static void channel(net.minecraftforge.client.event.sound.PlaySoundSourceEvent e){
        var a=e.getSound();
        if(a!=null&&"eclipseking".equals(a.getLocation().getNamespace()))
            System.out.println("SOURCE "+scenario+" "+(scenario<0?0:tick-idleTick-starts[scenario])+" "+a.getLocation().getPath()+" "+a.getVolume()+" "+a.getPitch());
    }
    static void reinforce()''')
patch('if(i==5||i==6&&j==5)', '''if(i==3||i==11||i==13||i==14){
            var field=Class.forName("pvp.eclipseking.client.CourtAudio").getDeclaredField("breaths");
            field.setAccessible(true);System.out.println("BREATH "+i+" "+j+" "+((Map<?,?>)field.get(null)).size());
        }
        if(i==6&&j>=460){
            int n=pvp.eclipseking.KingSync.skills().size();
            System.out.println("STACK "+j+" "+n);
            if((j==475||j==775)&&seen.add("group"+j))capture(mc,"group"+j+".png");
        }
        if(i==5||i==6&&j==5)''')
patch('case 7->new int[]{18,39};','case 7->new int[]{18,39};case 15->v.kind()==11?new int[]{54,95,100}:new int[]{145};')
patch('if(i==11&&j==43','if(i==15){aim=new net.minecraft.world.phys.Vec3(.5,130,.5);pitch=9;distance=31;}\n            if(i==11&&j==43')
patch('case 0->new int[]{16,20,23};','case 0->new int[]{9,20};')
patch('case 1->new int[]{8,15,19,20,22};','case 1->new int[]{15,22};')
patch('j==48||j==51||j==75||j==77||j==125||j==130','j==51||j==77||j==125')
patch('if(t<155)return;', 'if(t==200&&Boolean.getBoolean("king.release.boot")){System.out.println("SOLAR END");done=true;return;}if(t<155)return;')
p=Path('run/solarV-driver/test/CourtWitness.java')
p.parent.mkdir(parents=True,exist_ok=True)
p.write_text(s,encoding='utf8')

# Use both existing verdict paths in sequence in the automated dual-graphics launcher.
p=Path('run/solarV-tribunal/test')
p.mkdir(parents=True,exist_ok=True)
(p/'CrownWitness.java').write_text('package test; @net.minecraftforge.fml.common.Mod("crownwitness") public class CrownWitness {}')
s=Path('src/witness/java/test/JudgmentWitness.java').read_text(encoding='utf8')
s=s.replace('Boolean.getBoolean("king.judgment.regularKill")','System.getProperty("taotie.vfx.capture","").contains("g2_fabulous")')
(p/'JudgmentWitness.java').write_text(s,encoding='utf8')
