# 星辉魔法扫帚完整工程
## 目录
```text
magicbroom/
  build.gradle
  generate_assets.py
  gradle/wrapper/gradle-wrapper.jar
  gradle/wrapper/gradle-wrapper.properties
  gradle.properties
  gradlew
  gradlew.bat
  README.md
  settings.gradle
  src/main/java/starbroom/BroomItem.java
  src/main/java/starbroom/C2SBroomInputPacket.java
  src/main/java/starbroom/client/BroomClient.java
  src/main/java/starbroom/client/BroomModel.java
  src/main/java/starbroom/client/BroomRenderer.java
  src/main/java/starbroom/Flight.java
  src/main/java/starbroom/MagicBroom.java
  src/main/java/starbroom/MagicBroomEntity.java
  src/main/resources/assets/magicbroom/lang/en_us.json
  src/main/resources/assets/magicbroom/lang/zh_cn.json
  src/main/resources/assets/magicbroom/models/item/magic_broom.json
  src/main/resources/assets/magicbroom/textures/entity/magic_broom.png
  src/main/resources/assets/magicbroom/textures/fx/broom_spark.png
  src/main/resources/assets/magicbroom/textures/item/magic_broom_icon.png
  src/main/resources/META-INF/mods.toml
  src/main/resources/pack.mcmeta
  src/test/java/starbroom/FlightTest.java
  verify.py
  SOURCE.md
```

## build.gradle
```gradle
plugins { id 'net.minecraftforge.gradle' version '6.0.54' }
version = '1.0.0'
group = 'pvp'
java.toolchain.languageVersion = JavaLanguageVersion.of(17)
minecraft { mappings channel: 'official', version: '1.20.1' }
dependencies {
 minecraft 'net.minecraftforge:forge:1.20.1-47.4.10'
}
tasks.withType(JavaCompile).configureEach { options.encoding='UTF-8' }
jar.finalizedBy('reobfJar')
tasks.register('flightTest', JavaExec) {
    dependsOn testClasses
    classpath = sourceSets.test.runtimeClasspath
    mainClass = 'starbroom.FlightTest'
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(17) }
}
check.dependsOn flightTest
```

## generate_assets.py
```py
"""Rebuild Magic Broom assets with Pillow. No downloaded artwork."""
from pathlib import Path
from PIL import Image, ImageDraw
from math import exp, hypot, sin
import json,random

assets=Path(__file__).resolve().parent/'src/main/resources/assets/magicbroom'
def path(name):
    f=assets/name
    f.parent.mkdir(exist_ok=True,parents=True)
    return f
def write(name,data):
    path(name).write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf8')

icon=Image.new('RGBA',(32,32))
d=ImageDraw.Draw(icon)
def star(x,y,r,color):
    d.line((x-r,y,x+r,y),color)
    d.line((x,y-r,x,y+r),color)
    d.point((x,y),'white')
dark='#251631'
d.polygon([(1,27),(4,24),(3,24),(8,19),(12,18),(14,15),(17,18),(13,25),(8,30),(8,28),(3,31),(4,28)],dark)
d.polygon([(3,27),(9,20),(13,18),(15,20),(12,25),(6,29),(7,26)],'#c76432')
for x,y,c in [(4,26,'#ffdb80'),(5,28,'#fff3ac'),(8,27,'#f89e3c'),(10,26,'#ffdc66'),(6,24,'#e29436')]:
    d.line((x,y,14,19),c)
for c,w in [(dark,5),('#603465',3),('#af6d91',1)]:
    d.line([(13,19),(23,9),(26,5),(28,5)],c,w)
d.line((15,18,24,9),'#371b45')
for x,y in [(11,18),(14,15),(22,7),(25,4)]:
    d.line((x-1,y,x+3,y+4),dark,3)
    d.line((x-1,y,x+3,y+4),'#d98a39')
    d.line((x,y+1,x+1,y+2),'#fff2a1')
for x,y in [(28,4),(14,18)]:
    for r,c in [(3,dark),(2,'#4351d1'),(1,'#20eaff')]:
        d.polygon([(x-r,y),(x,y-r),(x+r,y),(x,y+r)],c)
    d.point((x,y-1),'white')
for x,y,r,c in [(5,15,2,'#66daff'),(21,23,2,'#aa84ff'),(14,6,1,'#ffd663'),(24,16,1,'#4ef9f7'),(2,20,1,'#a879ff')]:
    star(x,y,r,c)
icon.save(path('textures/item/magic_broom_icon.png'))

sheet=Image.new('RGB',(64,64))
rng=random.Random(42)
for y in range(64):
    for x in range(64):
        noise=rng.randint(-8,8)
        if y<28:
            t=(x+round(sin(y*.52+x*.23)))%6
            color=[(43,20,53),(81,38,79),(123,70,97),(83,43,82),(52,27,59),(64,30,71)][t]
            if y%9==2 and x%4 in (1,2):color=(193,109,72)
        elif y<40 and x<20:
            color=[(129,60,27),(232,154,52),(255,230,133),(255,194,71),(162,78,29)][(x+y)%5]
        elif y<40:
            color=[(85,34,192),(108,105,255),(44,211,255),(166,255,255),(42,146,224)][(x+y//2)%5]
        else:
            t=(x+(y//6 if x>29 else 0))%5
            color=[(174,76,28),(247,170,56),(255,225,129),(255,196,72),(205,116,39)][t]
            if x>=30:color=(color[0]-17,color[1]-35,color[2]+14)
        sheet.putpixel((x,y),tuple(max(0,min(255,k+noise)) for k in color))
sheet.save(path('textures/entity/magic_broom.png'))

spark=Image.new('RGBA',(64,64))
for j in range(64):
    for i in range(64):
        x,y=abs(i-31.5)/32,abs(j-31.5)/32
        r=hypot(x,y)
        brightness=min(1,(exp(-r*5)*.78+exp(-x*y*132)*(1-r)**2*1.8)*max(0,1-r))
        spark.putpixel((i,j),(int((110+145*brightness)*brightness),int(245*brightness),
                                  int(255*brightness),int(255*brightness)))
spark.save(path('textures/fx/broom_spark.png'))
write('models/item/magic_broom.json',{'parent':'minecraft:item/handheld','textures':{'layer0':'magicbroom:item/magic_broom_icon'}})
for lang,name,descend,charge,lines in [
 ('zh_cn','星辉魔法扫帚','扫帚下降','✦ 星辉汇聚 ✦',[
 '§b主手长按右键 0.5 秒召唤并骑乘','§d约 4 倍创造飞速 · 松开方向键悬停',
 '§7W / S 沿视线飞行 · A / D 横移','§7空格升 · 左 Ctrl 降（默认）· Shift 收回']),
 ('en_us','Starlight Magic Broom','Descend on broom','Gathering starlight',[
 '§bHold right-click for 0.5s in the main hand to ride.',
 '§d4x creative speed. Release movement keys to hover.',
 '§7W / S follow your gaze. A / D strafe.',
 '§7Space ascends. Left Ctrl descends by default. Shift recalls.'])]:
    write('lang/'+lang+'.json',{'item.magicbroom.magic_broom':name,'entity.magicbroom.magic_broom':name,
        'key.magicbroom.descend':descend,'magicbroom.summon':charge,
        **{'magicbroom.tip.'+str(i):text for i,text in enumerate(lines)}})
print('Magic Broom assets generated.')
```

