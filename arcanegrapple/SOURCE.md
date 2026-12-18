# 魔导机械勾爪完整工程
## 工程目录
```text
arcanegrapple/
  build.gradle
  generate_assets.py
  gradle/
    wrapper/
      gradle-wrapper.jar
      gradle-wrapper.properties
  gradle.properties
  gradlew
  gradlew.bat
  README.md
  settings.gradle
  src/
    main/
      java/
        arcane/
          Arcane.java
          C2SGrapplePullPacket.java
          client/
            ClawModel.java
            GrappleClient.java
            HookRenderer.java
            TractionInput.java
          Distribution.java
          GrappleHookEntity.java
          GrappleItem.java
          Grapples.java
          Mechanics.java
          S2CCablePacket.java
      resources/
        assets/
          arcanegrapple/
            lang/
              en_us.json
              zh_cn.json
            models/
              item/
                grapple.json
                grapple_deployed.json
                grapple_deployed_held.json
                grapple_held.json
            textures/
              entity/
                grapple_claw.png
              fx/
                grapple_chain.png
              item/
                grapple_3d.png
                grapple_icon.png
        META-INF/
          mods.toml
        pack.mcmeta
    test/
      java/
        arcane/
          GrappleTest.java
  verify.py
  SOURCE.md
```

## build.gradle
```gradle
plugins { id 'net.minecraftforge.gradle' version '6.0.54' }
version='1.0.1'
group='arcane'
java.toolchain.languageVersion=JavaLanguageVersion.of(17)
minecraft { mappings channel:'official', version:'1.20.1' }
dependencies { minecraft 'net.minecraftforge:forge:1.20.1-47.4.10' }
tasks.withType(JavaCompile).configureEach { options.encoding='UTF-8' }
jar.finalizedBy('reobfJar')
tasks.register('grappleTest',JavaExec) {
    dependsOn testClasses
    classpath=sourceSets.test.runtimeClasspath
    mainClass='arcane.GrappleTest'
}
check.dependsOn grappleTest
```

## generate_assets.py
```py
"""Arcane Grapple procedural resource generator. Python 3 + Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw
from math import sin,cos,pi,exp,hypot
import random,json
random.seed(128)
root=Path(__file__).resolve().parent/'src/main/resources/assets/arcanegrapple'
def file(s):
    p=root/s
    p.parent.mkdir(exist_ok=True,parents=True)
    return p
def write(s,obj):
    file(s).write_text(json.dumps(obj,indent=2,ensure_ascii=False)+'\n',encoding='utf8')
def clamp(x):return max(0,min(255,int(x)))
for kind in ('item/grapple_3d','entity/grapple_claw'):
    im=Image.new('RGB',(64,64))
    for y in range(64):
        for x in range(64):
            row=y//16
            a=y%16
            t=.46+.24*cos(x*.47)+.25*cos(a*.74)+random.uniform(-.09,.09)
            if a in (0,1,13,15) or x%16 in (0,15):t*=.32
            if row==0:color=(17+46*t,23+57*t,37+71*t)
            if row==1:color=(120+145*t,57+142*t,20+84*t)
            if row==2:
                r=hypot(x%16-7.5,a-7.5)
                f=exp(-abs(r-5)*1.3)+exp(-r*.67)
                color=(9+175*f,118+195*f,171+145*f)
            if row==3:color=(57+144*t,78+142*t,92+143*t)
            if row!=2 and x%16 in (2,13) and a in (2,13):color=(245,208,119)
            if kind.startswith('entity') and row==3 and a%5==1:color=(73,233,255)
            im.putpixel((x,y),tuple(map(clamp,color)))
    im.save(file('textures/'+kind+'.png'))
chain=Image.new('RGBA',(64,64))
for y in range(64):
    for x in range(64):
        u=abs(x-31.5)/32
        link=exp(-abs(hypot(u*2.5,(y-31.5)/29)-1)*10)
        k=clamp(246*exp(-u*4)+134*link+57*(1-u)*(1+sin(y*pi/32)))
        chain.putpixel((x,y),(k,k,k,k))
chain.save(file('textures/fx/grapple_chain.png'))
icon=Image.new('RGBA',(32,32))
d=ImageDraw.Draw(icon)
black='#101322'
gold='#d8923c'
ice='#70ffff'
def rail(points,w,c):
    d.line(points,black,w+2)
    d.line(points,c,w)
rail([(7,29),(10,21),(8,19)],5,'#493343')
rail([(6,20),(17,10),(21,10)],8,'#435368')
rail([(3,18),(14,7),(20,6)],2,gold)
rail([(11,23),(23,11)],3,gold)
rail([(14,13),(24,3),(29,3)],2,'#b7cdda')
rail([(19,17),(28,10),(29,5)],2,'#839bb4')
rail([(17,14),(26,6)],2,ice)
d.line([(12,19),(21,10)],ice)
for r,c in [(7,black),(6,'#ffc96a'),(5,'#54404a'),(4,black),(3,'#17bcdc'),(2,'#72ffff'),(1,'#ffffff')]:
    d.ellipse((10-r,19-r,10+r,19+r),fill=c)
for i in range(6):
    a=i*pi/3
    d.point((round(10+5*cos(a)),round(19+5*sin(a))),'#ffeaa6')
d.line((25,4,31,4),ice)
d.line((28,1,28,7),ice)
d.point((28,4),'white')
icon.save(file('textures/item/grapple_icon.png'))

def gun(opened):
    parts=[]
    def box(x,y,z,w,h,l,mat=0,axis='x',angle=0):
        uv=[0,4*mat,4,4*mat+4]
        face={'texture':'#steel','uv':uv}
        if mat==2:face['forge_data']={'block_light':15,'sky_light':15}
        part={'from':[x-w/2,y-h/2,z-l/2],'to':[x+w/2,y+h/2,z+l/2],
              'faces':{k:face for k in ('up','down','east','west','north','south')}}
        if angle:part['rotation']={'origin':[x,y,z],'axis':axis,'angle':angle}
        parts.append(part)
    box(8,6,11,3,8,3,0,'x',-22.5)
    box(8,2.4,12.5,3.4,1,3.6,1)
    box(8,10,8,4.8,4.5,14)
    box(8,12.55,8,2.4,.65,13,1)
    box(8,13,11,1.4,.6,4,2)
    box(8,9.7,1.1,5.8,5.8,1.6,1)
    box(8,9.7,.1,4.9,4.9,1,0)
    box(8,9.7,-.51,3.3,3.3,.3,2)
    box(8,9.7,-.72,1.7,1.7,.25,0)
    for s in (-1,1):
        box(8+s*2.55,10.3,6,.5,1,8,2)
        box(8+s*2.52,11.45,6,.68,.65,9,1)
        for i,(d,r,m) in enumerate([(2.9,5.8,0),(3.5,4.9,1),(4,3.9,0),(4.4,3.1,2),(4.65,1.3,3)]):
            box(8+s*d,9.8,10,.64,r,r,m,'x',45 if i%2==0 else 0)
        for z in (3,5,7):box(8+s*2.49,8.9,z,.45,.85,.66,3,'x',22.5)
        if not opened:
            box(8+s*2.5,9,-1,.95,1.5,4,3)
            box(8+s*1.85,9,-4,.8,1,3,3,'y',22.5*s)
    if not opened:
        box(8,12,-1.4,1.45,1.2,4.2,3)
        box(8,11.3,-4,1,.85,2.8,3,'x',-22.5)
    else:box(8,13,4.5,1.3,.6,5,2)
    display={}
    for hand in ('lefthand','righthand'):
        display['firstperson_'+hand]={'rotation':[0,0,0],'translation':[0,1,-2],'scale':[.65]*3}
        display['thirdperson_'+hand]={'rotation':[90,0,0],'translation':[0,1,-1],'scale':[.76]*3}
    return {'textures':{'steel':'arcanegrapple:item/grapple_3d','particle':'#steel'},'elements':parts,'display':display}
for opened in (False,True):
    name='grapple_deployed' if opened else 'grapple'
    write('models/item/'+name+'_held.json',gun(opened))
    model={'loader':'forge:separate_transforms','textures':{'particle':'arcanegrapple:item/grapple_icon'},
        'base':{'parent':'arcanegrapple:item/'+name+'_held'},
        'perspectives':{k:{'parent':'minecraft:item/generated','textures':{'layer0':'arcanegrapple:item/grapple_icon'}}
                         for k in ('gui','ground','fixed')}}
    if not opened:model['overrides']=[{'predicate':{'arcanegrapple:deployed':1},'model':'arcanegrapple:item/grapple_deployed'}]
    write('models/item/'+name+'.json',model)
for lang,vals in {
 'zh_cn':['魔导机械勾爪','魔导锚头','§b右键发射或收回 · 射程 128 格','§6钉墙后主手左键牵引 · 中途收回保留惯性','§7松钩后免摔 4 秒 · Q 可丢出','[就绪 · 右键发射]','[卷线中]','[飞行 · %sm | 右键收回]','[已锁定 · %sm | 主手左键拉扯 / 右键收回]','[牵引 · %sm | 右键断绳]'],
 'en_us':['Arcane Grapple','Arcane Anchor','§bRight-click to fire or retract · 128 blocks','§6Left-click in main hand to reel in. Cut loose to glide.','§7Fall protection for 4s after release · Q to drop','[Ready | Use to fire]','[Rewinding]','[Extending · %sm | Use to recall]','[Latched · %sm | Attack to pull / Use to recall]','[Pulling · %sm | Use to detach]']}.items():
    keys=['item.arcanegrapple.grapple','entity.arcanegrapple.hook']+['arcanegrapple.'+k for k in ('tip.0','tip.1','tip.2','idle','cooldown','extending','latched','pulling')]
    write('lang/'+lang+'.json',dict(zip(keys,vals)))
print('Arcane Grapple assets generated.')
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
rootProject.name='arcanegrapple'
```

