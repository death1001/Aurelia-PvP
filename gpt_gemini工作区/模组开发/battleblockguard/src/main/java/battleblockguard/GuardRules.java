package battleblockguard;

/** Pure tick rules, used by authoritative server and offline tests. */
public final class GuardRules {
    public static final int DECAY=24, REARM=10, BILL=10, LEASE=14;
    public static final float COST=2f;
    public static float reduction(long elapsed){return .7f-.6f*Math.min(DECAY,Math.max(0,elapsed))/DECAY;}
    public static boolean frontal(double fx,double fz,double dx,double dz){
        double a=Math.hypot(fx,fz),b=Math.hypot(dx,dz);
        return Double.isFinite(a)&&Double.isFinite(b)&&a>1e-6&&b>1e-6&&(fx*dx+fz*dz)/(a*b)>1e-6;
    }
    public static final class Clock {
        private long start=Long.MIN_VALUE/4, release=Long.MIN_VALUE/4, heartbeat=Long.MIN_VALUE/4, paid=Long.MIN_VALUE/4;
        private boolean down,active,blocked;
        public boolean down(){return down;}
        public boolean active(){return active;}
        public boolean blocked(){return blocked;}
        public long started(){return start;}
        public long lastPaid(){return paid;}
        public void hold(long tick,boolean valid){
            heartbeat=tick;
            if(!down){
                down=true;
                if(blocked||!valid){blocked=true;active=false;return;}
                if(tick-release>=REARM)start=tick;
                active=true;
            }else if(!valid)cancel();
        }
        public void release(long tick){
            if(down||blocked)release=tick;
            down=false;active=false;blocked=false;
        }
        public void cancel(){if(down||active){active=false;blocked=true;}}
        public void tick(long tick,boolean valid){if(down&&(!valid||tick-heartbeat>LEASE))cancel();}
        public float reductionAt(long tick){return active?reduction(tick-start):0;}
        public boolean paid(long tick){return tick-paid<BILL;}
        public boolean canReduce(long tick,float stamina){return active&&(paid(tick)||Float.isFinite(stamina)&&stamina>=COST);}
        public void pay(long tick){paid=tick;}
    }
    private GuardRules(){}
}
