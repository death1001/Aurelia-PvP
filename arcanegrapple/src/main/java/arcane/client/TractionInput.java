package arcane.client;

import arcane.S2CCablePacket.State;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.GLFW_REPEAT;

/** Input rules after the local player's binding and gameplay context have been checked. */
public final class TractionInput {
    public enum Decision { PASS, SUPPRESS, PULL }
    private TractionInput(){}
    static boolean canPull(State state){
        return state==State.LATCHED||state==State.PULLING;
    }
    public static Decision route(State state,int action){
        if(!canPull(state)||action!=GLFW_PRESS&&action!=GLFW_REPEAT)return Decision.PASS;
        return state==State.LATCHED&&action==GLFW_PRESS?Decision.PULL:Decision.SUPPRESS;
    }
}