## src/main/java/arcane/Arcane.java
```java
package arcane;

import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraftforge.common.*;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.*;

@Mod(Arcane.ID)
public final class Arcane {
    public static final String ID="arcanegrapple";
    public static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath(ID,path);}
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<GrappleItem> GUN=ITEMS.register("grapple",GrappleItem::new);
    public static final RegistryObject<EntityType<GrappleHookEntity>> HOOK=TYPES.register("hook",
        ()->EntityType.Builder.<GrappleHookEntity>of(GrappleHookEntity::new,MobCategory.MISC)
            .sized(.24f,.24f).clientTrackingRange(160).updateInterval(1).setShouldReceiveVelocityUpdates(true)
            .noSave().noSummon().build(ID+":hook"));
    public static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(id("cable"),()->"1","1"::equals,"1"::equals);
    public static Consumer<S2CCablePacket> receive=p->{throw new IllegalStateException("Client not initialized");};
    public Arcane(FMLJavaModLoadingContext ctx){
        var bus=ctx.getModEventBus();
        ITEMS.register(bus);
        TYPES.register(bus);
        bus.addListener(this::tab);
        ctx.registerConfig(ModConfig.Type.SERVER,Distribution.CONFIG);
        MinecraftForge.EVENT_BUS.register(new Distribution());
        MinecraftForge.EVENT_BUS.register(new Grapples());
        NET.messageBuilder(C2SGrapplePullPacket.class,0,NetworkDirection.PLAY_TO_SERVER)
            .encoder(C2SGrapplePullPacket::encode).decoder(C2SGrapplePullPacket::decode)
            .consumerMainThread((p,c)->Grapples.pull(c.get().getSender(),p.hook())).add();
        NET.messageBuilder(S2CCablePacket.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(S2CCablePacket::encode).decoder(S2CCablePacket::decode)
            .consumerMainThread((p,c)->receive.accept(p)).add();
        NET.messageBuilder(Toggle.class,2,NetworkDirection.PLAY_TO_SERVER)
            .encoder((p,b)->b.writeBoolean(p.offhand())).decoder(b->new Toggle(b.readBoolean()))
            .consumerMainThread((p,c)->Grapples.toggle(c.get().getSender(),p.offhand())).add();
    }
    public record Toggle(boolean offhand){}
    private void tab(BuildCreativeModeTabContentsEvent e){
        if(e.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)e.accept(GUN.get());
    }
}
```

## src/main/java/arcane/C2SGrapplePullPacket.java
```java
package arcane;
import net.minecraft.network.FriendlyByteBuf;
public record C2SGrapplePullPacket(int hook) {
    void encode(FriendlyByteBuf b){b.writeVarInt(hook);}
    static C2SGrapplePullPacket decode(FriendlyByteBuf b){return new C2SGrapplePullPacket(b.readVarInt());}
}
```

## src/main/java/arcane/client/ClawModel.java
```java
package arcane.client;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import arcane.GrappleHookEntity;

public final class ClawModel extends EntityModel<GrappleHookEntity> {
    private final ModelPart root;
    public ClawModel(){
        var mesh=new MeshDefinition();
        var base=mesh.getRoot();
        base.addOrReplaceChild("core",CubeListBuilder.create().texOffs(0,0).addBox(-2,-2,-6,4,4,7)
            .texOffs(0,17).addBox(-2.5f,-2.5f,-5,5,5,1)
            .texOffs(0,32).addBox(-2.2f,-2.2f,-2,4.4f,4.4f,1),PartPose.ZERO);
        for(int i=0;i<3;i++){
            var arm=base.addOrReplaceChild("arm"+i,CubeListBuilder.create().texOffs(0,16)
                .addBox(-1,1,-4,2,4,2),PartPose.rotation(0,0,i*2.094395f));
            arm.addOrReplaceChild("blade",CubeListBuilder.create().texOffs(0,48)
                .addBox(-.72f,-.7f,0,1.44f,1.4f,6),PartPose.offsetAndRotation(0,4.8f,-3,.45f,0,0));
        }
        root=LayerDefinition.create(mesh,64,64).bakeRoot();
    }
    @Override public void setupAnim(GrappleHookEntity hook,float swing,float amount,float age,float yaw,float pitch){
        root.zRot=age*.32f;
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,float r,float g,float b,float a){
        root.render(pose,out,light,overlay,r,g,b,a);
    }
}
```

