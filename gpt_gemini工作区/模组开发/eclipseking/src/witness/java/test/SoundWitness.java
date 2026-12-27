package test;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentSkipListSet;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.PlaySoundSourceEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
/** Only compiled with tools/smoke.gradle; never installed in the actual instance. */
@Mod.EventBusSubscriber(modid="crownwitness",value=net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class SoundWitness {
    private static final boolean ENABLED=Boolean.getBoolean("king.sfx.verify");
    private static final Set<String> requests=new ConcurrentSkipListSet<>(), channels=new ConcurrentSkipListSet<>();
    private static boolean inspected, reported, catalogStarted, catalogReported;
    private static java.util.List<ResourceLocation> catalog=java.util.List.of();
    @SubscribeEvent public static void catalogTick(TickEvent.ServerTickEvent event) {
        if(!ENABLED || event.phase!=TickEvent.Phase.END || !event.getServer().isSingleplayer()
           ||event.getServer().getPlayerCount()!=1) return;
        int time=CrownWitness.tick;
        if(time<300||time>580||(time-300)%4!=0) return;
        if(catalog.isEmpty()) catalog=ForgeRegistries.SOUND_EVENTS.getKeys().stream()
              .filter(k->"eclipseking".equals(k.getNamespace())).sorted().toList();
        int i=(time-300)/4;
        if(i>=catalog.size()||i<0) return;
        var p=event.getServer().getPlayerList().getPlayers().get(0);
        var se=ForgeRegistries.SOUND_EVENTS.getValue(catalog.get(i));
        if(se!=null) p.level().playSound(null,p.getX(),p.getY(),p.getZ(),se,net.minecraft.sounds.SoundSource.PLAYERS,.65f,1f);
    }
    @SubscribeEvent public static void onPlay(PlaySoundEvent e) {
        if(!ENABLED || e.getOriginalSound()==null) return;
        var id=e.getOriginalSound().getLocation(); if ("eclipseking".equals(id.getNamespace())) requests.add(id.getPath());
    }
    @SubscribeEvent public static void onSource(PlaySoundSourceEvent e) {
        if(!ENABLED || e.getSound()==null) return;
        var id=e.getSound().getLocation(); if ("eclipseking".equals(id.getNamespace())) channels.add(id.getPath());
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e) {
        if(!ENABLED || e.phase!=TickEvent.Phase.END || Minecraft.getInstance().level==null) return;
        var mc=Minecraft.getInstance();
        if(!inspected && mc.player!=null) {
            var mgr=mc.getSoundManager(); var missing=new TreeSet<String>();var seen=new TreeSet<String>();
            for (ResourceLocation id: ForgeRegistries.SOUND_EVENTS.getKeys()) {
                if(!"eclipseking".equals(id.getNamespace())) continue;
                seen.add(id.getPath()); if(mgr.getSoundEvent(id)==null) missing.add(id.getPath());
            }
            System.out.println("SFX RESOURCE MAP events="+seen.size()+" missing="+missing);
            inspected=!seen.isEmpty();
        }
        if(!catalogStarted&&CrownWitness.tick>=285) {
            catalogStarted=true;
            requests.clear();channels.clear();
        }
        if(!catalogReported&&CrownWitness.tick>=585) {
            catalogReported=true;
            var all=new TreeSet<String>();
            for(var id:ForgeRegistries.SOUND_EVENTS.getKeys())if("eclipseking".equals(id.getNamespace()))all.add(id.getPath());
            var unrequested=new TreeSet<>(all);unrequested.removeAll(requests);
            var inaudible=new TreeSet<>(all);inaudible.removeAll(channels);
            System.out.println("SFX ENUMERATED CATALOG events="+all.size()+" missingRequests="+unrequested+" missingPlaybackChannels="+inaudible);
        }
        if(!reported&&CrownWitness.tick>=245) {
            reported=true;
            System.out.println("SFX CLIENT REQUESTS "+requests);
            System.out.println("SFX OPENAL SOURCES "+channels);
        }
    }
}
