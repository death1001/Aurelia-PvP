# Original pixel art drawn at native 32px. Run from any working directory.
Add-Type -AssemblyName System.Drawing
$dest=Join-Path $PSScriptRoot '../src/main/resources/assets/thegaze/textures/gui'
[IO.Directory]::CreateDirectory($dest)|Out-Null
$palette=@('#ff1a1128','#ff442552','#ff713580','#ffae64d4','#ffefd6f7','#ff802341','#ffe84265','#ffff9b80','#ff362b55','#ff9375b7')
$colors=@($palette|%{[Drawing.ColorTranslator]::FromHtml($_)})
function Dot($x,$y,$c){if($x -ge 0 -and $y -ge 0 -and $x -lt 32 -and $y -lt 32){$bmp.SetPixel($x,$y,$colors[$c])}}
function Spark($x,$y,$r){for($a=0;$a -lt $r;$a++){Dot ($x+$a) $y 3;Dot ($x-$a) $y 3;Dot $x ($y+$a) 3;Dot $x ($y-$a) 3};Dot $x $y 4}
foreach($key in @('z','x','c')){
 $bmp=[Drawing.Bitmap]::new(32,32,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
 for($y=0;$y -lt 32;$y++){for($x=0;$x -lt 32;$x++){
    $dx=$x-15.5;$dy=$y-15.5
    if($key -eq 'z'){
      $uy=$dy+.23*$dx; $lim=8.6*[Math]::Max(0,1-[Math]::Pow([Math]::Abs($dx)/14,1.6))
      if([Math]::Abs($dx) -le 14 -and [Math]::Abs($uy) -lt $lim){$c=if([Math]::Abs($uy) -gt $lim-1.7){0}elseif($uy -lt -$lim+3){4}elseif([Math]::Abs($dx) -gt 6){3}elseif([Math]::Abs($dx) -gt 4){1}elseif([Math]::Abs($dx) -lt 1.4){0}elseif($uy -lt 0){7}else{6};Dot $x $y $c}
    }elseif($key -eq 'x'){
      $r=[Math]::Sqrt($dx*$dx+$dy*$dy);$a=[Math]::Atan2($dy,$dx)+3.14159
      if(($r -gt 11 -and $r -lt 13.5 -and ([Math]::Abs([Math]::Sin(2*$a)) -gt .20)) -or ($r -gt 7 -and $r -lt 9 -and ([Math]::Cos(4*$a+.6) -lt .76))){$c=if($r -gt 12.4){1}elseif($dy -lt -1){4}else{3};Dot $x $y $c}
      if(([Math]::Abs($dx) -le 1 -and [Math]::Abs($dy) -gt 8 -and [Math]::Abs($dy) -lt 15) -or ([Math]::Abs($dy) -le 1 -and [Math]::Abs($dx) -gt 8 -and [Math]::Abs($dx) -lt 15)){Dot $x $y 6}
      if([Math]::Abs($dx)+[Math]::Abs($dy) -le 4){$c=if([Math]::Abs($dx)+[Math]::Abs($dy) -le 1){7}else{5};Dot $x $y $c}
    }else{
      $v=$dy+4;$r=[Math]::Sqrt($dx*$dx+$v*$v)
      if($r -lt 8.6){$c=if($r -gt 7){4}elseif($r -gt 5.3){6}else{0};Dot $x $y $c}
      if([Math]::Abs($dx) -lt 1.5 -and [Math]::Abs($v) -lt 4){Dot $x $y 7}
      if($dy -gt 4 -and [Math]::Abs($dx) -lt (14-($dy-5)*.42) -and $dy -lt 14){$ridge=7+1.6*[Math]::Sin($x*.44);$c=if($dy -lt $ridge-1){1}elseif($dy -lt $ridge+.8){9}elseif($dy -gt 11){0}else{8};Dot $x $y $c}
      if($v -gt 7 -and $v -lt 14 -and [Math]::Abs($dx) -lt .7){Dot $x $y 6}
    }
 }}
 if($key -eq 'z'){Spark 25 6 3;Spark 6 24 2}
 if($key -eq 'c'){Spark 3 9 2;Spark 28 7 3;Spark 6 16 2}
 $bmp.Save((Join-Path $dest "skill_$key.png"),[Drawing.Imaging.ImageFormat]::Png);$bmp.Dispose()
}