## src/main/java/arcane/client/GrappleClient.java
```java
package arcane.client;

import arcane.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.joml.Vector3f;
import static org.lwjgl.glfw.GLFW.*;
import static arcane.S2CCablePacket.State.*;

@Mod.EventBusSubscriber(modid=Arcane.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class GrappleClient {
    static final Map<Integer,Cable> cables=new HashMap<>();
    static final class Cable {
        final S2CCablePacket data;
        final Vec3 from;
        final int tick;
        Cable(S2CCablePacket p,Cable old){
            data=p;tick=clock;
            from=old!=null&&old.data.hook()==p.hook()&&p.state()==EXTENDING?old.data.point():p.point();
        }
        Vec3 tip(float partial){return from.lerp(data.point(),Math.min(1,clock-tick+partial));}
    }
    private static final Minecraft mc=Minecraft.getInstance();
    private static Object world;
    private static int clock,lastPull=-10;
    private static boolean held;
    private static final int CABLE_TIMEOUT=45;
    private static final DustParticleOptions dust=new DustParticleOptions(new Vector3f(.07f,.9f,1),.79f);
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(Arcane.HOOK.get(),HookRenderer::new);
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            Arcane.receive=GrappleClient::packet;
            ItemProperties.register(Arcane.GUN.get(),Arcane.id("deployed"),(stack,level,entity,seed)->{
                if(entity==null)return 0;
                var c=cables.get(entity.getId());
                return c!=null&&stack==entity.getItemInHand(c.data.off()?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND)?1:0;
            });
            var b=MinecraftForge.EVENT_BUS;
            b.addListener(EventPriority.HIGHEST,GrappleClient::mousePress);
            b.addListener(EventPriority.HIGHEST,GrappleClient::keyPress);
            b.addListener(EventPriority.HIGHEST,GrappleClient::click);
            b.addListener(EventPriority.HIGHEST,GrappleClient::block);
            b.addListener(EventPriority.HIGHEST,GrappleClient::attack);
            b.addListener(GrappleClient::empty);
            b.addListener(GrappleClient::logout);
            b.addListener(GrappleClient::tick);
            b.addListener(GrappleClient::hud);
            b.addListener(HookRenderer::fallback);
        });
    }
    private static void clearInput(){
        cables.clear();
        held=false;
        lastPull=clock-1;
    }
    private static void reset(){
        if(world!=mc.level){world=mc.level;clearInput();}
    }
    private static void logout(ClientPlayerNetworkEvent.LoggingOut e){
        world=null;
        clearInput();
    }
    private static void packet(S2CCablePacket p){
        reset();
        if(p.state()==IDLE)cables.remove(p.owner());
        else cables.put(p.owner(),new Cable(p,cables.get(p.owner())));
    }
    private static boolean main(){return mc.player!=null&&mc.player.getMainHandItem().is(Arcane.GUN.get());}
    private static Cable pullCable(){
        if(mc.level==null||mc.getConnection()==null||mc.screen!=null||!mc.isWindowActive()
            ||mc.isPaused()||!main()||!mc.player.isAlive()||mc.player.isSpectator())return null;
        reset();
        var c=cables.get(mc.player.getId());
        return c!=null&&clock-c.tick<=CABLE_TIMEOUT&&TractionInput.canPull(c.data.state())?c:null;
    }
    private static void sendPull(Cable c){
        if(c.data.state()!=LATCHED||lastPull==clock)return;
        lastPull=clock;
        Arcane.NET.sendToServer(new C2SGrapplePullPacket(c.data.hook()));
    }
    private static boolean pull(){
        var c=pullCable();
        if(c==null)return false;
        sendPull(c);
        return true;
    }
    // Capture the physical attack bind upstream of vanilla and Epic Fight's click queues.
    // Leave releases alone so native key state always unwinds.
    private static void mousePress(InputEvent.MouseButton.Pre e){
        if(e.getAction()!=GLFW_PRESS||e.getButton()<0||!mc.mouseHandler.isMouseGrabbed())return;
        var key=InputConstants.Type.MOUSE.getOrCreate(e.getButton());
        if(!mc.options.keyAttack.isActiveAndMatches(key))return;
        var c=pullCable();
        if(c==null)return;
        var decision=TractionInput.route(c.data.state(),e.getAction());
        if(decision==TractionInput.Decision.PASS)return;
        e.setCanceled(true);
        if(decision==TractionInput.Decision.PULL)sendPull(c);
    }
    // Forge's keyboard callback follows vanilla's queue but precedes the next tick.
    // Only drain the matched attack and the two Epic Fight mappings that alias it.
    private static void keyPress(InputEvent.Key e){
        if(e.getAction()!=GLFW_PRESS&&e.getAction()!=GLFW_REPEAT)return;
        var key=InputConstants.getKey(e.getKey(),e.getScanCode());
        var attack=mc.options.keyAttack;
        if(!attack.isActiveAndMatches(key))return;
        var c=pullCable();
        if(c==null)return;
        var decision=TractionInput.route(c.data.state(),e.getAction());
        if(decision==TractionInput.Decision.PASS)return;
        for(KeyMapping mapping:mc.options.keyMappings){
            String name=mapping.getName();
            if((mapping==attack||name.equals("key.epicfight.attack")||name.equals("key.epicfight.weapon_innate_skill"))
                &&mapping.isActiveAndMatches(key)){
                while(mapping.consumeClick()){}
                mapping.setDown(false);
            }
        }
        if(decision==TractionInput.Decision.PULL)sendPull(c);
    }
    private static void click(InputEvent.InteractionKeyMappingTriggered e){
        if(mc.player==null||mc.player.isSpectator())return;
        if(e.isAttack()&&pull()){e.setCanceled(true);e.setSwingHand(false);}
        if(e.isUseItem()&&(main()||mc.player.getOffhandItem().is(Arcane.GUN.get()))){
            boolean off=!main();
            if(off&&e.getHand()==InteractionHand.MAIN_HAND)return;
            e.setCanceled(true);
            e.setSwingHand(false);
            if(!held){
                held=true;
                if(!mc.player.getCooldowns().isOnCooldown(Arcane.GUN.get())){
                    Arcane.NET.sendToServer(new Arcane.Toggle(off));
                    mc.player.swing(off?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
                }
            }
        }
    }
    private static void block(PlayerInteractEvent.LeftClickBlock e){
        if(e.getEntity().level().isClientSide&&e.getEntity()==mc.player&&pull())e.setCanceled(true);
    }
    private static void attack(AttackEntityEvent e){
        if(e.getEntity().level().isClientSide&&e.getEntity()==mc.player&&pull())e.setCanceled(true);
    }
    private static void empty(PlayerInteractEvent.LeftClickEmpty e){if(e.getEntity()==mc.player)pull();}
    private static void tick(TickEvent.ClientTickEvent e){
        if(e.phase!=TickEvent.Phase.END||mc.isPaused())return;
        reset();
        clock++;
        if(!mc.options.keyUse.isDown())held=false;
        if(mc.level==null)return;
        cables.values().removeIf(c->clock-c.tick>CABLE_TIMEOUT);
        for(var c:cables.values()){
            if(c.data.state()!=PULLING)continue;
            Entity owner=mc.level.getEntity(c.data.owner());
            if(owner==null)continue;
            for(int i=0;i<4;i++){
                Vec3 v=owner.getEyePosition().lerp(c.data.point(),mc.level.random.nextDouble());
                mc.level.addParticle(dust,v.x,v.y,v.z,0,.04,0);
            }
            Vec3 v=owner.position().add(0,.8,0);
            mc.level.addParticle(ParticleTypes.CLOUD,v.x,v.y,v.z,0,.01,0);
        }
    }
    private static void hud(RenderGuiEvent.Post e){
        if(mc.player==null||mc.options.hideGui)return;
        var c=cables.get(mc.player.getId());
        var g=e.getGuiGraphics();
        Component message;
        if(c!=null)message=Component.translatable("arcanegrapple."+c.data.state().name().toLowerCase(Locale.ROOT),
            Math.round(mc.player.getEyePosition().distanceTo(c.data.point())));
        else if(main())message=Component.translatable(mc.player.getCooldowns().isOnCooldown(Arcane.GUN.get())?
            "arcanegrapple.cooldown":"arcanegrapple.idle");
        else return;
        g.drawCenteredString(mc.font,message,g.guiWidth()/2,g.guiHeight()/2+19,0xff89faff);
    }
}
```

