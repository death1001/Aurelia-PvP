from check import *
import subprocess
for jar in glob.glob('../mods/*.jar'):
 if not re.search('decorative|architec|mcw|handcrafted|suppleme|fantasy|farmers',jar,re.I):continue
 with zipfile.ZipFile(jar) as j:
  a=[n[:-6].replace('/','.') for n in j.namelist() if n.endswith('.class') and '$' not in n and re.search('(Daub|SupportBlock|ClockBlock|BeamBlock|GlobeBlock|RailingBlock|Window|BookStack|Stackable|Shutter|MeadBottle|Trapdoor|Sweetroll|PotionBottle|StoveBlock|ChairBlock|SideTableBlock|DeskBlock|ChandelierBlock|LanternBlock|NightstandBlock|Chair|CabinetBlock|GildedSandstone|Weathervane|WeatherVane|TableBlock|PieBlock|BraceBlock|Bookshelf|DecorationBlock)',n.split('/')[-1])]
  if a:
   p=subprocess.run([r'D:\我的世界\Java\java17\bin\javap.exe','-classpath',jar,'-p','-c',*a],stdout=subprocess.PIPE)
   open(Path(jar).stem+'.txt','wb').write(p.stdout)
   for t in p.stdout.decode(errors='replace').split('Compiled from ')[1:]:
    if ' class ' in t[:350] and 'Entity' not in t[:60] and ('Block' in t[:350]):
     print(t.splitlines()[0],t.split(' extends ')[1].split()[0].split('.')[-1] if ' extends ' in t else '',','.join(re.findall(r'Property (\w+);',t)))
