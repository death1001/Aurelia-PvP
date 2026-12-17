from scan import *
import subprocess
for jar in glob.glob('../mods/*.jar'):
 if not re.search('decorative|architec|mcw|handcrafted|suppleme|fantasy|farmers',jar,re.I):continue
 with zipfile.ZipFile(jar) as j:
  a=[n[:-6].replace('/','.') for n in j.namelist() if n.endswith('.class') and '$' not in n and re.search('^(NoticeBoardBlock|SackBlock|PalisadeBlock|ChandelierBlock|TrophyBlock|CookingPotBlock|CuttingBoardBlock|CouchBlock|GothicWindow|WindowBarred|Counter|SignPostBlock|RopeBlock|ChairBlock|NoticeBoardBlockTile|SackBlockTile|CandelabraBlock|ClockBlock|StackedBlock|CageLanternBlock|SackBlockEntity|SupportBlock|GlobeBlock|FrameBraceBlock|Gothic|RegUtils|ModRegistry|ModBlockEntityTypes)[.]',n.split('/')[-1])]
  if not a:continue
  s=subprocess.run([r'D:\我的世界\Java\java17\bin\javap.exe','-classpath',jar,'-p','-c',*a],stdout=subprocess.PIPE).stdout.decode(errors='replace')
  for t in s.split('Compiled from ')[1:]:
   print(t.splitlines()[0],t.split(' extends ')[1].split()[0].split('.')[-1] if ' extends ' in t else '',','.join(set(re.findall(r'Field (\w+):Lnet/minecraft/world/level/block/state/properties/',t))))
   Path(Path(jar).stem[:5]+t.splitlines()[0].strip('"')+'.txt').write_text(t)