## src/main/java/arcane/client/HookRenderer.java
```java
package arcane.client;

import arcane.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;

public final class HookRenderer extends EntityRenderer<GrappleHookEntity> {
    private static final ResourceLocation CLAW=Arcane.id("textures/entity/grapple_claw.png");
    private static final RenderType CHAIN=RenderType.eyes(Arcane.id("textures/fx/grapple_chain.png"));
    private static final ClawModel model=new ClawModel();
    public HookRenderer(EntityRendererProvider.Context ctx){super(ctx);}
    @Override public ResourceLocation getTextureLocation(GrappleHookEntity h){return CLAW;}
    @Override public boolean shouldRender(GrappleHookEntity h,Frustum f,double x,double y,double z){return true;}
    @Override public void render(GrappleHookEntity h,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var c=GrappleClient.cables.get(h.getEntityData().get(GrappleHookEntity.OWNER));
        if(c!=null&&c.data.hook()==h.getId())draw(c,h,h.getPosition(partial),partial,pose,buffers);
    }
    // Owner tracking can outlive vanilla tracking of the distant anchor chunk.
    static void fallback(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var buffers=mc.renderBuffers().bufferSource();
        boolean any=false;
        for(var c:GrappleClient.cables.values()){
            if(mc.level.getEntity(c.data.hook()) instanceof GrappleHookEntity)continue;
            draw(c,null,e.getCamera().getPosition(),e.getPartialTick(),e.getPoseStack(),buffers);
            any=true;
        }
        if(any){buffers.endBatch(CHAIN);buffers.endBatch(RenderType.entityCutoutNoCull(CLAW));}
    }
    private static void draw(GrappleClient.Cable c,GrappleHookEntity hook,Vec3 origin,float partial,PoseStack pose,MultiBufferSource buffers){
        var mc=Minecraft.getInstance();
        if(mc.level==null||!(mc.level.getEntity(c.data.owner()) instanceof LivingEntity owner))return;
        var camera=mc.gameRenderer.getMainCamera();
        boolean first=owner==mc.player&&mc.options.getCameraType().isFirstPerson();
        int hand=(owner.getMainArm()==HumanoidArm.RIGHT?1:-1)*(c.data.off()?-1:1);
        Vec3 forward=owner.getViewVector(partial);
        Vec3 right=Vec3.directionFromRotation(0,owner.getViewYRot(partial)+90);
        Vec3 start=first?camera.getPosition().add(forward.scale(.66)).add(right.scale(.28*hand))
            .add(right.cross(forward).scale(-.19)):
            owner.getEyePosition(partial).add(right.scale(hand*.36)).add(0,-.38,0).add(forward.scale(.46));
        Vec3 tip=c.tip(partial),d=c.data.direction();
        Vec3 line=tip.subtract(start);
        double length=line.length();
        float age=owner.tickCount+partial;
        if(length>.12){
            Vec3 width=line.cross(camera.getPosition().subtract(start)).normalize();
            if(width.lengthSqr()<.01)width=right;
            var out=buffers.getBuffer(CHAIN);
            float scroll=c.data.state()==S2CCablePacket.State.PULLING?age*.82f:age*.14f;
            Vec3 a=start.subtract(origin),b=tip.subtract(origin);
            ribbon(out,pose,a,b,width.scale(.068),scroll,(float)length,0x18caff);
            ribbon(out,pose,a,b,width.scale(.021),scroll,(float)length,0xffffff);
        }
        pose.pushPose();
        Vec3 at=tip.subtract(origin).subtract(d.scale(.13));
        pose.translate(at.x,at.y,at.z);
        pose.mulPose(Axis.YP.rotation((float)Math.atan2(d.x,d.z)));
        pose.mulPose(Axis.XP.rotation((float)-Math.asin(Math.max(-1,Math.min(1,d.y)))));
        model.setupAnim(hook,0,0,c.data.state()==S2CCablePacket.State.EXTENDING?age:0,0,0);
        model.renderToBuffer(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(CLAW)),15728880,OverlayTexture.NO_OVERLAY,1,1,1,1);
        pose.popPose();
    }
    private static void ribbon(VertexConsumer out,PoseStack p,Vec3 a,Vec3 b,Vec3 w,float scroll,float length,int rgb){
        for(int i=0;i<4;i++){
            Vec3 v=(i<2?a:b).add(i==0||i==3?w.scale(-1):w);
            out.vertex(p.last().pose(),(float)v.x,(float)v.y,(float)v.z)
                .color(rgb>>16,(rgb>>8)&255,rgb&255,255).uv(i==0||i==3?0:1,scroll+(i<2?0:length*2))
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(p.last().normal(),0,1,0).endVertex();
        }
    }
}
```

## src/main/java/arcane/client/TractionInput.java
```java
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
```

## src/main/java/arcane/Distribution.java
```java
package arcane;

import net.minecraft.commands.Commands;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.*;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.*;

public final class Distribution {
    private static final ForgeConfigSpec.Builder B=new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.BooleanValue AUTO=B.define("autoGive",true);
    private static final ForgeConfigSpec.BooleanValue KEEP=B.define("keepOnDeath",true);
    static final ForgeConfigSpec CONFIG=B.build();
    private static final String JOIN="arcanegrapple.joined",SAVED="arcanegrapple.saved",WAIT="arcanegrapple.wait";
    private static CompoundTag data(ServerPlayer p){
        var root=p.getPersistentData();
        if(!root.contains(Player.PERSISTED_NBT_TAG))root.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }
    private static boolean has(ServerPlayer p){
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(inv.getItem(i).is(Arcane.GUN.get()))return true;
        return p.containerMenu.getCarried().is(Arcane.GUN.get());
    }
    private static boolean insert(ServerPlayer p,ItemStack stack){
        int slot=p.getInventory().getFreeSlot();
        if(slot<0)return false;
        p.getInventory().setItem(slot,stack);
        p.inventoryMenu.broadcastChanges();
        return true;
    }
    private static void restore(ServerPlayer p,boolean issue){
        var tag=data(p);
        var list=tag.getList(SAVED,Tag.TAG_COMPOUND);
        while(!list.isEmpty()){
            var item=ItemStack.of(list.getCompound(0));
            if(!item.isEmpty()&&!insert(p,item))return;
            list.remove(0);
        }
        tag.remove(SAVED);
        if(issue||tag.getBoolean(WAIT)){
            if(has(p)||insert(p,new ItemStack(Arcane.GUN.get())))tag.remove(WAIT);
            else tag.putBoolean(WAIT,true);
        }
    }
    @SubscribeEvent public void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("grapple").requires(s->s.hasPermission(2))
            .then(Commands.literal("giveall").executes(c->{
                int n=0,waiting=0;
                for(var p:c.getSource().getServer().getPlayerList().getPlayers()){
                    Grapples.reset(p);
                    restore(p,true);
                    if(has(p))n++;else waiting++;
                }
                String result="勾爪已就绪 "+n+" 人，等待背包空位 "+waiting+" 人";
                c.getSource().sendSuccess(()->Component.literal(result),true);
                return n;
            })));
    }
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var tag=data(p);
            restore(p,AUTO.get()&&!tag.getBoolean(JOIN));
            tag.putBoolean(JOIN,true);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public void death(LivingDeathEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        Grapples.reset(p);
        if(!KEEP.get()||p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)||p.isSpectator())return;
        var inv=p.getInventory();
        var tag=data(p);
        var list=tag.getList(SAVED,Tag.TAG_COMPOUND);
        for(int i=0;i<inv.getContainerSize();i++){
            if(inv.getItem(i).is(Arcane.GUN.get()))list.add(inv.removeItemNoUpdate(i).save(new CompoundTag()));
        }
        if(p.containerMenu.getCarried().is(Arcane.GUN.get())){
            list.add(p.containerMenu.getCarried().save(new CompoundTag()));
            p.containerMenu.setCarried(ItemStack.EMPTY);
        }
        if(!list.isEmpty())tag.put(SAVED,list);
    }
    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p)restore(p,AUTO.get()&&!e.isEndConquered());
    }
    @SubscribeEvent public void retry(TickEvent.PlayerTickEvent e){
        if(e.phase==TickEvent.Phase.END&&e.player instanceof ServerPlayer p&&p.isAlive()&&p.tickCount%10==0){
            var tag=data(p);
            if(tag.contains(SAVED)||tag.getBoolean(WAIT))restore(p,false);
        }
    }
}
```

