from pathlib import Path
import json
r=Path('src/main/java/pvp/pvploot')
f=r/'PvpLootMod.java';s=f.read_text(encoding='utf8').replace('private static final String PROTOCOL = "1"','private static final String PROTOCOL = "2"').replace('    public PvpLootMod() {','''    public static final RegistryObject<Item> PLAYER_COMPASS=ITEMS.register("player_compass",PlayerCompass::new);
    public PvpLootMod() {''').replace('out.accept(TREASURE_COMPASS.get());','out.accept(TREASURE_COMPASS.get()); out.accept(PLAYER_COMPASS.get());').replace('MinecraftForge.EVENT_BUS.register(this);','''NET.messageBuilder(PlayerCompass.Radar.class,3,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(PlayerCompass.Radar::encode).decoder(PlayerCompass.Radar::decode)
            .consumerMainThread((m,ctx)->DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->PvpLootClient.radar(m))).add();
        MinecraftForge.EVENT_BUS.register(PlayerCompass.class);
        MinecraftForge.EVENT_BUS.register(this);''')
s=s[:s.index('    private static boolean giveCompass')] + '''    static int kit(ServerPlayer p){
        int count=0;
        boolean pending=false;
        var inv=p.getInventory();
        for(Item item:new Item[]{TREASURE_COMPASS.get(),PLAYER_COMPASS.get()}){
            if(inv.contains(new ItemStack(item)))continue;
            if(inv.getFreeSlot()<0 || !inv.add(new ItemStack(item)))pending=true;
            else count++;
        }
        p.getPersistentData().putBoolean("pvploot_pending",pending);
        if(pending)p.displayClientMessage(Component.literal("§e请腾出背包空位，罗盘将自动补发"),true);
        return count;
    }

''' + s[s.index('    @SubscribeEvent\n    public void onRegisterCommands'):]
s=s.replace('.then(Commands.literal("start")','.then(Commands.literal("starterkit").executes(ctx->{kit(ctx.getSource().getPlayerOrException());return 1;}))\n                .then(Commands.literal("start")').replace('if (giveCompassIfMissing(sp)) given++;','''given+=kit(sp);
                            sp.getPersistentData().remove(PlayerCompass.TARGET);
                            sp.getPersistentData().remove(PlayerCompass.CD);
                            sp.getCooldowns().removeCooldown(PLAYER_COMPASS.get());''').replace('扫描附近未开启宝箱！','扫描附近未开启宝箱！§c右键【玩家罗盘】锁定最近敌人 10 秒。')
f.write_text(s,encoding='utf8')
f=r/'PvpLootClient.java';s=f.read_text(encoding='utf8').replace('    private PvpLootClient()', '''    private static java.util.List<PlayerCompass.Mark> marks=java.util.List.of();
    private static long last;
    static void radar(PlayerCompass.Radar packet){marks=packet.marks();last=System.nanoTime();}
    private PvpLootClient()''').replace('LoggingOut event) {','LoggingOut event) {\n        marks=java.util.List.of();').replace('if (HIGHLIGHTS.isEmpty()) return;', 'if (HIGHLIGHTS.isEmpty() && marks.isEmpty()) return;').replace('        BufferUploader.drawWithShader','''        if(System.nanoTime()-last<1000000000L)for(var mark:marks){
            var entity=mc.level.getEntity(mark.id());
            Vec3 v=entity==null?new Vec3(mark.x(),mark.y(),mark.z()):entity.getPosition(event.getPartialTick());
            float x=(float)v.x,y=(float)v.y,z=(float)v.z;
            float h=entity==null?1.8f:entity.getBbHeight();
            float r=mark.friend()?0.13f:1f,g=mark.friend()?1f:0.18f,b=mark.friend()?0.94f:0.17f;
            drawBox(bb,mat,x-.34f,y,z-.34f,x+.34f,y+h,z+.34f,r,g,b,0.95f);
            float size=Math.max(.25f,(float)cam.distanceTo(v)*.014f);
            for(int j=0;j<4;j++){
                float dx=j==0?size:j==1?-size:0,dz=j==2?size:j==3?-size:0;
                for(int k=0;k<2;k++)line(bb,mat,x,y+h+.2f+2*k*size,z,x+dx,y+h+.2f+size,z+dz,r,g,b,1f);
            }
        }
        BufferUploader.drawWithShader''')
f.write_text(s,encoding='utf8')
r=Path('src/main/resources/assets/pvploot')
for f in (r/'lang').glob('*.json'):
 a=json.loads(f.read_text(encoding='utf-8-sig'));a['item.pvploot.player_compass']='玩家罗盘' if 'zh_cn' in f.name else 'Player Compass';f.write_text(json.dumps(a,ensure_ascii=False,indent=2),encoding='utf8')
(r/'models/item/player_compass.json').write_text('{"parent":"minecraft:item/generated","textures":{"layer0":"minecraft:item/recovery_compass_16"}}')
zones=json.load(open('../../../config/pvploot/spawn_points.json',encoding='utf8'))['zones'];print(sum(len(z['points']) for z in zones),sum(sum(z['quotas'].values()) for z in zones))