## gradle/wrapper/gradle-wrapper.properties
```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.8-bin.zip
networkTimeout=10000
validateDistributionUrl=false
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

## gradle.properties
```properties
org.gradle.jvmargs=-Xmx3G -Dfile.encoding=UTF-8
```

## gradlew
```
#!/bin/sh

#
# Copyright © 2015-2021 the original authors.
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#      https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

##############################################################################
#
#   Gradle start up script for POSIX generated by Gradle.
#
#   Important for running:
#
#   (1) You need a POSIX-compliant shell to run this script. If your /bin/sh is
#       noncompliant, but you have some other compliant shell such as ksh or
#       bash, then to run this script, type that shell name before the whole
#       command line, like:
#
#           ksh Gradle
#
#       Busybox and similar reduced shells will NOT work, because this script
#       requires all of these POSIX shell features:
#         * functions;
#         * expansions «$var», «${var}», «${var:-default}», «${var+SET}»,
#           «${var#prefix}», «${var%suffix}», and «$( cmd )»;
#         * compound commands having a testable exit status, especially «case»;
#         * various built-in commands including «command», «set», and «ulimit».
#
#   Important for patching:
#
#   (2) This script targets any POSIX shell, so it avoids extensions provided
#       by Bash, Ksh, etc; in particular arrays are avoided.
#
#       The "traditional" practice of packing multiple parameters into a
#       space-separated string is a well documented source of bugs and security
#       problems, so this is (mostly) avoided, by progressively accumulating
#       options in "$@", and eventually passing that to Java.
#
#       Where the inherited environment variables (DEFAULT_JVM_OPTS, JAVA_OPTS,
#       and GRADLE_OPTS) rely on word-splitting, this is performed explicitly;
#       see the in-line comments for details.
#
#       There are tweaks for specific operating systems such as AIX, CygWin,
#       Darwin, MinGW, and NonStop.
#
#   (3) This script is generated from the Groovy template
#       https://github.com/gradle/gradle/blob/HEAD/platforms/jvm/plugins-application/src/main/resources/org/gradle/api/internal/plugins/unixStartScript.txt
#       within the Gradle project.
#
#       You can find Gradle at https://github.com/gradle/gradle/.
#
##############################################################################

# Attempt to set APP_HOME

# Resolve links: $0 may be a link
app_path=$0

# Need this for daisy-chained symlinks.
while
    APP_HOME=${app_path%"${app_path##*/}"}  # leaves a trailing /; empty if no leading path
    [ -h "$app_path" ]
do
    ls=$( ls -ld "$app_path" )
    link=${ls#*' -> '}
    case $link in             #(
      /*)   app_path=$link ;; #(
      *)    app_path=$APP_HOME$link ;;
    esac
done

# This is normally unused
# shellcheck disable=SC2034
APP_BASE_NAME=${0##*/}
# Discard cd standard output in case $CDPATH is set (https://github.com/gradle/gradle/issues/25036)
APP_HOME=$( cd "${APP_HOME:-./}" > /dev/null && pwd -P ) || exit

# Use the maximum available, or set MAX_FD != -1 to use that value.
MAX_FD=maximum

warn () {
    echo "$*"
} >&2

die () {
    echo
    echo "$*"
    echo
    exit 1
} >&2

# OS specific support (must be 'true' or 'false').
cygwin=false
msys=false
darwin=false
nonstop=false
case "$( uname )" in                #(
  CYGWIN* )         cygwin=true  ;; #(
  Darwin* )         darwin=true  ;; #(
  MSYS* | MINGW* )  msys=true    ;; #(
  NONSTOP* )        nonstop=true ;;
esac

CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar


# Determine the Java command to use to start the JVM.
if [ -n "$JAVA_HOME" ] ; then
    if [ -x "$JAVA_HOME/jre/sh/java" ] ; then
        # IBM's JDK on AIX uses strange locations for the executables
        JAVACMD=$JAVA_HOME/jre/sh/java
    else
        JAVACMD=$JAVA_HOME/bin/java
    fi
    if [ ! -x "$JAVACMD" ] ; then
        die "ERROR: JAVA_HOME is set to an invalid directory: $JAVA_HOME

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation."
    fi
else
    JAVACMD=java
    if ! command -v java >/dev/null 2>&1
    then
        die "ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation."
    fi
fi

# Increase the maximum file descriptors if we can.
if ! "$cygwin" && ! "$darwin" && ! "$nonstop" ; then
    case $MAX_FD in #(
      max*)
        # In POSIX sh, ulimit -H is undefined. That's why the result is checked to see if it worked.
        # shellcheck disable=SC2039,SC3045
        MAX_FD=$( ulimit -H -n ) ||
            warn "Could not query maximum file descriptor limit"
    esac
    case $MAX_FD in  #(
      '' | soft) :;; #(
      *)
        # In POSIX sh, ulimit -n is undefined. That's why the result is checked to see if it worked.
        # shellcheck disable=SC2039,SC3045
        ulimit -n "$MAX_FD" ||
            warn "Could not set maximum file descriptor limit to $MAX_FD"
    esac