## src/main/java/arcane/GrappleHookEntity.java
```java
package arcane;

import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.network.NetworkHooks;
import static arcane.Mechanics.*;
import static arcane.S2CCablePacket.State.*;

public final class GrappleHookEntity extends Entity {
    public static final net.minecraft.network.syncher.EntityDataAccessor<Integer> OWNER=net.minecraft.network.syncher.SynchedEntityData.defineId(GrappleHookEntity.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
    S2CCablePacket.State state=EXTENDING;
    Vec3 direction=Vec3.ZERO,previous;
    boolean off;
    private double travelled;
    private BlockPos block;
    private int stuck,away,pullTicks;
    public GrappleHookEntity(EntityType<? extends GrappleHookEntity> type,Level level){
        super(type,level);
        setNoGravity(true);
        noPhysics=true;
    }
    @Override protected void defineSynchedData(){entityData.define(OWNER,-1);}
    @Override protected void addAdditionalSaveData(CompoundTag t){t.putDouble("travelled",travelled);}
    @Override protected void readAdditionalSaveData(CompoundTag t){travelled=t.getDouble("travelled");}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return true;}
    private BlockHitResult trace(ServerPlayer p,Vec3 a,Vec3 b){
        return level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    }
    boolean advance(ServerPlayer p){
        Vec3 eye=p.getEyePosition();
        if(eye.distanceToSqr(position())>MAX_ROPE*MAX_ROPE)return false;
        boolean main=p.getMainHandItem().is(Arcane.GUN.get()),other=p.getOffhandItem().is(Arcane.GUN.get());
        boolean oldOff=off;
        if(main||other){away=0;off=!main||off&&other;}
        else if(state!=PULLING&&++away>10)return false;
        if(state==EXTENDING){
            double step=Mechanics.step(travelled);
            Vec3 next=position().add(direction.scale(step));
            if(eye.distanceToSqr(next)>MAX_ROPE*MAX_ROPE)return false;
            var hit=trace(p,position(),next);
            travelled+=step;
            if(hit.getType()==HitResult.Type.BLOCK){
                block=hit.getBlockPos();
                setPos(hit.getLocation());
                state=LATCHED;
                playSound(SoundEvents.ANVIL_LAND,.32f,1.8f);
                playSound(SoundEvents.AMETHYST_BLOCK_HIT,.9f,1.55f);
                Vec3 v=position().subtract(direction.scale(.13));
                p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK,v.x,v.y,v.z,18,.13,.13,.13,.19);
                p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.CHAIN_HIT,SoundSource.PLAYERS,.55f,1.4f);
            }else{
                setPos(next);
                if(travelled>=RANGE)return false;
            }
            Grapples.sync(p,this,state);
            return true;
        }
        if(!level().hasChunkAt(block))return false;
        var check=trace(p,position().subtract(direction.scale(.04)),position().add(direction.scale(.04)));
        if(check.getType()!=HitResult.Type.BLOCK||!check.getBlockPos().equals(block))return false;
        if(oldOff!=off||p.tickCount%20==0)Grapples.sync(p,this,state);
        if(state!=PULLING)return true;
        Vec3 delta=position().subtract(p.position().add(0,p.getBbHeight()*.55,0));
        p.fallDistance=0;
        if(delta.length()<RELEASE){
            p.setDeltaMovement(p.getDeltaMovement().add(0,.42,0));
            p.hurtMarked=true;
            return false;
        }
        if(previous!=null&&previous.distanceToSqr(p.position())<.008)stuck++;else stuck=0;
        previous=p.position();
        if(stuck>=8||++pullTicks>160)return false;
        p.setDeltaMovement(Mechanics.pull(p.getDeltaMovement(),delta));
        p.hurtMarked=true;
        if(pullTicks%7==1){
            p.level().playSound(null,p.blockPosition(),SoundEvents.CHAIN_STEP,SoundSource.PLAYERS,.48f,1.72f);
            p.level().playSound(null,p.blockPosition(),SoundEvents.PHANTOM_FLAP,SoundSource.PLAYERS,.35f,1.45f);
        }
        return true;
    }
}
```

## src/main/java/arcane/GrappleItem.java
```java
package arcane;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;

public final class GrappleItem extends Item {
    GrappleItem(){super(new Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        if(p instanceof ServerPlayer sp)Grapples.toggle(sp,hand==InteractionHand.OFF_HAND);
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand),level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flag){
        for(int i=0;i<3;i++)lines.add(Component.translatable("arcanegrapple.tip."+i));
    }
}
```

## src/main/java/arcane/Grapples.java
```java
package arcane;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.network.PacketDistributor;
import static arcane.S2CCablePacket.State.*;
import static arcane.Mechanics.*;

public final class Grapples {
    private static final Map<UUID,GrappleHookEntity> hooks=new HashMap<>();
    private static final String SAFE="arcanegrapple.safe";
    static void sync(ServerPlayer p,GrappleHookEntity h,S2CCablePacket.State state){
        Arcane.NET.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->p),
            new S2CCablePacket(p.getId(),h.getId(),state,h.position(),h.direction,h.off));
    }
    static void toggle(ServerPlayer p,boolean off){
        if(p==null||!p.isAlive()||p.isSpectator()||!p.getItemInHand(off?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND)
            .is(Arcane.GUN.get()))return;
        if(hooks.containsKey(p.getUUID())){release(p);return;}
        if(p.getCooldowns().isOnCooldown(Arcane.GUN.get()))return;
        var h=new GrappleHookEntity(Arcane.HOOK.get(),p.level());
        h.setPos(p.getEyePosition());
        h.direction=p.getLookAngle().normalize();
        h.off=off;
        h.getEntityData().set(GrappleHookEntity.OWNER,p.getId());
        if(!p.level().addFreshEntity(h))return;
        hooks.put(p.getUUID(),h);
        sync(p,h,EXTENDING);
        sound(p,SoundEvents.CROSSBOW_SHOOT,1.54f);
        sound(p,SoundEvents.TRIDENT_THROW,1.86f);
    }
    private static void sound(ServerPlayer p,SoundEvent sound,float pitch){
        p.level().playSound(null,p.blockPosition(),sound,SoundSource.PLAYERS,.72f,pitch);
    }
    static void pull(ServerPlayer p,int id){
        if(p==null||!p.isAlive()||p.isSpectator()||!p.getMainHandItem().is(Arcane.GUN.get()))return;
        var h=hooks.get(p.getUUID());
        if(h==null||h.getId()!=id||h.state!=LATCHED||h.isRemoved()||h.level()!=p.level())return;
        h.state=PULLING;
        p.fallDistance=0;
        sync(p,h,PULLING);
        sound(p,SoundEvents.FISHING_BOBBER_RETRIEVE,1.7f);
    }
    private static void release(ServerPlayer p){
        var h=hooks.remove(p.getUUID());
        if(h==null)return;
        sync(p,h,IDLE);
        h.discard();
        p.getCooldowns().addCooldown(Arcane.GUN.get(),h.state==PULLING?LONG_CD:SHORT_CD);
        p.getPersistentData().putLong(SAFE,p.level().getGameTime()+GRACE);
        p.fallDistance=0;
        sound(p,SoundEvents.CHAIN_BREAK,1.68f);
    }
    static void reset(ServerPlayer p){
        release(p);
        p.getCooldowns().removeCooldown(Arcane.GUN.get());
    }
    private static boolean safe(ServerPlayer p){
        var h=hooks.get(p.getUUID());
        return h!=null&&h.state==PULLING||p.getPersistentData().getLong(SAFE)>p.level().getGameTime();
    }
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var h=hooks.get(p.getUUID());
        if(h!=null&&(!p.isAlive()||p.isSpectator()||h.isRemoved()||h.level()!=p.level()||!h.advance(p)))release(p);
        if(safe(p))p.fallDistance=0;
    }
    @SubscribeEvent public void fall(LivingFallEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&safe(p)){p.fallDistance=0;e.setCanceled(true);}
    }
    private boolean intercept(net.minecraft.world.entity.player.Player p){
        var h=hooks.get(p.getUUID());
        return h!=null&&h.state!=EXTENDING&&p.getMainHandItem().is(Arcane.GUN.get());
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void block(PlayerInteractEvent.LeftClickBlock e){
        if(e.getEntity() instanceof ServerPlayer p&&intercept(p))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public void attack(AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&intercept(p)){
            e.setCanceled(true);
            pull(p,hooks.get(p.getUUID()).getId());
        }
    }
    @SubscribeEvent public void track(PlayerEvent.StartTracking e){
        if(e.getTarget() instanceof ServerPlayer p&&e.getEntity() instanceof ServerPlayer viewer){
            var h=hooks.get(p.getUUID());
            if(h!=null)Arcane.NET.send(PacketDistributor.PLAYER.with(()->viewer),
                new S2CCablePacket(p.getId(),h.getId(),h.state,h.position(),h.direction,h.off));
        }
    }
    @SubscribeEvent public void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p)release(p);
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p)release(p);
    }
    @SubscribeEvent public void stop(ServerStoppedEvent e){hooks.clear();}
}
```

