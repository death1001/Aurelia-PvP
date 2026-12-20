$asm="../../../../libraries/org/ow2/asm"
$cp=".;$asm/asm/9.7/asm-9.7.jar;$asm/asm-tree/9.7/asm-tree-9.7.jar"
$j="D:/我的世界/Java/java17/bin"
& "$j/javac.exe" -cp $cp Probe.java
if($LASTEXITCODE){throw "compile"}
& "$j/java.exe" -cp $cp Probe eastaff-1.1.0.jar excalibur-1.2.0.jar