fi

# Collect all arguments for the java command, stacking in reverse order:
#   * args from the command line
#   * the main class name
#   * -classpath
#   * -D...appname settings
#   * --module-path (only if needed)
#   * DEFAULT_JVM_OPTS, JAVA_OPTS, and GRADLE_OPTS environment variables.

# For Cygwin or MSYS, switch paths to Windows format before running java
if "$cygwin" || "$msys" ; then
    APP_HOME=$( cygpath --path --mixed "$APP_HOME" )
    CLASSPATH=$( cygpath --path --mixed "$CLASSPATH" )

    JAVACMD=$( cygpath --unix "$JAVACMD" )

    # Now convert the arguments - kludge to limit ourselves to /bin/sh
    for arg do
        if
            case $arg in                                #(
              -*)   false ;;                            # don't mess with options #(
              /?*)  t=${arg#/} t=/${t%%/*}              # looks like a POSIX filepath
                    [ -e "$t" ] ;;                      #(
              *)    false ;;
            esac
        then
            arg=$( cygpath --path --ignore --mixed "$arg" )
        fi
        # Roll the args list around exactly as many times as the number of
        # args, so each arg winds up back in the position where it started, but
        # possibly modified.
        #
        # NB: a `for` loop captures its iteration list before it begins, so
        # changing the positional parameters here affects neither the number of
        # iterations, nor the values presented in `arg`.
        shift                   # remove old arg
        set -- "$@" "$arg"      # push replacement arg
    done
fi


# Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS to pass JVM options to this script.
DEFAULT_JVM_OPTS='"-Xmx64m" "-Xms64m"'

# Collect all arguments for the java command:
#   * DEFAULT_JVM_OPTS, JAVA_OPTS, JAVA_OPTS, and optsEnvironmentVar are not allowed to contain shell fragments,
#     and any embedded shellness will be escaped.
#   * For example: A user cannot expect ${Hostname} to be expanded, as it is an environment variable and will be
#     treated as '${Hostname}' itself on the command line.

set -- \
        "-Dorg.gradle.appname=$APP_BASE_NAME" \
        -classpath "$CLASSPATH" \
        org.gradle.wrapper.GradleWrapperMain \
        "$@"

# Stop when "xargs" is not available.
if ! command -v xargs >/dev/null 2>&1
then
    die "xargs is not available"
fi

# Use "xargs" to parse quoted args.
#
# With -n1 it outputs one arg per line, with the quotes and backslashes removed.
#
# In Bash we could simply go:
#
#   readarray ARGS < <( xargs -n1 <<<"$var" ) &&
#   set -- "${ARGS[@]}" "$@"
#
# but POSIX shell has neither arrays nor command substitution, so instead we
# post-process each arg (as a line of input to sed) to backslash-escape any
# character that might be a shell metacharacter, then use eval to reverse
# that process (while maintaining the separation between arguments), and wrap
# the whole thing up as a single "set" statement.
#
# This will of course break if any of these variables contains a newline or
# an unmatched quote.
#

eval "set -- $(
        printf '%s\n' "$DEFAULT_JVM_OPTS $JAVA_OPTS $GRADLE_OPTS" |
        xargs -n1 |
        sed ' s~[^-[:alnum:]+,./:=@_]~\\&~g; ' |
        tr '\n' ' '
    )" '"$@"'

exec "$JAVACMD" "$@"
```

## gradlew.bat
```bat
@rem
@rem Copyright 2015 the original author or authors.
@rem
@rem Licensed under the Apache License, Version 2.0 (the "License");
@rem you may not use this file except in compliance with the License.
@rem You may obtain a copy of the License at
@rem
@rem      https://www.apache.org/licenses/LICENSE-2.0
@rem
@rem Unless required by applicable law or agreed to in writing, software
@rem distributed under the License is distributed on an "AS IS" BASIS,
@rem WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
@rem See the License for the specific language governing permissions and
@rem limitations under the License.
@rem

@if "%DEBUG%"=="" @echo off
@rem ##########################################################################
@rem
@rem  Gradle startup script for Windows
@rem
@rem ##########################################################################

@rem Set local scope for the variables with windows NT shell
if "%OS%"=="Windows_NT" setlocal

set DIRNAME=%~dp0
if "%DIRNAME%"=="" set DIRNAME=.
@rem This is normally unused
set APP_BASE_NAME=%~n0
set APP_HOME=%DIRNAME%

@rem Resolve any "." and ".." in APP_HOME to make it shorter.
for %%i in ("%APP_HOME%") do set APP_HOME=%%~fi

@rem Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS to pass JVM options to this script.
set DEFAULT_JVM_OPTS="-Xmx64m" "-Xms64m"

@rem Find java.exe
if defined JAVA_HOME goto findJavaFromJavaHome

set JAVA_EXE=java.exe
%JAVA_EXE% -version >NUL 2>&1
if %ERRORLEVEL% equ 0 goto execute

echo. 1>&2
echo ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH. 1>&2
echo. 1>&2
echo Please set the JAVA_HOME variable in your environment to match the 1>&2
echo location of your Java installation. 1>&2

goto fail

:findJavaFromJavaHome
set JAVA_HOME=%JAVA_HOME:"=%
set JAVA_EXE=%JAVA_HOME%/bin/java.exe

if exist "%JAVA_EXE%" goto execute

echo. 1>&2
echo ERROR: JAVA_HOME is set to an invalid directory: %JAVA_HOME% 1>&2
echo. 1>&2
echo Please set the JAVA_HOME variable in your environment to match the 1>&2
echo location of your Java installation. 1>&2

goto fail

:execute
@rem Setup the command line

set CLASSPATH=%APP_HOME%\gradle\wrapper\gradle-wrapper.jar


@rem Execute Gradle
"%JAVA_EXE%" %DEFAULT_JVM_OPTS% %JAVA_OPTS% %GRADLE_OPTS% "-Dorg.gradle.appname=%APP_BASE_NAME%" -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*

:end
@rem End local scope for the variables with windows NT shell
if %ERRORLEVEL% equ 0 goto mainEnd

