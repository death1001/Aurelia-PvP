"""Run unchanged scroll transaction & victory method bodies from the checked-out Java.
Uses minimal integration doubles; NOT a substitute for real Forge mappings, game events or multiplayer.
Fails fast when a named method changes its signature / contract. No Gradle dependency.
"""
import re,subprocess,tempfile,shutil,sys
from pathlib import Path
root=Path(__file__).resolve().parents[2]; src=root/'src/main/java/pvp/pvpbattle'
def method(file,name,nested=False):
    s=(src/file).read_text(encoding='utf-8')
    prefix=r'^        private ' if nested else r'^    (?:(?:private|public|protected) )?static '
    match=re.search(prefix+r'[^\n;{}]+ '+name+r'\([^\n]*\) \{',s,re.M)
    if not match: raise ValueError('Production method not found: '+name)
    a=match.start(); i=match.end(); depth=1
    while depth and i<len(s):
        if s[i]=='{':depth+=1
        elif s[i]=='}':depth-=1
        i+=1
    assert depth==0
    return s[a:i]
def methods(file,names):return '\n'.join(method(file,n) for n in names.split())
head='package pvp.pvpbattle;\nimport java.util.*;\nimport pvp.pvpbattle.ScrollTimers.Kind;\n'
battle=head+"""
class BattleManager {
 static final int MODE_IDLE=0,MODE_GRACE=1,MODE_WAITING=2,MODE_SHRINKING=3,MODE_VICTORY=4,MODE_FINAL_CLOSED=5;
 static int mode=2,phase=3,phaseTotalTicks,ticksRemaining;static boolean multiTeamMatch=true;
 static String winnerDisplay=""; static long scrollRound=4; static double curX,curZ,nextX,nextZ,curR=150,nextR=75;
 static final Map<UUID,String> SCROLL_ROSTER=new HashMap<>();
 record ScrollDeath(long number,GameType mode) {}
 static final Map<UUID,ScrollDeath> SCROLL_DEATHS=new HashMap<>();static final Set<UUID> ELIMINATED=new HashSet<>(),PENDING_SAFE_RESPAWN=new HashSet<>();
 static final Map<UUID,Object> DEATH_POS=new HashMap<>();
 static void syncAll(MinecraftServer s){} static void sendTitle(ServerPlayer p,String a,String b){}
 static String teamLabel(String a,MinecraftServer s){return a;}
"""+methods('BattleManager.java','livePhase isRespawnAllowed scrollRound teamKeyOf scrollView isRoundLive inCombatArea canCast scrollCircleSafe reviveByScroll countAlivePlayers checkVictory')+'\n}'
scroll=head+"""
class BattleScrolls {
 static final ScrollRules.Book<Menu> MENUS=new ScrollRules.Book<>();record Search(UUID owner, Kind kind){} static final Map<Search,Long> NEXT_SEARCH=new HashMap<>(); static ScrollTimers TIMERS=new ScrollTimers();
 record Menu(ScrollRules.Ticket ticket,InteractionHand hand,int slot,ItemStack stack,Level world,String team) implements ScrollRules.Pending {}
 static class Registry {Item i;Registry(Kind k){i=new Scroll(k);} Item get(){return i;}}
 static Registry REVIVAL=new Registry(Kind.REVIVAL),TELEPORT=new Registry(Kind.TELEPORT),BINDING=new Registry(Kind.BINDING),DEMON=new Registry(Kind.DEMON);
 static class Scroll extends Item { final Kind kind; Scroll(Kind kind){this.kind=kind;}
 """+method('BattleScrolls.java','cast',nested=True).replace('@Nullable ','')+"""
 }
 static boolean open(ServerPlayer p,InteractionHand h,ItemStack s){return true;} // Test confirms real menu transactions separately.

 static void message(ServerPlayer p,String key){p.msg=key;}
"""+methods('BattleScrolls.java','reset invalidate tick stillHolding now ally enemy charge readyToSearch confirm teleport')+'\n}'
fixtures=head+"""
enum GameType { SURVIVAL,ADVENTURE,SPECTATOR,CREATIVE }
enum InteractionHand { MAIN_HAND,OFF_HAND }
class Component {static String literal(String s){return s;}static String translatable(String f,Object... a){return f;}}
class SoundEvents { static Object UI_TOAST_CHALLENGE_COMPLETE=new Object(); } class SoundSource {static Object PLAYERS=new Object();}
class PvpBattleConfig {
 record Option(int get){} static Option DEMON_RADIUS=new Option(8); static Option RESPAWN_CUTOFF_PHASE=new Option(3),VICTORY_RESET_SECONDS=new Option(10);
}
class ArenaBounds {static boolean insideXZ(int x,int z){return true;}static boolean insideCathedral(double x,double z){return false;}}
class ResourceKey<T>{}
class Level {
 final ResourceKey<Level> id=new ResourceKey<>();double wall=Double.POSITIVE_INFINITY;boolean clear=true;int particles;
 long time=100;long getGameTime(){return time;}void playSound(Object... args){}
 ResourceKey<Level> dimension(){return id;} List<Box> getBlockCollisions(ServerPlayer p,Box box){return clear?List.of():List.of(box);}
 HitResult clip(ClipContext c){if(Double.isInfinite(wall))return new HitResult(HitResult.Type.MISS,c.end);return new HitResult(HitResult.Type.BLOCK,c.start.add(new Vec3(wall,0,0)));}
 void sendParticles(Object particle,double x,double y,double z,int count,double dx,double dy,double dz,double speed){particles++;}
}
class Vec3 {
 static final Vec3 ZERO=new Vec3(0,0,0); final double x,y,z;
 Vec3(double x,double y,double z){this.x=x;this.y=y;this.z=z;}
 Vec3 scale(double m){return new Vec3(x*m,y*m,z*m);} Vec3 add(Vec3 b){return new Vec3(x+b.x,y+b.y,z+b.z);}
 Vec3 subtract(Vec3 b){return new Vec3(x-b.x,y-b.y,z-b.z);} double distanceToSqr(Vec3 b){double dx=x-b.x,dy=y-b.y,dz=z-b.z;return dx*dx+dy*dy+dz*dz;}
}
class Box {Box expandTowards(Vec3 d){return this;} Box inflate(double d){return this;} Box move(Vec3 delta){return this;}}
class HitResult {enum Type {BLOCK,MISS}final Type type;final Vec3 vec;HitResult(Type t,Vec3 pos){type=t;vec=pos;}Type getType(){return type;}Vec3 getLocation(){return vec;}}
class Entity {boolean isPickable(){return true;}boolean isSpectator(){return false;}}
class EntityHitResult {final Entity e;EntityHitResult(Entity e){this.e=e;}Entity getEntity(){return e;}}
class ClipContext {enum Block{COLLIDER}enum Fluid{NONE} final Vec3 start,end;ClipContext(Vec3 a,Vec3 b,Block c,Fluid f,ServerPlayer p){start=a;end=b;}}
class ProjectileUtil { static ServerPlayer target;
 static EntityHitResult getEntityHitResult(ServerPlayer p,Vec3 start,Vec3 end,Box box,java.util.function.Predicate<Entity> ok,double max){
   return target!=null && ok.test(target) && start.distanceToSqr(target.getEyePosition())<max ? new EntityHitResult(target):null;
 }}
class VineParticles {static final class Reg { Object get(){return this;} } static final Reg VINE=new Reg();}
enum MobEffects {WITHER,POISON}
class MobEffectInstance { final MobEffects kind; final int duration,amp; MobEffectInstance(MobEffects k,int d,int a){kind=k;duration=d;amp=a;}}

class Item {} class ItemStack {Item kind;int n;ItemStack(Item k,int count){kind=k;n=count;} boolean isEmpty(){return n<1;}Item getItem(){return kind;} boolean is(Item k){return kind==k;}void shrink(int k){n-=k;}}
class Inventory {int selected=3;int starterGifts=0;void broadcastChanges(){}}
class Cool {boolean blocked; int lastTicks; void addCooldown(Item k,int d){lastTicks=d;}boolean isOnCooldown(Item k){return blocked;}}
class Mode {GameType mode=GameType.ADVENTURE;GameType getGameModeForPlayer(){return mode;}}
class ServerPlayer extends Entity {
 float fallDistance,yaw=83,pitch=-26; int y=64,fire; Vec3 velocity=new Vec3(4,5,6);
 final Map<MobEffects,MobEffectInstance> effects=new EnumMap<>(MobEffects.class);int effectsApplied;
 void addEffect(MobEffectInstance effect,ServerPlayer source){effectsApplied++;var old=effects.get(effect.kind);if(old==null||old.amp==effect.amp&&old.duration<effect.duration||old.amp<effect.amp)effects.put(effect.kind,effect);}
 int getRemainingFireTicks(){return fire;}void setRemainingFireTicks(int n){fire=n;}
 final Connection connection=new Connection(); class Connection {void teleport(double a,double b,double c,float rotY,float rotX){x=(int)a;y=(int)b;z=(int)c;yaw=rotY;pitch=rotX;moves++;}}
 float getYRot(){return yaw;}float getXRot(){return pitch;}
 Vec3 getEyePosition(){return new Vec3(x,y+1.62,z);}Vec3 getViewVector(float n){return new Vec3(1,0,0);}
 Box getBoundingBox(){return new Box();}double getY(){return y;}Vec3 position(){return new Vec3(x,y,z);}
 double distanceToSqr(ServerPlayer p){return position().distanceToSqr(p.position());}
 void stopRiding(){riding=false;} void setDeltaMovement(Vec3 v){velocity=v;}
 float getBbHeight(){return 1.8F;}float getBbWidth(){return 0.6F;}
 UUID id;final Set<String> tags=new HashSet<>();MinecraftServer server;Level l;Mode gameMode=new Mode(); boolean lives=true,removed,allied,veto,riding,sleeping;
 Cool cool=new Cool(); Inventory inv=new Inventory(),inventoryMenu=inv; ItemStack main=new ItemStack(BattleScrolls.REVIVAL.get(),3),off=new ItemStack(BattleScrolls.REVIVAL.get(),2);
 int moves,hp=1,loot=37,x=0,z=0;String msg="";
 ServerPlayer(int n,MinecraftServer s){id=new UUID(0,n);server=s;l=s.w;}
 UUID getUUID(){return id;}boolean isAlive(){return lives;}boolean isRemoved(){return removed;} boolean isSpectator(){return gameMode.mode==GameType.SPECTATOR;}
 boolean isAlliedTo(ServerPlayer p){return allied;}boolean isSleeping(){return sleeping;}boolean isPassenger(){return riding;}Level serverLevel(){return l;}Level level(){return l;}
 int getBlockX(){return x;}int getBlockZ(){return z;}double getX(){return x;}double getZ(){return z;}Object blockPosition(){return null;}
 boolean setGameMode(GameType g){if(veto)return false;gameMode.mode=g;return true;}int getMaxHealth(){return 20;}void setHealth(int h){hp=h;}
 Set<String> getTags(){return tags;} Inventory getInventory(){return inv;} Cool getCooldowns(){return cool;}ItemStack getItemInHand(InteractionHand h){return h==InteractionHand.MAIN_HAND?main:off;}
 ServerPlayer getGameProfile(){return this;}String getName(){return "P"+id.getLeastSignificantBits();}void sendSystemMessage(String s){msg=s;}
 Random rng=new Random(43);Random getRandom(){return rng;}
}
class MinecraftServer {
 final Level w=new Level();final List<ServerPlayer> list=new ArrayList<>();Level overworld(){return w;}MinecraftServer getPlayerList(){return this;}
 List<ServerPlayer> getPlayers(){return list;}ServerPlayer getPlayer(UUID id){return list.stream().filter(x->x.id.equals(id)).findFirst().orElse(null);}
}
class ScrollLanding {static boolean safe=true;static Set<UUID> bad=new HashSet<>();static ScrollRules.Cell find(ServerPlayer a,ServerPlayer p){return safe&&!bad.contains(a.id)?new ScrollRules.Cell(1,64,1):null;}
 static void move(ServerPlayer p,ScrollRules.Cell c){p.moves++;}}
"""
verify=head+"""
class BattleFlowTest {
 static int checks;static MinecraftServer s;static ServerPlayer a,b,c,d;static UUID nonce=new UUID(1,1);static long generation;
 static void ok(String label,boolean pass){if(!pass)throw new AssertionError(label);checks++;System.out.println("PASS battle "+label);}
 static ServerPlayer player(int n,String team){var p=new ServerPlayer(n,s);p.tags.add("al_"+team);s.list.add(p);BattleManager.SCROLL_ROSTER.put(p.id,team);return p;}
 static void reset(){s=new MinecraftServer();BattleManager.SCROLL_ROSTER.clear();BattleManager.SCROLL_DEATHS.clear();BattleManager.ELIMINATED.clear();BattleManager.PENDING_SAFE_RESPAWN.clear();BattleManager.DEATH_POS.clear();BattleScrolls.reset();BattleManager.mode=2;BattleManager.phase=3;BattleManager.scrollRound++;ScrollLanding.safe=true;ScrollLanding.bad.clear();a=player(1,"t1");b=player(2,"t1");c=player(3,"t2");d=player(4,"t1");eliminate(b);}
 static void eliminate(ServerPlayer p){p.gameMode.mode=GameType.SPECTATOR;BattleManager.ELIMINATED.add(p.id);BattleManager.DEATH_POS.put(p.id,new Object());BattleManager.SCROLL_DEATHS.put(p.id,new BattleManager.ScrollDeath(++generation,GameType.ADVENTURE));}
 static void offer(ServerPlayer owner,ServerPlayer target){var tk=new ScrollRules.Ticket(nonce,BattleManager.scrollRound,s.w.time+400,Map.of(target.id,generation));BattleScrolls.MENUS.put(owner.id,new BattleScrolls.Menu(tk,InteractionHand.MAIN_HAND,3,owner.main,owner.l,"t1"));}
 static boolean cast(ServerPlayer p,BattleScrolls.Registry reg,InteractionHand hand,ServerPlayer clicked){
  try {var fn=BattleScrolls.Scroll.class.getDeclaredMethod("cast",ServerPlayer.class,InteractionHand.class,ServerPlayer.class);
   fn.setAccessible(true);return (boolean)fn.invoke(reg.get(),p,hand,clicked);
  }catch(Exception e){throw new RuntimeException(e);}}
 static boolean cast(ServerPlayer p,BattleScrolls.Registry reg,ServerPlayer t){return cast(p,reg,InteractionHand.MAIN_HAND,t);}
 static void equip(ServerPlayer p,BattleScrolls.Registry reg){p.main=new ItemStack(reg.get(),5);}
 static int choose(ServerPlayer user,UUID n,ServerPlayer target){try{var method=BattleScrolls.class.getDeclaredMethod("confirm",ServerPlayer.class,UUID.class,UUID.class);method.setAccessible(true);return (int)method.invoke(null,user,n,target.id);}catch(Exception e){throw new RuntimeException(e);}}
 static void denied(String name){ok(name,choose(a,nonce,b)==0&&a.main.n==3&&b.moves==0&&BattleManager.ELIMINATED.contains(b.id));}
 static void victory(){try{var method=BattleManager.class.getDeclaredMethod("checkVictory",MinecraftServer.class);method.setAccessible(true);method.invoke(null,s);}catch(Exception e){throw new RuntimeException(e);}}
 static int alive(){try{var method=BattleManager.class.getDeclaredMethod("countAlivePlayers",MinecraftServer.class);method.setAccessible(true);return (int)method.invoke(null,s);}catch(Exception e){throw new RuntimeException(e);}}
 static boolean teleport(){try{var method=BattleScrolls.class.getDeclaredMethod("teleport",ServerPlayer.class,ItemStack.class);method.setAccessible(true);return (boolean)method.invoke(null,a,a.main);}catch(Exception e){throw new RuntimeException(e);}}
 public static void main(String[] args){
 reset();offer(a,b);offer(d,b);ok("precondition: 3 counted, 1 eliminated",alive()==3);ok("first confirmation accepted",choose(a,nonce,b)==1);
 ok("restores mode, full health, nearby movement",b.gameMode.mode==GameType.ADVENTURE&&b.hp==20&&b.moves==1);
 ok("authoritative elimination, death position and pending cleared",!BattleManager.ELIMINATED.contains(b.id)&&!BattleManager.SCROLL_DEATHS.containsKey(b.id)&&!BattleManager.DEATH_POS.containsKey(b.id)&&!BattleManager.PENDING_SAFE_RESPAWN.contains(b.id));
 ok("inventory untouched and one scroll consumed",b.loot==37&&b.inv.starterGifts==0&&a.main.n==2&&a.off.n==2);
 ok("counts as alive immediately / no premature victory",alive()==4);victory();ok("two teams still active",BattleManager.mode==2);
 ok("second reviver no debit",choose(d,nonce,b)==0&&d.main.n==3);ok("duplicate click no second debit",choose(a,nonce,b)==0&&a.main.n==2);
 eliminate(c);victory();ok("original victory now resolves",BattleManager.mode==4 && BattleManager.winnerDisplay.equals("t1"));
 reset();offer(a,b);a.inv.selected++;denied("different slot");
 reset();offer(a,b);a.main=new ItemStack(BattleScrolls.REVIVAL.get(),3);denied("other identical stack");
 reset();offer(a,b);s.w.time+=400;denied("expired at boundary");
 reset();offer(a,b);BattleManager.scrollRound++;denied("previous round");
 reset();offer(a,b);b.tags.clear();b.tags.add("al_t2");denied("target changes team");
 reset();offer(a,b);a.tags.clear();a.tags.add("al_t2");denied("caster changes team");
 reset();offer(a,b);b.l=new Level();denied("target changed dimension");
 reset();offer(a,b);a.l=new Level();denied("caster changed dimension");
 reset();offer(a,b);s.list.remove(b);denied("offline target");
 reset();offer(a,b);BattleManager.PENDING_SAFE_RESPAWN.add(b.id);denied("natural respawn is pending");
 reset();offer(a,b);BattleManager.phase=1;denied("early phase");
 reset();offer(a,b);BattleManager.SCROLL_DEATHS.clear();denied("spectator without elimination receipt");
 reset();offer(a,b);eliminate(b);denied("another death since opening");
 reset();offer(a,b);b.veto=true;denied("Forge mode veto preserves spectator");
 reset();offer(a,b);ScrollLanding.safe=false;denied("no safe floor");
 reset();offer(a,b);BattleManager.mode=4;denied("victory locked");
 reset();offer(a,b);a.cool.blocked=true;denied("cooldown after menu opened");
 reset();offer(a,b);BattleScrolls.invalidate(b.id);denied("disconnect/reconnect invalidation");
 reset();offer(a,b);a.main.n=0;ok("empty stack",choose(a,nonce,b)==0&&b.moves==0);
 reset();offer(a,b);ok("outsider click cannot steal menu",choose(c,nonce,b)==0&&choose(a,nonce,b)==1);
 reset();offer(a,b);ok("forged UUID",choose(a,nonce,c)==0&&a.main.n==3&&c.moves==0);
 reset();offer(a,b);ok("bad nonce does not cancel real menu",choose(a,new UUID(7,7),b)==0&&choose(a,nonce,b)==1);
 reset();a.main=new ItemStack(BattleScrolls.TELEPORT.get(),2);ok("teleport one debit, only caster moved",teleport()&&a.moves==1&&a.main.n==1&&b.moves==0&&c.moves==0&&d.moves==0);
 reset();a.main=new ItemStack(BattleScrolls.TELEPORT.get(),2);s.list.remove(c);ok("teammates only",!teleport()&&a.main.n==2&&a.moves==0);
 reset();a.main=new ItemStack(BattleScrolls.TELEPORT.get(),2);ScrollLanding.bad.add(c.id);ok("enemy has no landing",!teleport()&&a.main.n==2&&a.moves==0);
 reset();a.main=new ItemStack(BattleScrolls.TELEPORT.get(),2);player(7,"t3");ScrollLanding.bad.add(c.id);ok("fall back to another safe enemy",teleport()&&a.main.n==1);
 reset();equip(a,BattleScrolls.BINDING);c.x=10;ProjectileUtil.target=c;
 ok("visible enemy bound and one charged",cast(a,BattleScrolls.BINDING,c)&&a.main.n==4&&CombatScrolls.rooted(c)&&a.cool.lastTicks==100);
 ok("full-bright emitter dispatched",s.w.particles==1);
 c.x=13;c.y=65;c.z=2;c.velocity=new Vec3(9,9,9);c.yaw=72;c.pitch=-11;long start=s.w.time;
 s.w.time=start+1;BattleScrolls.tick(s);ok("pin actual server position and motion without altering aim",c.x==10&&c.y==64&&c.z==0&&c.velocity==Vec3.ZERO&&c.yaw==72&&c.pitch==-11);
 int corrections=c.moves;BattleScrolls.tick(s);ok("no teleport spam while stationary",c.moves==corrections);
 equip(c,BattleScrolls.TELEPORT);ok("rooted blink denied no cost",!cast(c,BattleScrolls.TELEPORT,null)&&c.main.n==5);
 equip(d,BattleScrolls.BINDING);ProjectileUtil.target=c;ok("second caster cannot extend lock",!cast(d,BattleScrolls.BINDING,c)&&d.main.n==5);
 s.w.time=start+59;ok("root at 59",CombatScrolls.rooted(c));s.w.time++;BattleScrolls.tick(s);ok("released at 60",!CombatScrolls.rooted(c));
 ok("fresh scroll cannot bypass recovery",!cast(d,BattleScrolls.BINDING,c)&&d.main.n==5);
 equip(a,BattleScrolls.DEMON);c.x=7;c.z=0;ok("different scroll available while binding cools down",cast(a,BattleScrolls.DEMON,null)&&a.main.n==4);
 a.off=new ItemStack(BattleScrolls.BINDING.get(),4);a.inv.selected=7;ProjectileUtil.target=c;
 s.w.time=start+99;ok("same-name offhand/new stack blocked tick 99",!cast(a,BattleScrolls.BINDING,InteractionHand.OFF_HAND,c)&&a.off.n==4);
 BattleScrolls.invalidate(a.id);ok("reconnect cannot reset same-name cooldown",!cast(a,BattleScrolls.BINDING,InteractionHand.OFF_HAND,c)&&a.off.n==4);
 s.w.time=start+100;ok("same name ready exactly tick 100",cast(a,BattleScrolls.BINDING,InteractionHand.OFF_HAND,c)&&a.off.n==3);
 BattleScrolls.invalidate(c.id);ok("target disconnect releases",!CombatScrolls.rooted(c));
 reset();equip(a,BattleScrolls.BINDING);c.x=5;ProjectileUtil.target=c;s.w.wall=4;
 ok("wall before target",!cast(a,BattleScrolls.BINDING,c)&&a.main.n==5);s.w.wall=Double.POSITIVE_INFINITY;
 c.x=17;ok("outside aim range",!cast(a,BattleScrolls.BINDING,c)&&a.main.n==5);
 c.x=15;ok("forged click disagrees with ray",!cast(a,BattleScrolls.BINDING,d)&&a.main.n==5);
 ProjectileUtil.target=d;ok("aimed teammate rejected",!cast(a,BattleScrolls.BINDING,d)&&a.main.n==5);
 ProjectileUtil.target=c;c.l=new Level();ok("cross dimension",!cast(a,BattleScrolls.BINDING,c));c.l=a.l;
 c.gameMode.mode=GameType.SPECTATOR;ok("spectator cannot bind",!cast(a,BattleScrolls.BINDING,c));c.gameMode.mode=GameType.ADVENTURE;
 ok("after rejected attempts can cast immediately",cast(a,BattleScrolls.BINDING,c)&&a.main.n==4);
 BattleManager.mode=4;BattleScrolls.tick(s);ok("victory clears control",!CombatScrolls.rooted(c));
 reset();equip(a,BattleScrolls.DEMON);c.x=8;var e=player(5,"t2");e.y=72;var f=player(6,"t3");f.x=8;f.y=65;
 var g=player(8,"t3");g.gameMode.mode=GameType.SPECTATOR;var h=player(9,"t2");h.l=new Level();var i=player(10,"t2");BattleManager.SCROLL_ROSTER.remove(i.id);
 c.fire=40;e.fire=350;e.effects.put(MobEffects.WITHER,new MobEffectInstance(MobEffects.WITHER,400,1));
 ok("3-D inclusive radius, one debit",cast(a,BattleScrolls.DEMON,null)&&a.main.n==4&&c.fire==200&&e.fire==350&&f.fire==0);
 ok("neither caster/teammate/spectator/dimension nor nonparticipant affected",a.fire==0&&b.fire==0&&d.fire==0&&g.fire==0&&h.fire==0&&i.fire==0);
 ok("both duration 200, amplifier zero",c.effects.size()==2&&c.effects.get(MobEffects.WITHER).duration==200&&c.effects.get(MobEffects.POISON).amp==0&&c.effects.get(MobEffects.POISON).duration==200);
 ok("preserves longer burning, submits tier I without removing stronger",e.fire==350&&e.effects.get(MobEffects.WITHER).amp==1&&e.effects.get(MobEffects.WITHER).duration==400);
 a.main=new ItemStack(BattleScrolls.DEMON.get(),5);ok("demon swap blocked",!cast(a,BattleScrolls.DEMON,null)&&a.main.n==5);
 reset();equip(a,BattleScrolls.DEMON);c.x=9;ok("empty area free",!cast(a,BattleScrolls.DEMON,null)&&a.main.n==5);c.x=8;ok("empty area did not start cooldown",cast(a,BattleScrolls.DEMON,null)&&a.main.n==4);
 reset();equip(a,BattleScrolls.BINDING);ProjectileUtil.target=c;c.x=5;ok("legal bind",cast(a,BattleScrolls.BINDING,c));
 s.w.clear=false;BattleScrolls.tick(s);ok("solid intrudes at anchor; release instead of suffocation",!CombatScrolls.rooted(c));
 reset();equip(a,BattleScrolls.BINDING);ProjectileUtil.target=c;c.x=5;cast(a,BattleScrolls.BINDING,c);BattleScrolls.reset();ok("round reset releases immediately",!CombatScrolls.rooted(c));
 for(Kind kind:Kind.values()){
  var timers=new ScrollTimers();UUID who=new UUID(73,8),other=new UUID(73,9);timers.success(who,kind,27);
  ok(kind+" own 99 and other UUID independent",timers.blocked(who,kind,126)&&!timers.blocked(other,kind,126));
  ok(kind+" other three immediately usable",Arrays.stream(Kind.values()).filter(q->q!=kind).noneMatch(q->timers.blocked(who,q,27)));
  timers.prune(127);ok(kind+" own 100 free",!timers.blocked(who,kind,127));
 }
 System.out.println("BATTLE_ASSERTIONS="+checks);}
}
"""
with tempfile.TemporaryDirectory() as tmp:
    t=Path(tmp)
    for name,body in [('BattleManager',battle),('BattleScrolls',scroll),('Fixtures',fixtures),('BattleFlowTest',verify)]:
        (t/(name+'.java')).write_text(body,encoding='utf-8')
    combat=(src/'CombatScrolls.java').read_text(encoding='utf-8')
    combat='\n'.join(line for line in combat.splitlines() if not line.startswith('import net.minecraft')).replace('ServerLevel w=t.serverLevel();','Level w=t.serverLevel();')
    (t/'CombatScrolls.java').write_text(combat,encoding='utf-8')
    sources=[str(x) for x in t.glob('*.java')]+[str(src/'ScrollRules.java'),str(src/'ScrollTimers.java')]
    compiler=['javac'] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
    r=subprocess.run(compiler+['--release','17','-encoding','UTF-8','-d',tmp,*sources],capture_output=True,text=True)
    if r.returncode and 'release version 17 not supported' in r.stderr:
        subprocess.run(compiler+['-source','17','-target','17','-encoding','UTF-8','-d',tmp,*sources],check=True)
    elif r.returncode: sys.exit(r.stderr)
    subprocess.run(['java','-ea','-cp',tmp,'pvp.pvpbattle.BattleFlowTest'],check=True)
