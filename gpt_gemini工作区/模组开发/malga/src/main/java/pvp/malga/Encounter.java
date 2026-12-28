package pvp.malga;

import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static pvp.malga.Tuning.*;

@Mod.EventBusSubscriber(modid="malga")
public final class Encounter {
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)Duke.departed(p);
    }
    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p)Duke.departed(p);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void death(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p)Duke.departed(p);
    }
    static int coverMask(ServerLevel w,Arena arena){
        CompoundTag t=new CompoundTag();
        double limit=Math.min(ARENA.get(),ARTS[6].range().get());
        arena.write(t,limit);t.putDouble("width",POST.get());
        int mask=0;
        for(int i=0;i<8;i++){
            if(!arena.solid(i))continue;
            Vec3 delta=Art.flat(arena.pillars()[i].subtract(arena.center()));
            if(delta.length()+POST.get()+.6>=limit)continue;
            Vec3 sample=arena.court()?Arena.ledge(arena.center(),arena.pillars()[i]):arena.center().add(delta.normalize().scale(limit-.25));
            if(arena.court()){
                var foot=net.minecraft.core.BlockPos.containing(sample);
                if(!w.hasChunkAt(foot)||!w.getBlockState(foot.below()).isCollisionShapeFullBlock(w,foot.below())||
                    !w.noCollision(new net.minecraft.world.phys.AABB(sample.x-.3,sample.y,sample.z-.3,sample.x+.3,sample.y+1.8,sample.z+.3)))continue;
            }
            if(Inferno.sheltered(w,t,sample))mask|=1<<i;
        }
        return mask;
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("malga").requires(s->s.hasPermission(2))
            .then(Commands.literal("audit").executes(ctx->{
                var src=ctx.getSource();var w=src.getLevel();
                try{
                    Arena a=Arena.resolve(MAP.get(),w.dimension().location().toString(),src.getPosition(),
                        Math.min(ARENA.get(),ARTS[5].range().get()));
                    if(!a.physical()){
                        src.sendFailure(Component.literal("虚拟场地。请核对维度、配置并在场心附近执行。"));return 0;
                    }
                    int mask=coverMask(w,a);
                    StringBuilder missing=new StringBuilder();
                    for(int i=0;i<8;i++)if(a.solid(i)&&(mask&(1<<i))==0)missing.append(" ").append(i+1);
                    src.sendSuccess(()->Component.literal("场心 "+a.center()+"  掩体射线 "+Integer.bitCount(mask)+(a.court()?"/4 实柱，4 悬环无掩护":"/8")+"  未通过柱号"+missing),false);
                    return Integer.bitCount(mask);
                }catch(IllegalArgumentException ex){src.sendFailure(Component.literal(ex.getMessage()));return 0;}
            })));
    }
}