## src/main/java/arcane/Mechanics.java
```java
package arcane;
import net.minecraft.world.phys.Vec3;
public final class Mechanics {
    public static final double RANGE=128, STEP=10, MAX_ROPE=140, SPEED=2.5, RELEASE=2.3;
    public static final int SHORT_CD=6, LONG_CD=30, GRACE=80;
    private Mechanics(){}
    public static double step(double travelled){return Math.min(STEP,Math.max(0,RANGE-travelled));}
    public static Vec3 pull(Vec3 velocity,Vec3 delta){
        double speed=Math.min(SPEED,.52+delta.length()*.39);
        Vec3 desired=delta.normalize().scale(speed).add(0,delta.y>-.8?.115:0,0);
        Vec3 v=velocity.lerp(desired,.42);
        return v.length()>SPEED?v.normalize().scale(SPEED):v;
    }
}
```

## src/main/java/arcane/S2CCablePacket.java
```java
package arcane;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public record S2CCablePacket(int owner,int hook,State state,Vec3 point,Vec3 direction,boolean off) {
    public enum State {IDLE,EXTENDING,LATCHED,PULLING}
    void encode(FriendlyByteBuf b){
        b.writeVarInt(owner).writeVarInt(hook);
        b.writeEnum(state);
        b.writeDouble(point.x).writeDouble(point.y).writeDouble(point.z)
            .writeFloat((float)direction.x).writeFloat((float)direction.y).writeFloat((float)direction.z).writeBoolean(off);
    }
    static S2CCablePacket decode(FriendlyByteBuf b){
        return new S2CCablePacket(b.readVarInt(),b.readVarInt(),b.readEnum(State.class),
            new Vec3(b.readDouble(),b.readDouble(),b.readDouble()),new Vec3(b.readFloat(),b.readFloat(),b.readFloat()),b.readBoolean());
    }
}
```

## src/main/resources/assets/arcanegrapple/lang/en_us.json
```json
{
  "item.arcanegrapple.grapple": "Arcane Grapple",
  "entity.arcanegrapple.hook": "Arcane Anchor",
  "arcanegrapple.tip.0": "§bRight-click to fire or retract · 128 blocks",
  "arcanegrapple.tip.1": "§6Left-click in main hand to reel in. Cut loose to glide.",
  "arcanegrapple.tip.2": "§7Fall protection for 4s after release · Q to drop",
  "arcanegrapple.idle": "[Ready | Use to fire]",
  "arcanegrapple.cooldown": "[Rewinding]",
  "arcanegrapple.extending": "[Extending · %sm | Use to recall]",
  "arcanegrapple.latched": "[Latched · %sm | Attack to pull / Use to recall]",
  "arcanegrapple.pulling": "[Pulling · %sm | Use to detach]"
}
```

## src/main/resources/assets/arcanegrapple/lang/zh_cn.json
```json
{
  "item.arcanegrapple.grapple": "魔导机械勾爪",
  "entity.arcanegrapple.hook": "魔导锚头",
  "arcanegrapple.tip.0": "§b右键发射或收回 · 射程 128 格",
  "arcanegrapple.tip.1": "§6钉墙后主手左键牵引 · 中途收回保留惯性",
  "arcanegrapple.tip.2": "§7松钩后免摔 4 秒 · Q 可丢出",
  "arcanegrapple.idle": "[就绪 · 右键发射]",
  "arcanegrapple.cooldown": "[卷线中]",
  "arcanegrapple.extending": "[飞行 · %sm | 右键收回]",
  "arcanegrapple.latched": "[已锁定 · %sm | 主手左键拉扯 / 右键收回]",
  "arcanegrapple.pulling": "[牵引 · %sm | 右键断绳]"
}
```

## src/main/resources/assets/arcanegrapple/models/item/grapple.json
```json
{
  "loader": "forge:separate_transforms",
  "textures": {
    "particle": "arcanegrapple:item/grapple_icon"
  },
  "base": {
    "parent": "arcanegrapple:item/grapple_held"
  },
  "perspectives": {
    "gui": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "arcanegrapple:item/grapple_icon"
      }
    },
    "ground": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "arcanegrapple:item/grapple_icon"
      }
    },
    "fixed": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "arcanegrapple:item/grapple_icon"
      }
    }
  },
  "overrides": [
    {
      "predicate": {
        "arcanegrapple:deployed": 1
      },
      "model": "arcanegrapple:item/grapple_deployed"
    }
  ]
}
```

## src/main/resources/assets/arcanegrapple/models/item/grapple_deployed.json
```json
{
  "loader": "forge:separate_transforms",
  "textures": {
    "particle": "arcanegrapple:item/grapple_icon"
  },
  "base": {
    "parent": "arcanegrapple:item/grapple_deployed_held"
  },
  "perspectives": {
    "gui": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "arcanegrapple:item/grapple_icon"
      }
    },
    "ground": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "arcanegrapple:item/grapple_icon"
      }
    },
    "fixed": {
      "parent": "minecraft:item/generated",
      "textures": {
        "layer0": "arcanegrapple:item/grapple_icon"
      }
    }
  }
}
```

