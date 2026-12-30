package pvp.lumenstaff;

public final class InputCases {
    static int n; static void eq(int got,int want,String msg){if(got!=want)throw new AssertionError(msg+": "+got);n++;}
    public static void main(String[] args){
        var b=new BeamInput();b.reset();
        eq(b.sample(false,false,0),0,"idle");
        eq(b.sample(true,true,1),1,"right-use press");
        for(int t=1;t<=4;t++)eq(b.sample(true,true,t),0,"held without extra refresh");
        eq(b.sample(true,true,5),1,"refresh");
        eq(b.sample(true,false,6),2,"release");
        eq(b.sample(true,false,6),0,"redundant release");
        eq(b.sample(false,true,7),0,"press while switching/GUI");
        eq(b.sample(true,true,8),0,"held from other weapon");
        eq(b.sample(true,false,9),0,"unblock after release");
        eq(b.sample(true,true,10),1,"fresh press");
        eq(b.sample(false,true,11),2,"stop on losing focus");
        eq(b.sample(true,true,12),0,"focus regain while down");
        eq(b.sample(true,false,13),0,"clean release");
        eq(b.sample(true,true,14),1,"fresh after focus");
        b.reset();eq(b.sample(true,true,15),0,"world-change latch");
        eq(b.sample(true,false,16),0,"release after world change");
        eq(b.sample(true,true,17),1,"press after world change");
        eq(b.sample(false,true,18),2,"guard interrupts held beam");
        eq(b.sample(true,true,19),0,"guard release while right held does not resume");
        eq(b.sample(true,false,20),0,"right release resets guard interruption latch");
        eq(b.sample(true,true,21),1,"fresh right press restarts beam");
        var bytes=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            for(int kind=1;kind<=10;kind++){
                var packet=new FxPacket(kind,73,java.util.List.of(new net.minecraft.world.phys.Vec3(1,2,3)),8,2407,5000000000L);
                FxPacket.encode(packet,bytes);
                eq(packet.equals(FxPacket.decode(bytes))?1:0,1,"frame round trip");
            }
            eq(bytes.readableBytes(),0,"no trailing data");
        } finally { bytes.release(); }
        System.out.println("InputCases: "+n+" checks passed");
    }
}
