package pvp.training;

import java.util.*;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.npc.VillagerProfession;
import pvp.classskills.ClassSkillsAPI;
import pvp.classskills.core.ClassSkill;
import pvp.classskills.core.ClassSkillRegistry;
import pvp.classskills.core.PvpCombatUtil;
import pvp.classskills.ActiveSkillSpec.TargetMode;

final class Practice {
    static final String ID="aurelia_practice", SKILLS_DIRTY="TrainingSkillsDirtyV1";
    static final String[] MODES={"木桩","重甲","玩家护甲","移动靶","击退靶","群体靶","自定义","巨像","多距靶阵"};
    static final int[][] PADS={{130,224,57},{174,224,57},{130,224,72},{174,224,72},
        {119,224,-37},{141,224,-37},{163,224,-37},{185,224,-37},{0,216,-192},{-188,268,-196},{-149,268,-196}};
    record Target(net.minecraft.world.entity.Mob mob,Vec3 home,net.minecraft.world.entity.Entity marker){
        void align(){
            if(marker!=null && !marker.isRemoved() && marker.distanceToSqr(mob.getX()-.5,mob.getY()+.6,mob.getZ()+.32)>1e-6)marker.setPos(mob.getX()-.5,mob.getY()+.6,mob.getZ()+.32);
        }
        void removeMarker(){if(marker!=null)marker.discard();}
    }
    // A non-colliding vanilla target behind the hitbox stays visible beyond the villager culling distance.
    net.minecraft.world.entity.Entity bullseye(net.minecraft.world.entity.Mob m){
        if(distance<75 || pad<4 || pad>=8)return null;
        var n=new net.minecraft.nbt.CompoundTag();
        n.putString("id","minecraft:block_display");
        n.put("block_state",net.minecraft.nbt.NbtUtils.writeBlockState(net.minecraft.world.level.block.Blocks.TARGET.defaultBlockState()));
        n.putFloat("view_range",4);
        var mark=EntityType.loadEntityRecursive(n,player.serverLevel(),x->x);
        if(mark==null)return null;
        mark.addTag("aurelia_range_mark");
        mark.setPos(m.getX()-.5,m.getY()+.6,m.getZ()+.32);
        return player.serverLevel().addFreshEntity(mark)?mark:null;
    }
    static final TicketType<UUID> RANGE=TicketType.create("aurelia_training_range",UUID::compareTo,60);
    final Set<ChunkPos> rangeChunks=new HashSet<>();
    net.minecraft.server.level.ServerLevel rangeWorld;
    void keepRange(){
        for(var c:rangeChunks)rangeWorld.getChunkSource().addRegionTicket(RANGE,c,2,player.getUUID());
    }
    final List<Target> targets=new ArrayList<>();
    final ServerPlayer player;
    final Bridge bridge;
    final Armory armory;
    long shotTick=-1;
    int spawned;
    boolean permitSpawn(){
        if(time()!=shotTick){shotTick=time();spawned=0;}
        return ++spawned<=24;
    }
    final Games games=new Games(this);
    final Arena arena=new Arena(this);
    int distance, combo, bestCombo;
    boolean unlimited;
    long nextSupply;
    Vec3 line;
    final Set<net.minecraft.world.entity.Entity> shots=new HashSet<>();
    void sweep(){
        shots.removeIf(e->{if(!e.isRemoved() && Training.inside(e))e.discard();return true;});
    }
    void observe(){
        var p=player;p.stopRiding();p.closeContainer();
        p.teleportTo(p.serverLevel(),36.5,224,-106.5,157,6);
        p.fallDistance=0;
    }
    void returnLine(){
        if(pad<0 || line==null){msg("§e请先布置假人");return;}
        player.stopRiding();
        player.teleportTo(player.serverLevel(),line.x,line.y,line.z,180,0);
        player.fallDistance=0;
    }
    Meter meter=new Meter();
    int choice,mode,pad=-1,armor=10,health=1024,resist=100;
    boolean quick=true;
    String role="";
    final List<ClassSkill> skills=new ArrayList<>();
    final Map<String,Long> cooldown=new HashMap<>();
    java.util.UUID rangeTicket; net.minecraft.resources.ResourceLocation rangeModel;
    final Set<net.minecraft.world.item.Item> issued=new HashSet<>();
    int nextPage=-1;
    long lastCast=-100, lastMenu=-10;
    Practice(ServerPlayer p){player=p;armory=new Armory(this);bridge=new Bridge(p);}
    long time(){return player.serverLevel().getGameTime();}
    void msg(String s){player.sendSystemMessage(Component.literal(s));}
    void clearTargets(){
        for(var t:targets){t.mob.discard();t.removeMarker();}
        for(var c:rangeChunks)rangeWorld.getChunkSource().removeRegionTicket(RANGE,c,2,player.getUUID());
        rangeChunks.clear();rangeWorld=null;
        targets.clear();pad=-1;unlimited=false;line=null;sweep();
    }
    void reset(){
        meter=new Meter();combo=bestCombo=0;
        for(var t:targets){
            var m=t.mob;
            m.removeAllEffects();m.clearFire();m.setHealth(m.getMaxHealth());
            m.invulnerableTime=0;
            m.teleportTo(t.home.x,t.home.y,t.home.z);
            m.setDeltaMovement(Vec3.ZERO);
            m.setCustomName(Component.literal("§6"+MODES[mode]+" §7· §f"+player.getScoreboardName()));
        }
    }
    void flight(){
        if(games.active() || arena.active())return;
        if(!games.equip("magicbroom:magic_broom") || !games.equip("minecraft:bow") || !Training.lend(this,net.minecraft.world.item.Items.ARROW,64))return;
        deploy(3,3,28);
        if(pad>=9)msg("§b御风追靶 · 长按右键骑扫帚，换弓追击。专项训练可返回起飞台或撤靶。");
    }
    void deploy(int type,int area){
        deploy(type,area,area==1?65:area==2?25:4);
    }
    void deploy(int type,int area,int range){
        if(arena.active())return;
        int lo=area==0?0:area==1?4:area==2?8:9, hi=area==0?4:area==1?8:area==2?9:11;
        int chosen=-1;
        for(int i=lo;i<hi;i++){
            boolean free=true;
            for(var s:Training.sessions.values()) if(s!=this && s.pad==i){free=false;break;}
            if(free){chosen=i;break;}
        }
        if(chosen<0){msg("§e该区域靶位已满，请选择另一处。");return;}
        clearTargets();
        pad=chosen;mode=type;
        int[] a=PADS[pad];
        var world=player.serverLevel();
        distance=range;
        int z=area==1?28-distance:a[2];
        line=new Vec3(a[0]+.5,a[1]+1,z+distance+.5);
        if(area==3)Course.pad(world,net.minecraft.core.BlockPos.containing(line),4,net.minecraft.world.level.block.Blocks.LIGHT_BLUE_CONCRETE);
        unlimited=area==2;
        nextSupply=time();
        player.stopRiding();
        player.teleportTo(world,a[0]+.5,a[1]+1,z+distance+.5,180,0);
        player.fallDistance=0;
        rangeWorld=world;
        if(distance>=50){
            rangeChunks.add(new ChunkPos(a[0]>>4,z>>4));
            if(distance==100)rangeChunks.add(new ChunkPos(a[0]>>4,(z+16)>>4));
            keepRange();
        }
        world.getChunkAt(new net.minecraft.core.BlockPos(a[0],a[1],z));
        for(int dx:mode==8?new int[]{0,-9,9,-16,16}:mode==5?new int[]{-2,0,2}:new int[]{0}){
            int tz=z+(mode==8?Math.abs(dx)==9?25:Math.abs(dx)==16?50:0:0);
            net.minecraft.world.entity.Mob m=(mode>=7 && dx==0)?EntityType.IRON_GOLEM.create(world):EntityType.VILLAGER.create(world);
            if(m==null)continue;
            var profession=switch(mode){
                case 1->VillagerProfession.ARMORER;
                case 2->VillagerProfession.WEAPONSMITH;
                case 3->VillagerProfession.FLETCHER;
                case 4->VillagerProfession.LEATHERWORKER;
                case 5->VillagerProfession.MASON;
                case 6->VillagerProfession.LIBRARIAN;
                default->VillagerProfession.TOOLSMITH;
            };
            if(m instanceof Villager v)v.setVillagerData(v.getVillagerData().setProfession(profession).setLevel(5));
            m.setNoAi(true);m.setSilent(true);m.setNoGravity(true);m.setPersistenceRequired();
            m.setCustomNameVisible(true);
            m.addTag(Training.DUMMY);
            m.getPersistentData().putUUID("trainer",player.getUUID());
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mode==6?health:1024);
            m.getAttribute(Attributes.ARMOR).setBaseValue(mode==1?20:mode==2?15:mode==6?armor:0);
            m.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(mode==1?12:0);
            m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(mode==4?0:mode==6?resist/100.0:1);
            m.setHealth(m.getMaxHealth());
            m.moveTo(a[0]+.5+dx,a[1]+1,tz+.5,0,0);
            if(world.addFreshEntity(m))targets.add(new Target(m,m.position(),bullseye(m)));
        }
        if(targets.isEmpty()){clearTargets();msg("§c该位置无法生成假人。");return;}
        reset();
        msg("§6"+MODES[mode]+" §f· "+distance+" 格  §7停手 5 秒后下次命中重新计时。/train 查看统计");
    }
    void tick(){
        armory.tick();arena.tick();games.tick();
        long now=time();
        int offset=player.getId();
        boolean refresh=(now+offset)%20==0;
        if(refresh && !role.isEmpty() && armory.form<0 && !ClassSkillsAPI.hasOverride(player,ID))sync();
        if(targets.isEmpty() && pad<0 && shots.isEmpty())return;
        if(pad>=9 && line!=null && refresh && player.distanceToSqr(line)>120*120)clearTargets();
        if(!rangeChunks.isEmpty() && refresh){
            if(line!=null && player.distanceToSqr(line)>150*150)clearTargets();
            else keepRange();
        }
        if(!shots.isEmpty() && (time()+player.getId())%10==0)shots.removeIf(e->{
            if(e.isRemoved() || !Training.inside(e))return true;
            if(e.tickCount>400 || e.distanceToSqr(player)>168*168){e.discard();return true;}
            return false;
        });
        targets.removeIf(t->{
            if(t.mob.isAlive())return false;
            t.removeMarker();
            return true;
        });
        if(unlimited && pad==8 && now>=nextSupply && !targets.isEmpty() && Math.hypot(player.getX()-.5,player.getZ()+191.5)<96){
            nextSupply=time()+10;
            player.heal(4);
            if((player.getInventory().countItem(net.minecraft.world.item.Items.ARROW)<32))
                Training.lend(this,net.minecraft.world.item.Items.ARROW,64);
        }
        if(targets.isEmpty() && pad>=0)clearTargets();
        boolean update=(now+offset)%10==0;
        Component name=null;
        for(var t:targets){
            var m=t.mob;
            Vec3 want=t.home;
            if(pad>=9)want=want.add(12*Math.sin(time()*.042),5+7*Math.sin(time()*.066),7*Math.cos(time()*.042));
            else if(games.mode==7)want=want.add(6*Math.sin(time()*.078),4+2*Math.sin(time()*.11),0);
            else if(mode==3)want=want.add(4*Math.sin(time()*.085),0,0);
            double d=m.distanceToSqr(want);
            if((mode!=4 && (mode!=6 || resist==100))?d>.002:d>36 || time()-meter.last>40 && d>.01){
                m.teleportTo(want.x,want.y,want.z);m.setDeltaMovement(Vec3.ZERO);
            }
            t.align();
            if(update){
                if(m.getHealth()<m.getMaxHealth() && (mode!=6 || time()-meter.last>=100))m.setHealth(m.getMaxHealth());
                if(meter.hits>0 && now-meter.last<110){
                    if(name==null)name=Component.literal(now-meter.last<10 && targets.size()>1?
                        meter.brief():"§6"+MODES[mode]+" §7· "+meter.brief());
                    if(!name.equals(m.getCustomName()))m.setCustomName(name);
                }
            }
        }
        if(meter.hits>0 && time()-meter.last==100)msg(meter.report()+" §a最高连击 "+bestCombo);
    }
    void select(String id){
        if(armory.transformed()){msg("§c请先解除变身");return;}
        var available=ClassSkillRegistry.get().allSkills().stream().filter(k->k.classId().equals(id)).toList();
        if(available.size()<3){msg("§c该职业技能未注册");return;}
        if(!role.isEmpty()&&!role.equals(id))TrialShelf.clear(player);
        clearSkills();
        role=id;
        skills.addAll(available.subList(0,3));sync();
        msg("§a已试用 "+Panel.label(id)+" §7· 使用已有三个职业技能键，可在菜单换招。");
    }
    void clearSkills(){
        if(!role.isEmpty()){
            ClassSkillsAPI.clearOverride(player,ID);
            ClassSkillRegistry.get().clearPlayerStates(player);
        }
        role="";skills.clear();cooldown.clear();
    }
    void sync(){
        if(skills.size()!=3 || armory.transformed())return;
        var list=skills.stream().map(k->new ClassSkillsAPI.OverrideSlot(k.skillId(),k.displayName(),k.iconItemId(),
                (int)Math.max(0,cooldown.getOrDefault(k.skillId(),0L)-time()),duration(k))).toList();
        ClassSkillsAPI.setOverride(player,new ClassSkillsAPI.OverrideLoadout(ID,list,this::cast));
    }
    int scaledCooldown(int baseTicks){
        return arena.active()?baseTicks:unlimited && pad==8 && Math.hypot(player.getX()-.5,player.getZ()+191.5)<96?Math.max(20,baseTicks/8):quick?Math.max(20,baseTicks/4):baseTicks;
    }
    int duration(ClassSkill s){return scaledCooldown(s.cooldownTicks());}
    static int runSkillCmd(ServerPlayer p,String subcmd){
        return p.server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withSuppressedOutput(),"trainskills "+subcmd);
    }
    void grantSkillPoints(int amount){
        if(games.active()||!armory.stop())return;
        clearSkills();
        Bridge.prefs(player).putBoolean(SKILLS_DIRTY,true);
        runSkillCmd(player,"add "+amount);
    }
    void setSkillBudget(int total){
        if(games.active()||!armory.stop())return;
        clearSkills();
        Bridge.prefs(player).putBoolean(SKILLS_DIRTY,true);
        runSkillCmd(player,"set "+total);
    }
    void resetTrainingSkills(boolean silent){
        if(!armory.stop()){msg("§e形态尚未退出，未重置技能树。");return;}
        clearSkills();
        resetTrainingSkills(player,silent);
    }
    static void resetTrainingSkills(ServerPlayer p,boolean silent){
        Bridge.prefs(p).putBoolean(SKILLS_DIRTY,true);
        if(!Armory.stopFor(p,null) || runSkillCmd(p,silent?"reset silent":"reset")<=0)return;
        pvp.classskills.ClassSkillsMod.reduceOtherCooldowns(p,"",1.0f);
        Bridge.prefs(p).remove(SKILLS_DIRTY);
    }
    static void clearDirtySkills(ServerPlayer p){
        if(Bridge.prefs(p).getBoolean(SKILLS_DIRTY))resetTrainingSkills(p,true);
    }
    void clearRealCooldowns(){
        pvp.classskills.ClassSkillsMod.reduceOtherCooldowns(player,"",1.0f);
        runSkillCmd(player,"clearcd");
    }
    void cast(ServerPlayer p,int slot){
        if(games.active() && games.mode!=3 && games.mode!=5)return;
        if(arena.protectedNow() || p!=player || !Training.allowed(p) || slot<0 || slot>=skills.size() || time()-lastCast<4)return;
        var k=skills.get(slot);
        if(time()<cooldown.getOrDefault(k.skillId(),0L)){sync();return;}
        UUID target=new UUID(0,0);
        if(k.targetMode()!=TargetMode.INSTANT){
            var ally=p.serverLevel().players().stream().filter(a->a!=p && a.isAlive() && !a.isSpectator() && PvpCombatUtil.areAllies(p,a))
                .min(Comparator.comparingDouble(a->p.distanceToSqr(a))).orElse(null);
            if(ally==null && k.targetMode()==TargetMode.ALLY_ONLY){msg("§e此技能需要同队玩家在训练场");return;}
            target=ally==null || p.isShiftKeyDown() && k.targetMode()==TargetMode.ALLY_OR_SELF?p.getUUID():ally.getUUID();
        }
        lastCast=time();
        if(k.cast(p,target))cooldown.put(k.skillId(),time()+duration(k));
        sync();
    }
}
