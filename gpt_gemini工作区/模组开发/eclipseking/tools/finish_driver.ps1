$ErrorActionPreference='Stop'
$s=Get-Content -Raw -Encoding UTF8 src/court/java/test/CourtWitness.java
$s=$s.Replace('155,212,300,400,495,550,790','0,1,2,3,4,155,395').Replace('if(i==14&&j>=58)','if(i==6&&j>=620)')
$s=$s.Replace('if(j==10||j==11)',@'
if(i==6&&j>=470&&j<=590&&(j-470)%40==0){
    int id=(j-470)/40;
    String[] heads={"§4终局降临 · 复活已禁用","§6王权裁决 · JudgmentHunter16 被征召","§aJudgmentHunter16 击败君王","§4JudgmentHunter16 被处决"};
    String[] subs={"§6蚀日君王 · JudgmentHunter16 §f全场永久淘汰 · 60秒无受伤触发王权裁决","§f双方入殿 · 60秒 · 君王100生命 · 君王伤害×2","§f裁决胜利 · 双方归位，君王恢复外部生命","§c王权裁决超时 · 正式对局永久淘汰"};
    var m=Class.forName("pvp.pvpbattle.BattleManager").getDeclaredMethod("sendTitle",ServerPlayer.class,String.class,String.class);
    m.setAccessible(true);m.invoke(null,king,heads[id],subs[id]);
}
if(j==10||j==11)
'@)
$s=$s.Replace('i==5&&j>=18&&j<23','i==5&&j>=16&&j<28')
$s=$s.Replace('if(i==5&&j>100){',@'
if(i==6&&j>=455){
    mc.options.hideGui=false;
    mc.options.setCameraType(CameraType.FIRST_PERSON);
    var w=mc.getWindow();
    int scale=j<500?2:j<540?3:j<580?4:2;
    if(j>=500&&seen.add("resize"))org.lwjgl.glfw.GLFW.glfwSetWindowSize(w.getWindow(),1280,960);
    if(w.getGuiScale()!=scale){mc.options.guiScale().set(scale);mc.resizeDisplay();}
    for(int n:new int[]{490,530,570,610})if(j>=n&&seen.add("hud"+n)){
        System.out.println("LAYOUT "+n+" "+w.getWidth()+" "+w.getHeight()+" "+w.getGuiScale()+" "+w.getGuiScaledWidth()+" "+w.getGuiScaledHeight());
        capture(mc,"hud"+n+".png");
    }
    return;
}
if(i==5 && j>=23 && j<26 && seen.add("firstV"))capture(mc,"firstV.png");
if(i==5 && j>=29 && j<33 && seen.add("thirdV"))capture(mc,"thirdV.png");
if(i==5&&j>100){
'@)
$s=$s.Replace('pending.add(name);','if(name.startsWith("hud")||name.endsWith("V.png"))pending.add(name);')
$s=$s.Replace('static final boolean ENABLED=',@'
public CourtWitness(){
    var root=(org.apache.logging.log4j.core.Logger)org.apache.logging.log4j.LogManager.getRootLogger();
    var trace=new org.apache.logging.log4j.core.appender.AbstractAppender("SolarTrace",null,null,true,org.apache.logging.log4j.core.config.Property.EMPTY_ARRAY){
        public void append(org.apache.logging.log4j.core.LogEvent e){
            if(e.getLoggerName().contains("GlDebug")&&e.getMessage().getFormattedMessage().contains("INVALID_ENUM")){
                new Throwable("SOLAR GL TRACE").printStackTrace(System.err);
            }
        }
    };
    trace.start();root.addAppender(trace);
}
static String before;
static int samples,diffs;
static String stateGL(){
    StringBuilder s=new StringBuilder();
    for(int p:new int[]{3042,2929,2884,3089})s.append(org.lwjgl.opengl.GL11.glIsEnabled(p)).append('/');
    for(int p:new int[]{2930,2932,36006,36010,32969,32968,32971,32970,34016})s.append(org.lwjgl.opengl.GL11.glGetInteger(p)).append('/');
    return s.toString();
}
@SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
public static void enter(net.minecraftforge.client.event.RenderLevelStageEvent e){
    if(scenario==5&&e.getStage()==net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES)before=stateGL();
}
@SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
public static void exit(net.minecraftforge.client.event.RenderLevelStageEvent e){
    if(before!=null&&e.getStage()==net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES){
        String after=stateGL();samples++;
        if(!before.equals(after)&&diffs++<3)System.out.println("GL DIFF "+before+" -> "+after);
        before=null;
    }
}
static final boolean ENABLED=
'@)
$s=$s.Replace('System.out.println("SOLAR END");','System.out.println("GL SAMPLES "+samples+" differences "+diffs);System.out.println("SOLAR END");')
New-Item -ItemType Directory -Force run/solarFix-driver/test|Out-Null
[IO.File]::WriteAllText((Join-Path $PWD 'run/solarFix-driver/test/CourtWitness.java'),$s)
