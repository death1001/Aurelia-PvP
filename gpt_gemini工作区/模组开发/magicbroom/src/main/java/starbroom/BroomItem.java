package starbroom;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class BroomItem extends Item {
    public static final int CHARGE=10;
    BroomItem(){super(new Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());}
    @Override public int getUseDuration(ItemStack stack){return CHARGE;}
    @Override public InteractionResultHolder<ItemStack> use(Level world,Player p,InteractionHand hand){
        var stack=p.getItemInHand(hand);
        if(hand!=InteractionHand.MAIN_HAND||p.isPassenger()||p.isSpectator()||p.isShiftKeyDown()
            ||p.getPersistentData().contains(MagicBroomEntity.KEY))return InteractionResultHolder.fail(stack);
        p.startUsingItem(hand);
        if(!world.isClientSide)world.playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.8f,1.6f);
        return InteractionResultHolder.consume(stack);
    }
    @Override public void onUseTick(Level level,LivingEntity p,ItemStack stack,int remaining){
        if(!level.isClientSide)return;
        for(int i=0;i<5;i++){
            double a=(p.tickCount*.45+i*1.257),r=remaining*.11;
            level.addParticle(ParticleTypes.END_ROD,p.getX()+Math.cos(a)*r,p.getY()+.6+r*.45,p.getZ()+Math.sin(a)*r,
                -Math.cos(a)*r*.14,-r*.06,-Math.sin(a)*r*.14);
        }
    }
    @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity user){
        if(user instanceof ServerPlayer p && p.isAlive()&&!p.isPassenger()&&!p.isSpectator()&&!p.isShiftKeyDown()
            &&p.getUsedItemHand()==InteractionHand.MAIN_HAND&&p.getMainHandItem()==stack&&stack.getCount()==1
            &&!p.getPersistentData().contains(MagicBroomEntity.KEY)){
            var b=new MagicBroomEntity(MagicBroom.TYPE.get(),level);
            b.moveTo(p.getX(),p.getY(),p.getZ(),p.getYRot(),0);
            b.owner=p.getUUID();
            if(!level.noCollision(b,b.getBoundingBox())||!level.addFreshEntity(b))return stack;
            if(!p.startRiding(b,true)||p.getVehicle()!=b||b.isRemoved()){
                b.discard();
                return stack;
            }
            b.store(p,stack);
            p.fallDistance=0;
            p.setDeltaMovement(0,0,0);
            b.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE,.85f,1.38f);
            return ItemStack.EMPTY;
        }
        return stack;
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> text,TooltipFlag flag){
        for(int i=0;i<4;i++)text.add(Component.translatable("magicbroom.tip."+i));
    }
}