## src/main/resources/assets/arcanegrapple/models/item/grapple_deployed_held.json
```json
{
  "textures": {
    "steel": "arcanegrapple:item/grapple_3d",
    "particle": "#steel"
  },
  "elements": [
    {
      "from": [
        6.5,
        2.0,
        9.5
      ],
      "to": [
        9.5,
        10.0,
        12.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          8,
          6,
          11
        ],
        "axis": "x",
        "angle": -22.5
      }
    },
    {
      "from": [
        6.3,
        1.9,
        10.7
      ],
      "to": [
        9.7,
        2.9,
        14.3
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        5.6,
        7.75,
        1.0
      ],
      "to": [
        10.4,
        12.25,
        15.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      }
    },
    {
      "from": [
        6.8,
        12.225000000000001,
        1.5
      ],
      "to": [
        9.2,
        12.875,
        14.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        7.3,
        12.7,
        9.0
      ],
      "to": [
        8.7,
        13.3,
        13.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        5.1,
        6.799999999999999,
        0.30000000000000004
      ],
      "to": [
        10.9,
        12.6,
        1.9000000000000001
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        5.55,
        7.249999999999999,
        -0.4
      ],
      "to": [
        10.45,
        12.149999999999999,
        0.6
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      }
    },
    {
      "from": [
        6.35,
        8.049999999999999,
        -0.66
      ],
      "to": [
        9.65,
        11.35,
        -0.36
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        7.15,
        8.85,
        -0.845
      ],
      "to": [
        8.85,
        10.549999999999999,
        -0.595
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      }
    },
    {
      "from": [
        5.2,
        9.8,
        2.0
      ],
      "to": [
        5.7,
        10.8,
        10.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        5.140000000000001,
        11.125,
        1.5
      ],
      "to": [
        5.82,
        11.774999999999999,
        10.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        4.779999999999999,
        6.9,
        7.1
      ],
      "to": [
        5.42,
        12.700000000000001,
        12.9
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          5.1,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        4.18,
        7.3500000000000005,
        7.55
      ],
      "to": [
        4.82,
        12.25,
        12.45
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        3.68,
        7.8500000000000005,
        8.05
      ],
      "to": [
        4.32,
        11.75,
        11.95
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          4,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        3.28,
        8.25,
        8.45
      ],
      "to": [
        3.9199999999999995,
        11.350000000000001,
        11.55
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        3.03,
        9.15,
        9.35
      ],
      "to": [
        3.6699999999999995,
        10.450000000000001,
        10.65
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          3.3499999999999996,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        5.285,
        8.475,
        2.67
      ],
      "to": [
        5.734999999999999,
        9.325000000000001,
        3.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          5.51,
          8.9,
          3
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        5.285,
        8.475,
        4.67
      ],
      "to": [
        5.734999999999999,
        9.325000000000001,
        5.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          5.51,
          8.9,
          5
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        5.285,
        8.475,
        6.67
      ],
      "to": [
        5.734999999999999,
        9.325000000000001,
        7.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          5.51,
          8.9,
          7
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        10.3,
        9.8,
        2.0
      ],
      "to": [
        10.8,
        10.8,
        10.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        10.18,
        11.125,
        1.5
      ],
      "to": [
        10.86,
        11.774999999999999,
        10.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        10.58,
        6.9,
        7.1
      ],
      "to": [
        11.22,
        12.700000000000001,
        12.9
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          10.9,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        11.18,
        7.3500000000000005,
        7.55
      ],
      "to": [
        11.82,
        12.25,
        12.45
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        11.68,
        7.8500000000000005,
        8.05
      ],
      "to": [
        12.32,
        11.75,
        11.95
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          12,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        12.08,
        8.25,
        8.45
      ],
      "to": [
        12.72,
        11.350000000000001,
        11.55
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        12.33,
        9.15,
        9.35
      ],
      "to": [
        12.97,
        10.450000000000001,
        10.65
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          12.65,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        10.265,
        8.475,
        2.67
      ],
      "to": [
        10.715,
        9.325000000000001,
        3.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          10.49,
          8.9,
          3
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        10.265,
        8.475,
        4.67
      ],
      "to": [
        10.715,
        9.325000000000001,
        5.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          10.49,
          8.9,
          5
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        10.265,
        8.475,
        6.67
      ],
      "to": [
        10.715,
        9.325000000000001,
        7.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          10.49,
          8.9,
          7
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.35,
        12.7,
        2.0
      ],
      "to": [
        8.65,
        13.3,
        7.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    }
  ],
  "display": {
    "firstperson_lefthand": {
      "rotation": [
        0,
        0,
        0
      ],
      "translation": [
        0,
        1,
        -2
      ],
      "scale": [
        0.65,
        0.65,
        0.65
      ]
    },
    "thirdperson_lefthand": {
      "rotation": [
        90,
        0,
        0
      ],
      "translation": [
        0,
        1,
        -1
      ],
      "scale": [
        0.76,
        0.76,
        0.76
      ]
    },
    "firstperson_righthand": {
      "rotation": [
        0,
        0,
        0
      ],
      "translation": [
        0,
        1,
        -2
      ],
      "scale": [
        0.65,
        0.65,
        0.65
      ]
    },
    "thirdperson_righthand": {
      "rotation": [
        90,
        0,
        0
      ],
      "translation": [
        0,
        1,
        -1
      ],
      "scale": [
        0.76,
        0.76,
        0.76
      ]
    }
  }
}
```

## src/main/resources/assets/arcanegrapple/models/item/grapple_held.json
```json
{
  "textures": {
    "steel": "arcanegrapple:item/grapple_3d",
    "particle": "#steel"
  },
  "elements": [
    {
      "from": [
        6.5,
        2.0,
        9.5
      ],
      "to": [
        9.5,
        10.0,
        12.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          8,
          6,
          11
        ],
        "axis": "x",
        "angle": -22.5
      }
    },
    {
      "from": [
        6.3,
        1.9,
        10.7
      ],
      "to": [
        9.7,
        2.9,
        14.3
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        5.6,
        7.75,
        1.0
      ],
      "to": [
        10.4,
        12.25,
        15.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      }
    },
    {
      "from": [
        6.8,
        12.225000000000001,
        1.5
      ],
      "to": [
        9.2,
        12.875,
        14.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        7.3,
        12.7,
        9.0
      ],
      "to": [
        8.7,
        13.3,
        13.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        5.1,
        6.799999999999999,
        0.30000000000000004
      ],
      "to": [
        10.9,
        12.6,
        1.9000000000000001
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        5.55,
        7.249999999999999,
        -0.4
      ],
      "to": [
        10.45,
        12.149999999999999,
        0.6
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      }
    },
    {
      "from": [
        6.35,
        8.049999999999999,
        -0.66
      ],
      "to": [
        9.65,
        11.35,
        -0.36
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        7.15,
        8.85,
        -0.845
      ],
      "to": [
        8.85,
        10.549999999999999,
        -0.595
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      }
    },
    {
      "from": [
        5.2,
        9.8,
        2.0
      ],
      "to": [
        5.7,
        10.8,
        10.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        5.140000000000001,
        11.125,
        1.5
      ],
      "to": [
        5.82,
        11.774999999999999,
        10.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        4.779999999999999,
        6.9,
        7.1
      ],
      "to": [
        5.42,
        12.700000000000001,
        12.9
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          5.1,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        4.18,
        7.3500000000000005,
        7.55
      ],
      "to": [
        4.82,
        12.25,
        12.45
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        3.68,
        7.8500000000000005,
        8.05
      ],
      "to": [
        4.32,
        11.75,
        11.95
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          4,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        3.28,
        8.25,
        8.45
      ],
      "to": [
        3.9199999999999995,
        11.350000000000001,
        11.55
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        3.03,
        9.15,
        9.35
      ],
      "to": [
        3.6699999999999995,
        10.450000000000001,
        10.65
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          3.3499999999999996,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        5.285,
        8.475,
        2.67
      ],
      "to": [
        5.734999999999999,
        9.325000000000001,
        3.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          5.51,
          8.9,
          3
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        5.285,
        8.475,
        4.67
      ],
      "to": [
        5.734999999999999,
        9.325000000000001,
        5.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          5.51,
          8.9,
          5
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        5.285,
        8.475,
        6.67
      ],
      "to": [
        5.734999999999999,
        9.325000000000001,
        7.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          5.51,
          8.9,
          7
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        5.025,
        8.25,
        -3.0
      ],
      "to": [
        5.975,
        9.75,
        1.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      }
    },
    {
      "from": [
        5.75,
        8.5,
        -5.5
      ],
      "to": [
        6.550000000000001,
        9.5,
        -2.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          6.15,
          9,
          -4
        ],
        "axis": "y",
        "angle": -22.5
      }
    },
    {
      "from": [
        10.3,
        9.8,
        2.0
      ],
      "to": [
        10.8,
        10.8,
        10.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        10.18,
        11.125,
        1.5
      ],
      "to": [
        10.86,
        11.774999999999999,
        10.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        10.58,
        6.9,
        7.1
      ],
      "to": [
        11.22,
        12.700000000000001,
        12.9
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          10.9,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        11.18,
        7.3500000000000005,
        7.55
      ],
      "to": [
        11.82,
        12.25,
        12.45
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            4,
            4,
            8
          ]
        }
      }
    },
    {
      "from": [
        11.68,
        7.8500000000000005,
        8.05
      ],
      "to": [
        12.32,
        11.75,
        11.95
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            0,
            4,
            4
          ]
        }
      },
      "rotation": {
        "origin": [
          12,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        12.08,
        8.25,
        8.45
      ],
      "to": [
        12.72,
        11.350000000000001,
        11.55
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            8,
            4,
            12
          ],
          "forge_data": {
            "block_light": 15,
            "sky_light": 15
          }
        }
      }
    },
    {
      "from": [
        12.33,
        9.15,
        9.35
      ],
      "to": [
        12.97,
        10.450000000000001,
        10.65
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          12.65,
          9.8,
          10
        ],
        "axis": "x",
        "angle": 45
      }
    },
    {
      "from": [
        10.265,
        8.475,
        2.67
      ],
      "to": [
        10.715,
        9.325000000000001,
        3.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          10.49,
          8.9,
          3
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        10.265,
        8.475,
        4.67
      ],
      "to": [
        10.715,
        9.325000000000001,
        5.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          10.49,
          8.9,
          5
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        10.265,
        8.475,
        6.67
      ],
      "to": [
        10.715,
        9.325000000000001,
        7.33
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          10.49,
          8.9,
          7
        ],
        "axis": "x",
        "angle": 22.5
      }
    },
    {
      "from": [
        10.025,
        8.25,
        -3.0
      ],
      "to": [
        10.975,
        9.75,
        1.0
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      }
    },
    {
      "from": [
        9.45,
        8.5,
        -5.5
      ],
      "to": [
        10.25,
        9.5,
        -2.5
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          9.85,
          9,
          -4
        ],
        "axis": "y",
        "angle": 22.5
      }
    },
    {
      "from": [
        7.275,
        11.4,
        -3.5
      ],
      "to": [
        8.725,
        12.6,
        0.7000000000000002
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      }
    },
    {
      "from": [
        7.5,
        10.875,
        -5.4
      ],
      "to": [
        8.5,
        11.725000000000001,
        -2.6
      ],
      "faces": {
        "up": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "down": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "east": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "west": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "north": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        },
        "south": {
          "texture": "#steel",
          "uv": [
            0,
            12,
            4,
            16
          ]
        }
      },
      "rotation": {
        "origin": [
          8,
          11.3,
          -4
        ],
        "axis": "x",
        "angle": -22.5
      }
    }
  ],
  "display": {
    "firstperson_lefthand": {
      "rotation": [
        0,
        0,
        0
      ],
      "translation": [
        0,
        1,
        -2
      ],
      "scale": [
        0.65,
        0.65,
        0.65
      ]
    },
    "thirdperson_lefthand": {
      "rotation": [
        90,
        0,
        0
      ],
      "translation": [
        0,
        1,
        -1
      ],
      "scale": [
        0.76,
        0.76,
        0.76
      ]
    },
    "firstperson_righthand": {
      "rotation": [
        0,
        0,
        0
      ],
      "translation": [
        0,
        1,
        -2
      ],
      "scale": [
        0.65,
        0.65,
        0.65
      ]
    },
    "thirdperson_righthand": {
      "rotation": [
        90,
        0,
        0
      ],
      "translation": [
        0,
        1,
        -1
      ],
      "scale": [
        0.76,
        0.76,
        0.76
      ]
    }
  }
}
```

