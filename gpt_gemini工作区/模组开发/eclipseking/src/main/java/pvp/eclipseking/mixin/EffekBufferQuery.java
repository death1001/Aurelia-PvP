package pvp.eclipseking.mixin;

import org.lwjgl.opengl.GL15;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** AAA Particles 2.2.3 queries the buffer target rather than its binding.
 * Match only the load helper's queries. Leave glBindBuffer targets untouched. */
@Pseudo
@Mixin(targets="mod.chloeprime.aaaparticles.client.render.RenderUtil",remap=false)
abstract class EffekBufferQuery {
    @ModifyArg(method="lambda$runEffekLoadCodeHealthily$0",
        at=@At(value="INVOKE",target="Lorg/lwjgl/opengl/GL41C;glGetInteger(I)I"),
        index=0,require=0,remap=false)
    private static int eclipseking$bufferBinding(int pname) {
        return pname==GL15.GL_ARRAY_BUFFER ? GL15.GL_ARRAY_BUFFER_BINDING : pname;
    }
}
