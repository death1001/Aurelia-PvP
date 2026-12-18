package pvp.lumenstaff;

/** Physical DOWN/UP lifecycle, independent of the vanilla/Epic "use" state. Client-thread only. */
public final class BeamInput {
    public static final int NONE=0, START_OR_REFRESH=1, STOP=2;
    private boolean held,blocked;
    private long lastRefresh=-1000;
    public int sample(boolean active,boolean physical,long tick){
        if(!active){blocked=physical;if(held){held=false;return STOP;}return NONE;}
        if(!physical){blocked=false;if(held){held=false;return STOP;}return NONE;}
        if(blocked)return NONE;
        if(!held||tick-lastRefresh>=4){held=true;lastRefresh=tick;return START_OR_REFRESH;}
        return NONE;
    }
    public void reset(){held=false;blocked=true;lastRefresh=-1000;}
}