:fail
rem Set variable GRADLE_EXIT_CONSOLE if you need the _script_ return code instead of
rem the _cmd.exe /c_ return code!
set EXIT_CODE=%ERRORLEVEL%
if %EXIT_CODE% equ 0 set EXIT_CODE=1
if not ""=="%GRADLE_EXIT_CONSOLE%" exit %EXIT_CODE%
exit /b %EXIT_CODE%

:mainEnd
if "%OS%"=="Windows_NT" endlocal

:omega
```

## settings.gradle
```gradle
pluginManagement {
 repositories { gradlePluginPortal(); maven { url = 'https://maven.minecraftforge.net/' } }
}
rootProject.name='magicbroom'
```

## src/main/java/starbroom/BroomItem.java
```java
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
```

## src/main/java/starbroom/C2SBroomInputPacket.java
```java
package starbroom;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public record C2SBroomInputPacket(int vehicle,byte forward,byte side,byte lift) {
    void encode(FriendlyByteBuf b){b.writeVarInt(vehicle).writeByte(forward).writeByte(side).writeByte(lift);}
    static C2SBroomInputPacket decode(FriendlyByteBuf b){
        return new C2SBroomInputPacket(b.readVarInt(),b.readByte(),b.readByte(),b.readByte());
    }
    void handle(ServerPlayer p){
        if(p==null||!(p.getVehicle() instanceof MagicBroomEntity b)||b.getId()!=vehicle
            ||b.getControllingPassenger()!=p||!p.getUUID().equals(b.owner)
            ||Math.abs(forward)>1||Math.abs(side)>1||Math.abs(lift)>1)return;
        b.acceptInput(forward,side,lift);
    }
}
```

## src/main/java/starbroom/client/BroomClient.java
```java
package starbroom.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.*;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;
import starbroom.*;
import java.util.*;

@Mod.EventBusSubscriber(modid=MagicBroom.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class BroomClient {
    private static final KeyMapping DOWN=new KeyMapping("key.magicbroom.descend",KeyConflictContext.IN_GAME,
        InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_LEFT_CONTROL,"key.categories.movement");
    private static final DustParticleOptions[] COLORS={
        new DustParticleOptions(new Vector3f(.18f,.93f,1),.72f),
        new DustParticleOptions(new Vector3f(.65f,.19f,1),.85f),
        new DustParticleOptions(new Vector3f(1,.72f,.21f),.6f)};
    static final Map<MagicBroomEntity,Deque<Vec3>> TRAILS=new WeakHashMap<>();
    private static final Set<MagicBroomEntity> tracked=Collections.newSetFromMap(new WeakHashMap<>());
    private static C2SBroomInputPacket sent;
    private static void join(EntityJoinLevelEvent e){
        if(e.getLevel().isClientSide&&e.getEntity() instanceof MagicBroomEntity b)tracked.add(b);
    }
    private static void leave(EntityLeaveLevelEvent e){
        if(e.getLevel().isClientSide&&e.getEntity() instanceof MagicBroomEntity b){
            tracked.remove(b);
            TRAILS.remove(b);
        }
    }
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e){e.register(DOWN);}
    @SubscribeEvent public static void renderer(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(MagicBroom.TYPE.get(),BroomRenderer::new);
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            MinecraftForge.EVENT_BUS.addListener(BroomClient::tick);
            MinecraftForge.EVENT_BUS.addListener(BroomClient::join);
            MinecraftForge.EVENT_BUS.addListener(BroomClient::leave);
            MinecraftForge.EVENT_BUS.addListener(BroomClient::hud);
        });
    }
    private static void hud(RenderGuiEvent.Post e){
        var mc=Minecraft.getInstance();
        var p=mc.player;
        if(p==null||mc.options.hideGui||!p.isUsingItem()||!p.getUseItem().is(MagicBroom.ITEM.get()))return;
        var g=e.getGuiGraphics();
        int x=g.guiWidth()/2,y=g.guiHeight()/2+23;
        g.drawCenteredString(mc.font,Component.translatable("magicbroom.summon"),x,y,0xffc9ffff);
        g.fill(x-31,y+11,x+31,y+15,0xdf24133c);
        g.fill(x-30,y+12,x-30+6*p.getTicksUsingItem(),y+14,0xff68faff);
    }
    private static int axis(KeyMapping pos,KeyMapping neg){return (pos.isDown()?1:0)-(neg.isDown()?1:0);}
    private static void tick(TickEvent.ClientTickEvent e){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null){TRAILS.clear();sent=null;return;}
        if(mc.isPaused())return;
        if(e.phase==TickEvent.Phase.START){
            if(!(mc.player.getVehicle() instanceof MagicBroomEntity b)){sent=null;return;}
            var o=mc.options;
            boolean active=mc.screen==null&&mc.isWindowActive();
            b.forward=active?axis(o.keyUp,o.keyDown):0;
            b.side=active?axis(o.keyLeft,o.keyRight):0;
            b.lift=active?axis(o.keyJump,DOWN):0;
            var msg=new C2SBroomInputPacket(b.getId(),(byte)b.forward,(byte)b.side,(byte)b.lift);
            if(!msg.equals(sent)||b.tickCount%5==0){MagicBroom.NET.sendToServer(msg);sent=msg;}
            return;
        }
        for(var b:tracked){
            if(b.level()!=mc.level||b.isRemoved()||b.distanceToSqr(mc.player)>96*96)continue;
            var points=TRAILS.computeIfAbsent(b,k->{
                mc.getSoundManager().play(new Wind(k));
                return new ArrayDeque<>();
            });
            Vec3 tip=b.position().add(tail(b.getYRot(),b.getXRot()));
            double speed=points.isEmpty()?0:tip.distanceTo(points.getFirst());
            if(speed>4)points.clear();
            points.addFirst(tip);
            while(points.size()>12)points.removeLast();
            var rng=mc.level.random;
            if(speed<.045&&b.tickCount%6!=0)continue;
            for(int i=0;i<(speed>.65?3:1);i++){
                Vec3 pos=tip.add(rng.nextGaussian()*.08,rng.nextGaussian()*.09,rng.nextGaussian()*.08);
                if(pos.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())<.8)continue;
                ParticleOptions type=i==0&&b.tickCount%3==0?ParticleTypes.END_ROD:
                    i==1&&b.tickCount%4==0?ParticleTypes.GLOW:COLORS[rng.nextInt(3)];
                mc.level.addParticle(type,pos.x,pos.y,pos.z,0,.012,0);
            }
        }
    }
    static Vec3 tail(float yaw,float pitch){
        return Vec3.directionFromRotation(pitch,yaw).scale(-1.36).add(0,.59,0);
    }
    private static final class Wind extends AbstractTickableSoundInstance {
        private final MagicBroomEntity broom;
        Wind(MagicBroomEntity b){
            super(SoundEvents.ELYTRA_FLYING,SoundSource.PLAYERS,RandomSource.create());
            broom=b;looping=true;volume=.001f;pitch=.77f;
            x=b.getX();y=b.getY();z=b.getZ();
        }
        @Override public void tick(){
            if(broom.isRemoved()||broom.level()!=Minecraft.getInstance().level){stop();return;}
            x=broom.getX();y=broom.getY();z=broom.getZ();
            double speed=Math.min(1,broom.position().distanceTo(new Vec3(broom.xo,broom.yo,broom.zo)));
            volume+=((float)speed*.19f-volume)*.24f;
            pitch=.73f+.39f*(float)speed;
        }
    }
}
```

## src/main/java/starbroom/client/BroomModel.java
```java
package starbroom.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import starbroom.MagicBroomEntity;