## src/main/resources/META-INF/mods.toml
```toml
modLoader="javafml"
loaderVersion="[47,48)"
license="All Rights Reserved"
[[mods]]
modId="arcanegrapple"
version="1.0.1"
displayName="魔导机械勾爪 | Arcane Grapple"
description='''A retractable arcane winch for aerial combat.'''
[[dependencies.arcanegrapple]]
modId="forge"
mandatory=true
versionRange="[47.4.10,48)"
ordering="NONE"
side="BOTH"
[[dependencies.arcanegrapple]]
modId="minecraft"
mandatory=true
versionRange="[1.20.1]"
ordering="NONE"
side="BOTH"
```

## src/main/resources/pack.mcmeta
```mcmeta
{"pack":{"pack_format":15,"description":"Arcane Grapple"}}
```

## src/test/java/arcane/GrappleTest.java
```java
package arcane;

import arcane.client.TractionInput;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.*;
import static arcane.Mechanics.*;
import static arcane.S2CCablePacket.State.*;
import static arcane.client.TractionInput.Decision.*;
import static org.lwjgl.glfw.GLFW.*;

public final class GrappleTest {
    private static int count;
    private static void check(boolean result){
        if(!result)throw new AssertionError("check "+(count+1));
        count++;
    }
    public static void main(String[] args){
        double travelled=0;
        int ticks=0;
        while(travelled<RANGE&&ticks<20){
            double step=step(travelled);
            check(step<=10&&step>0);
            travelled+=step;
            ticks++;
        }
        check(ticks==13&&travelled==128&&step(128)==0);
        for(int y=-90;y<=90;y+=10){
            Vec3 axis=Vec3.directionFromRotation(y,37).normalize();
            Vec3 v=Vec3.ZERO,pos=Vec3.ZERO,end=axis.scale(128);
            for(int n=0;n<100&&end.distanceTo(pos)>=RELEASE;n++){
                v=pull(v,end.subtract(pos));
                check(v.length()<=2.500001);
                pos=pos.add(v);
            }
            check(end.distanceTo(pos)<2.3);
        }
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            for(var state:S2CCablePacket.State.values()){
                var frame=new S2CCablePacket(10,255,state,new Vec3(1.25,89,-32),new Vec3(0,0,-1),true);
                frame.encode(buf);
                check(frame.equals(S2CCablePacket.decode(buf))&&!buf.isReadable());
            }
            var msg=new C2SGrapplePullPacket(2026);
            msg.encode(buf);
            check(msg.equals(C2SGrapplePullPacket.decode(buf))&&!buf.isReadable());
        }finally{buf.release();}
        check(TractionInput.route(null,GLFW_PRESS)==PASS);
        check(TractionInput.route(IDLE,GLFW_PRESS)==PASS);
        check(TractionInput.route(EXTENDING,GLFW_PRESS)==PASS);
        check(TractionInput.route(EXTENDING,GLFW_REPEAT)==PASS);
        check(TractionInput.route(LATCHED,GLFW_PRESS)==PULL);
        check(TractionInput.route(LATCHED,GLFW_REPEAT)==SUPPRESS);
        check(TractionInput.route(LATCHED,GLFW_RELEASE)==PASS);
        check(TractionInput.route(PULLING,GLFW_PRESS)==SUPPRESS);
        check(TractionInput.route(PULLING,GLFW_REPEAT)==SUPPRESS);
        check(TractionInput.route(PULLING,GLFW_RELEASE)==PASS);
        System.out.println("Passed "+count+" range, pull, packet and attack input checks.");
    }
}
```

## verify.py
```py
from pathlib import Path
from PIL import Image
from io import BytesIO
import zipfile,json
base=Path(__file__).resolve().parent
res=base/'src/main/resources'
with zipfile.ZipFile(base/'build/libs/arcanegrapple-1.0.1.jar') as z:
    assert z.testzip() is None
    for p in res.rglob('*'):
        if not p.is_file():continue
        b=z.read(p.relative_to(res).as_posix())
        assert b==p.read_bytes(),p
        if p.suffix in ['.json','.mcmeta']:json.loads(b)
        if p.suffix=='.png':
            im=Image.open(BytesIO(b))
            n=32 if p.stem=='grapple_icon' else 64
            assert im.size==(n,n)
            im.verify()
    for f in z.namelist():
        if not f.endswith('.class'):continue
        b=z.read(f)
        assert int.from_bytes(b[6:8],'big')==61
        if '/client/' not in f:
            for bad in (b'net/minecraft/client/',b'net/minecraftforge/client/',b'arcane/client/',b'com/mojang/blaze3d/'):
                assert bad not in b,(f,bad)
    for f in (base/'src/main/java').rglob('*.java'):
        assert f.relative_to(base/'src/main/java').with_suffix('.class').as_posix() in z.namelist()
    root='assets/arcanegrapple/'
    for name in ('grapple','grapple_deployed'):
        item=json.loads(z.read(root+'models/item/'+name+'.json'))
        assert item['loader']=='forge:separate_transforms'
        model=json.loads(z.read(root+'models/'+item['base']['parent'].split(':')[1]+'.json'))
        assert root+'textures/'+model['textures']['steel'].split(':')[1]+'.png' in z.namelist()
        for part in model['elements']:
            assert all(-16<=a<b<=32 for a,b in zip(part['from'],part['to']))
    assert set(json.loads(z.read(root+'lang/en_us.json')))==set(json.loads(z.read(root+'lang/zh_cn.json')))
    print('PASS: archive, Java 17, side isolation, image dimensions, model links, locale keys.')
```