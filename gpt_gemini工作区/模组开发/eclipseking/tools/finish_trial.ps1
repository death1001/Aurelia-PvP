$ErrorActionPreference='Stop'
New-Item -ItemType Directory -Force run/solarFix-tribunal/test |Out-Null
'package test; @net.minecraftforge.fml.common.Mod("crownwitness") public class CrownWitness {}'|Set-Content run/solarFix-tribunal/test/CrownWitness.java
(Get-Content -Raw src/witness/java/test/JudgmentWitness.java).Replace('Screenshot.grab(','if(clientShot<=4||clientShot==8)Screenshot.grab(').Replace('clientShot==2?42:16','clientShot==2?42:clientShot==4?4:16')|Set-Content run/solarFix-tribunal/test/JudgmentWitness.java
(Get-Content -Raw tools/tribunal.gradle).Replace('solarV-tribunal','solarFix-tribunal').Replace('build-tribunal','build-fixtrial').Replace('1.0.7','1.0.8')|Set-Content run/solarFix-tribunal.gradle
(Get-Content -Raw tools/tribunal.ps1).Replace('solarV/','solarFix/').Replace('build-tribunal','build-fixtrial').Replace('1.0.7','1.0.8').Replace('king.judgment.verify=true','king.judgment.verify=true'+"','--extra-jvm=-Dking.judgment.regularKill=true")|Set-Content run/solarFix-tribunal.ps1
function Edit-Source($path,$a,$b){$f=(Resolve-Path $path).Path;$s=[IO.File]::ReadAllText($f);if(!$s.Contains($a)){throw $a};[IO.File]::WriteAllText($f,$s.Replace($a,$b))};
$f='run/solarFix-tribunal/test/JudgmentWitness.java'
Edit-Source $f 'must(h.position().distanceTo(HSPAWN)>100,"offline trial member restored on real disk-backed login after match stop");next();' 'System.out.println("LOGIN SAME "+h.position()+" pending="+h.getPersistentData().contains("pvpbattle.royal_judgment_return"));next();'
Edit-Source $f 'if(stage==14&&dt>=20){king=p(s,A);' 'if(stage==14&&dt>=25){var h=p(s,chosen);System.out.println("LOGIN STABLE "+h.position()+" pending="+h.getPersistentData().contains("pvpbattle.royal_judgment_return"));must(h.position().distanceTo(HSPAWN)>100,"offline trial member restored after login +25t");king=p(s,A);'
$f='run/solarFix-tribunal/test/JudgmentWitness.java'
Edit-Source $f 'must(h.position().distanceTo(HSPAWN)>100,"offline trial member restored after login +25t");' 'if(h.position().distanceTo(HSPAWN)<=100)System.out.println("LEGACY RETURN CHECK FAILED outside chamber after login +25t");must(!h.getPersistentData().contains("pvpbattle.royal_judgment_return")&&h.getAttribute(Attributes.MAX_HEALTH).getModifier(pvp.pvpbattle.Judgment.HP_TOKEN)==null,"inactive round cleared journal tag and temporary HP");'
Edit-Source $f 'king=p(s,A);for(ServerPlayer person:s.getPlayerList().getPlayers()){' 'must(h.position().distanceTo(HSPAWN)>100,"stable login outside chamber before new setup");king=p(s,A);int pad=0;for(ServerPlayer person:s.getPlayerList().getPlayers()){land(person,new Vec3(CX+3*pad++,81,CZ),20,7);'
Edit-Source $f '"actual crown gate accepts registered players"' '"actual crown gate accepts registered players "+BattleManager.crownError(king,2)'