public final class BroomModel extends EntityModel<MagicBroomEntity> {
    private final ModelPart root;
    public BroomModel(){
        MeshDefinition mesh=new MeshDefinition();
        PartDefinition base=mesh.getRoot();
        // Positive Z points along the handle towards the rider's destination.
        base.addOrReplaceChild("shaft",CubeListBuilder.create().texOffs(0,0)
            .addBox(-1,-1,-10,2,2,24),PartPose.ZERO);
        base.addOrReplaceChild("grip",CubeListBuilder.create().texOffs(0,0)
            .addBox(-1,-1,0,2,2,7),PartPose.offsetAndRotation(0,0,13,-.27f,0,0));
        for(int z:new int[]{-12,-9,9,13,19}){
            float r=z<0?2:1.5f;
            base.addOrReplaceChild("gold"+z,CubeListBuilder.create().texOffs(0,28)
                .addBox(-r,-r,-.5f,r*2,r*2,1),PartPose.offset(0,z==19?1.6f:0,z));
        }
        for(int i=0;i<12;i++){
            float a=i*(float)Math.PI/6;
            float len=10+i%3;
            base.addOrReplaceChild("plume"+i,CubeListBuilder.create().texOffs(i%2*30,40)
                .addBox(-1,-1,-len,2,2,len),PartPose.offsetAndRotation(1.45f*(float)Math.sin(a),
                    1.45f*(float)Math.cos(a),-11,.19f*(float)Math.cos(a),-.19f*(float)Math.sin(a),a));
        }
        base.addOrReplaceChild("heart",CubeListBuilder.create().texOffs(30,40)
            .addBox(-2,-2,-23,4,4,11),PartPose.ZERO);
        base.addOrReplaceChild("crystal",CubeListBuilder.create().texOffs(22,28)
            .addBox(-1.5f,-1.5f,-1.5f,3,3,3),PartPose.offsetAndRotation(0,2,21,.78f,0,.78f));
        base.addOrReplaceChild("gem",CubeListBuilder.create().texOffs(22,28)
            .addBox(-2,-2,-1,4,4,2),PartPose.offsetAndRotation(0,0,-10.5f,0,0,.78f));
        root=LayerDefinition.create(mesh,64,64).bakeRoot();
    }
    @Override public void setupAnim(MagicBroomEntity entity,float stride,float speed,float age,float yaw,float pitch){
        root.getChild("gem").zRot=age*.065f;
    }
    @Override public void renderToBuffer(PoseStack stack,VertexConsumer vertices,int light,int overlay,float r,float g,float b,float a){
        for(String name:new String[]{"gem","crystal"})root.getChild(name).visible=false;
        root.render(stack,vertices,light,overlay,r,g,b,a);
        for(String name:new String[]{"gem","crystal"}){
            ModelPart part=root.getChild(name);
            part.visible=true;
            part.render(stack,vertices,15728880,overlay,r,g,b,a);
        }
    }
}
```

## src/main/java/starbroom/client/BroomRenderer.java
```java
package starbroom.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import starbroom.*;

public final class BroomRenderer extends EntityRenderer<MagicBroomEntity> {
    private static final ResourceLocation WOOD=MagicBroom.id("textures/entity/magic_broom.png");
    private static final RenderType SPARK=RenderType.eyes(MagicBroom.id("textures/fx/broom_spark.png"));
    private final BroomModel model=new BroomModel();
    public BroomRenderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=.32f;}
    @Override public ResourceLocation getTextureLocation(MagicBroomEntity b){return WOOD;}
    @Override public void render(MagicBroomEntity b,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        float time=b.tickCount+partial;
        float heading=Mth.rotLerp(partial,b.yRotO,b.getYRot());
        float pitch=Mth.lerp(partial,b.xRotO,b.getXRot());
        float bank=Mth.lerp(partial,b.previousBank,b.bank);
        pose.pushPose();
        pose.translate(0,.59+.014*Math.sin(time*.12),0);
        pose.mulPose(Axis.YP.rotationDegrees(-heading));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(-bank));
        model.setupAnim(b,0,0,time,0,0);
        model.renderToBuffer(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(WOOD)),light,OverlayTexture.NO_OVERLAY,1,1,1,1);
        var lines=buffers.getBuffer(RenderType.lightning());
        for(int i=0;i<40;i++){
            float a=i*Mth.TWO_PI/40+time*.055f,c=a+Mth.TWO_PI/40;
            if(i%10>7)continue;
            var matrix=pose.last().pose();
            for(int j=0;j<4;j++){
                float angle=j==0||j==3?a:c,radius=j<2?.214f:.226f;
                lines.vertex(matrix,Mth.cos(angle)*radius,Mth.sin(angle)*radius,-.68f).color(88,233,255,160).endVertex();
            }
        }
        pose.popPose();
        Vec3 tail=BroomClient.tail(heading,pitch);
        Vec3 origin=b.getPosition(partial);
        var history=BroomClient.TRAILS.get(b);
        if(history!=null&&history.size()>1){
            for(int strand=0;strand<3;strand++){
                Vec3 previous=tail,offset=Vec3.ZERO;
                int n=0;
                for(Vec3 point:history){
                    if(n++==0)continue;
                    Vec3 next=point.subtract(origin);
                    if(next.distanceToSqr(previous)>16)break;
                    float fade=1-n/13f;
                    float phase=time*.29f-n*.73f+strand*Mth.TWO_PI/3;
                    Vec3 across=Vec3.directionFromRotation(0,heading+90);
                    Vec3 shift=across.scale(.087*Mth.cos(phase)).add(0,.087*Mth.sin(phase),0);
                    Vec3 width=across.add(0,1,0).scale(.022*fade);
                    int rgb=strand==0?0x51faff:strand==1?0xb365ff:0xffc765;
                    if(next.distanceToSqr(previous)>.002){
                        Vec3 start=previous.add(offset),end=next.add(shift);
                        for(Vec3 v:new Vec3[]{start.subtract(width),start.add(width),end.add(width),end.subtract(width)})
                            lines.vertex(pose.last().pose(),(float)v.x,(float)v.y,(float)v.z)
                                .color(rgb>>16,(rgb>>8)&255,rgb&255,(int)(fade*155)).endVertex();
                    }
                    previous=next;offset=shift;
                }
            }
        }
        var spark=buffers.getBuffer(SPARK);
        star(pose,spark,tail,.19f+.035f*Mth.cos(time*.28f),time*2);
        for(int i=0;i<3;i++){
            float angle=time*.08f+i*Mth.TWO_PI/3;
            Vec3 v=new Vec3(.22*Mth.cos(angle),.22*Mth.sin(angle),-.68)
                .xRot(-pitch*Mth.DEG_TO_RAD).yRot(-heading*Mth.DEG_TO_RAD).add(0,.59,0);
            star(pose,spark,v,.077f,-time*3);
        }
        super.render(b,yaw,partial,pose,buffers,light);
    }
    private void star(PoseStack pose,VertexConsumer out,Vec3 pos,float r,float angle){
        pose.pushPose();
        pose.translate(pos.x,pos.y,pos.z);
        pose.mulPose(entityRenderDispatcher.cameraOrientation());
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        for(int i=0;i<4;i++){
            int u=i>1?1:0,v=i==0||i==3?0:1;
            out.vertex(pose.last().pose(),(2*u-1)*r,(1-2*v)*r,0).color(255,255,255,255).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(pose.last().normal(),0,1,0).endVertex();
        }
        pose.popPose();
    }
}
```

## src/main/java/starbroom/Flight.java
```java
package starbroom;

import net.minecraft.world.phys.Vec3;

public final class Flight {
    public static final double CRUISE=2.18, LIFT=1.60;
    public static final int ACCEL_TICKS=5,BRAKE_TICKS=4;
    private Flight(){}
    public static Vec3 step(Vec3 velocity,float yaw,float pitch,int forward,int side,int lift){
        double y=Math.toRadians(yaw),p=Math.toRadians(pitch);
        Vec3 direction=new Vec3(-Math.sin(y)*Math.cos(p)*forward+Math.cos(y)*side,
            -Math.sin(p)*forward+lift,Math.cos(y)*Math.cos(p)*forward+Math.sin(y)*side);
        boolean idle=direction.lengthSqr()<1e-8;
        Vec3 target=idle?Vec3.ZERO:direction.normalize().scale(forward==0&&side==0?LIFT:CRUISE);
        Vec3 delta=target.subtract(velocity);
        double limit=CRUISE/(idle?BRAKE_TICKS:ACCEL_TICKS);
        return delta.length()<=limit+1e-8?target:velocity.add(delta.normalize().scale(limit));
    }
}
```

## src/main/java/starbroom/MagicBroom.java
```java
package starbroom;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod(MagicBroom.ID)
public final class MagicBroom {
    public static final String ID="magicbroom";
    public static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<BroomItem> ITEM=ITEMS.register("magic_broom",BroomItem::new);
    public static final RegistryObject<EntityType<MagicBroomEntity>> TYPE=TYPES.register("magic_broom",
        ()->EntityType.Builder.<MagicBroomEntity>of(MagicBroomEntity::new,MobCategory.MISC)
            .sized(.65f,1.65f).clientTrackingRange(10).updateInterval(1).noSave().noSummon()
            .build("magicbroom:magic_broom"));
    public static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(id("flight"),()->"1","1"::equals,"1"::equals);
    public MagicBroom(FMLJavaModLoadingContext ctx){
        var bus=ctx.getModEventBus();
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener(this::tab);
        NET.messageBuilder(C2SBroomInputPacket.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SBroomInputPacket::encode).decoder(C2SBroomInputPacket::decode)
            .consumerMainThread((msg,c)->msg.handle(c.get().getSender())).add();
        var events=MinecraftForge.EVENT_BUS;
        events.addListener(this::login);
        events.addListener(this::logout);
        events.addListener(this::fall);
        events.addListener(this::tick);
        events.addListener(EventPriority.LOWEST,this::death);
    }
    private void tab(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)e.accept(ITEM.get());
    }
    private void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p)MagicBroomEntity.recover(p,null,false);
    }
    private void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)release(p,false);
    }
    private void death(LivingDeathEvent e){
        if(e.getEntity() instanceof ServerPlayer p)
            release(p,!p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY));
    }
    private void release(ServerPlayer p,boolean drop){
        MagicBroomEntity.recover(p,null,drop);
        if(p.getVehicle() instanceof MagicBroomEntity b)b.discard();
    }
    private void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        if(!(p.getVehicle() instanceof MagicBroomEntity)&&p.isAlive()&&p.getPersistentData().contains(MagicBroomEntity.KEY))
            MagicBroomEntity.recover(p,null,false);
        if(MagicBroomEntity.protectedFromFall(p))p.fallDistance=0;
    }
    private void fall(LivingFallEvent e){
        if(e.getEntity() instanceof ServerPlayer p && MagicBroomEntity.protectedFromFall(p)){
            p.fallDistance=0;
            e.setCanceled(true);
        }
    }
}
```

## src/main/java/starbroom/MagicBroomEntity.java
```java
package starbroom;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public final class MagicBroomEntity extends Entity {
    static final String KEY="magicbroom.ride", GRACE="magicbroom.grace";
    private static final EntityDataAccessor<Byte> BANK=SynchedEntityData.defineId(MagicBroomEntity.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> CLIMB=SynchedEntityData.defineId(MagicBroomEntity.class,EntityDataSerializers.BYTE);
    UUID owner;
    private ItemStack held=ItemStack.EMPTY;
    private int steps,lastInput=-20;
    private Vec3 destination=Vec3.ZERO;
    private float targetYaw,targetPitch,health=12;
    public float bank,previousBank;
    public int forward,side,lift;
    public MagicBroomEntity(EntityType<? extends MagicBroomEntity> type,Level level){
        super(type,level);
        setNoGravity(true);
    }
    @Override protected void defineSynchedData(){
        entityData.define(BANK,(byte)0);
        entityData.define(CLIMB,(byte)0);
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public LivingEntity getControllingPassenger(){return getFirstPassenger() instanceof Player p?p:null;}
    @Override protected boolean canAddPassenger(Entity e){return !isVehicle()&&e.getUUID().equals(owner);}
    @Override public double getPassengersRidingOffset(){return .35;}
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity rider){return position();}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean isPickable(){return isAlive();}
    @Override public boolean hurt(DamageSource source,float amount){
        if(isInvulnerableTo(source)||isRemoved()||amount<=0||hasPassenger(source.getEntity()))return false;
        if(!level().isClientSide&&(health-=amount)<=0)discard();
        return true;
    }
    void store(ServerPlayer rider,ItemStack stack){
        held=stack.copy();
        CompoundTag tag=new CompoundTag();
        tag.putUUID("Vehicle",getUUID());
        tag.put("Stack",held.save(new CompoundTag()));
        rider.getPersistentData().put(KEY,tag);
    }
    // Only the player journal can authorize a return. The vehicle is never saved in chunks.
    static void recover(ServerPlayer p,MagicBroomEntity source,boolean drop){
        var data=p.getPersistentData();
        if(!data.contains(KEY))return;
        var tag=data.getCompound(KEY);
        if(source!=null&&(!tag.hasUUID("Vehicle")||!source.getUUID().equals(tag.getUUID("Vehicle"))))return;
        ItemStack item=source!=null&&!source.held.isEmpty()?source.held:ItemStack.of(tag.getCompound("Stack"));
        if(item.isEmpty())return;
        data.remove(KEY);
        if(source!=null)source.held=ItemStack.EMPTY;
        data.putLong(GRACE,p.level().getGameTime()+60);
        p.fallDistance=0;
        if(!drop){
            if(p.getMainHandItem().isEmpty())p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,item);
            else if(p.getInventory().getFreeSlot()!=-1)p.getInventory().placeItemBackInInventory(item);
            else {
                var dropped=p.drop(item,false);
                if(dropped!=null){
                    dropped.setTarget(p.getUUID());
                    dropped.setNoPickUpDelay();
                    dropped.setDeltaMovement(Vec3.ZERO);
                }
            }
        } else p.drop(item,false);
        p.level().playSound(null,p.blockPosition(),SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,.65f,.84f);
    }
    static boolean protectedFromFall(ServerPlayer p){
        return p.getVehicle() instanceof MagicBroomEntity||p.getPersistentData().getLong(GRACE)>p.level().getGameTime();
    }
    @Override protected void removePassenger(Entity passenger){
        super.removePassenger(passenger);
        if(passenger instanceof ServerPlayer p)recover(p,this,false);
    }
    @Override public void remove(RemovalReason reason){
        if(getFirstPassenger() instanceof ServerPlayer p)recover(p,this,false);
        super.remove(reason);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag){
        if(!held.isEmpty())tag.put("Broom",held.save(new CompoundTag()));
        if(owner!=null)tag.putUUID("Owner",owner);
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag){
        held=ItemStack.of(tag.getCompound("Broom"));
        if(tag.hasUUID("Owner"))owner=tag.getUUID("Owner");
    }
    void acceptInput(byte f,byte s,byte up){
        lastInput=tickCount;
        entityData.set(BANK,s);
        float pitch=getControllingPassenger().getXRot();
        entityData.set(CLIMB,(byte)Mth.clamp(Math.round(pitch*f-up*32),-55,55));
    }
    @Override public void lerpTo(double x,double y,double z,float yaw,float pitch,int count,boolean teleport){
        if(isControlledByLocalInstance())return;
        destination=new Vec3(x,y,z);
        targetYaw=yaw;
        targetPitch=pitch;
        steps=3;
        if(position().distanceToSqr(destination)>100)steps=1;
    }
    @Override public void tick(){
        super.tick();
        fallDistance=0;
        var rider=getControllingPassenger();
        if(!level().isClientSide){
            if(rider==null||!rider.getUUID().equals(owner)||!rider.isAlive()){discard();return;}
            rider.fallDistance=0;
            if(tickCount-lastInput>10){entityData.set(BANK,(byte)0);entityData.set(CLIMB,(byte)0);}
            return;
        }
        previousBank=bank;
        float oldYaw=getYRot();
        boolean local=rider!=null&&isControlledByLocalInstance();
        if(local){
            steps=0;
            float yaw=rider.getYRot();
            setYRot(Mth.rotLerp(.48f,getYRot(),yaw));
            Vec3 v=Flight.step(getDeltaMovement(),yaw,rider.getXRot(),forward,side,lift);
            if(!level().hasChunkAt(blockPosition().offset((int)Math.signum(v.x)*3,0,(int)Math.signum(v.z)*3)))v=Vec3.ZERO;
            if(getY()+v.y>level().getMaxBuildHeight()-2&&v.y>0||getY()+v.y<level().getMinBuildHeight()&&v.y<0)
                v=new Vec3(v.x,0,v.z);
            setDeltaMovement(v);
            move(MoverType.SELF,v);
            setXRot(Mth.lerp(.32f,getXRot(),(float)(-v.y*20)));
        }else if(steps>0){
            float f=1f/steps--;
            setPos(position().lerp(destination,f));
            setYRot(Mth.rotLerp(f,getYRot(),targetYaw));
            setXRot(Mth.lerp(f,getXRot(),targetPitch*.8f+entityData.get(CLIMB)*.2f));
        }
        float turn=Mth.wrapDegrees(getYRot()-oldYaw);
        bank=Mth.lerp(.3f,bank,Mth.clamp((local?side:entityData.get(BANK))*19-turn*.85f,-33,33));
    }
}
```

## src/main/resources/assets/magicbroom/lang/en_us.json
```json
{
  "item.magicbroom.magic_broom": "Starlight Magic Broom",
  "entity.magicbroom.magic_broom": "Starlight Magic Broom",
  "key.magicbroom.descend": "Descend on broom",
  "magicbroom.summon": "Gathering starlight",
  "magicbroom.tip.0": "§bHold right-click for 0.5s in the main hand to ride.",
  "magicbroom.tip.1": "§d4x creative speed. Release movement keys to hover.",
  "magicbroom.tip.2": "§7W / S follow your gaze. A / D strafe.",
  "magicbroom.tip.3": "§7Space ascends. Left Ctrl descends by default. Shift recalls."
}
```

## src/main/resources/assets/magicbroom/lang/zh_cn.json
```json
{
  "item.magicbroom.magic_broom": "星辉魔法扫帚",
  "entity.magicbroom.magic_broom": "星辉魔法扫帚",
  "key.magicbroom.descend": "扫帚下降",
  "magicbroom.summon": "✦ 星辉汇聚 ✦",
  "magicbroom.tip.0": "§b主手长按右键 0.5 秒召唤并骑乘",
  "magicbroom.tip.1": "§d约 4 倍创造飞速 · 松开方向键悬停",
  "magicbroom.tip.2": "§7W / S 沿视线飞行 · A / D 横移",
  "magicbroom.tip.3": "§7空格升 · 左 Ctrl 降（默认）· Shift 收回"
}
```

## src/main/resources/assets/magicbroom/models/item/magic_broom.json
```json
{
  "parent": "minecraft:item/handheld",
  "textures": {
    "layer0": "magicbroom:item/magic_broom_icon"
  }
}
```

## src/main/resources/META-INF/mods.toml
```toml
modLoader="javafml"
loaderVersion="[47,48)"
license="All Rights Reserved"
[[mods]]
modId="magicbroom"
version="1.0.0"
displayName="星辉魔法扫帚 | Magic Broom"
description='''Ride a trail of starlight.'''
[[dependencies.magicbroom]]
modId="forge"
mandatory=true
versionRange="[47.4.10,48)"
ordering="NONE"
side="BOTH"
[[dependencies.magicbroom]]
modId="minecraft"
mandatory=true
versionRange="[1.20.1]"
ordering="NONE"
side="BOTH"
```

## src/main/resources/pack.mcmeta
```mcmeta
{"pack":{"pack_format":15,"description":"Magic Broom"}}
```

## src/test/java/starbroom/FlightTest.java
```java
package starbroom;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public final class FlightTest {
    private static int count;
    private static void check(boolean condition){
        if(!condition)throw new AssertionError("Failed check "+(count+1));
        count++;
    }
    public static void main(String[] args){
        Vec3 v=Vec3.ZERO;
        for(int i=1;i<=5;i++){
            v=Flight.step(v,0,0,1,0,0);
            check(Math.abs(v.z-i*.436)<1e-6);
        }
        for(int i=0;i<4;i++)v=Flight.step(v,0,0,0,0,0);
        check(v.equals(Vec3.ZERO));
        for(int f=-1;f<=1;f++)for(int s=-1;s<=1;s++)for(int l=-1;l<=1;l++){
            for(int pitch=-90;pitch<=90;pitch+=15){
                for(int i=0;i<12;i++){
                    v=Flight.step(v,37,pitch,f,s,l);
                    check(v.length()<=2.180001);
                }
                if(f==0&&s==0)check(Math.abs(v.y-l*1.6)<1e-6);
                if(f!=0&&s==0&&l==0)check(v.distanceTo(Vec3.directionFromRotation(pitch,37).scale(2.18*f))<.001);
                if(f==0&&s!=0&&l==0)check(Math.abs(v.y)<1e-6);
            }
            var message=new C2SBroomInputPacket(321,(byte)f,(byte)s,(byte)l);
            var buf=new FriendlyByteBuf(Unpooled.buffer());
            try{
                message.encode(buf);
                check(message.equals(C2SBroomInputPacket.decode(buf))&&!buf.isReadable());
            } finally {buf.release();}
        }
        System.out.println("Passed "+count+" flight and codec checks.");
    }
}
```

## verify.py
```py
import json,zipfile,io
from pathlib import Path
from PIL import Image
root=Path(__file__).resolve().parent
res=root/'src/main/resources'
with zipfile.ZipFile(root/'build/libs/magicbroom-1.0.0.jar') as z:
    assert z.testzip() is None
    for f in res.rglob('*'):
        if not f.is_file():continue
        path=f.relative_to(res).as_posix()
        data=z.read(path)
        assert data==f.read_bytes(),path
        if f.suffix in ['.json','.mcmeta']:json.loads(data)
        if f.suffix=='.png':
            img=Image.open(io.BytesIO(data))
            n=32 if 'icon' in f.name else 64
            assert img.size==(n,n)
            img.verify()
    for name in z.namelist():
        if not name.endswith('.class'):continue
        code=z.read(name)
        assert int.from_bytes(code[6:8],'big')==61
        assert 'FlightTest' not in name
        if '/client/' not in name:
            for key in [b'net/minecraft/client/',b'net/minecraftforge/client/',b'starbroom/client/',b'org/lwjgl/',b'com/mojang/blaze3d/']:
                assert key not in code,(name,key)
    for f in (root/'src/main/java').rglob('*.java'):
        assert f.relative_to(root/'src/main/java').with_suffix('.class').as_posix() in z.namelist()
    print('PASS: JAR, resources, Java 17 and common-side references.')
```