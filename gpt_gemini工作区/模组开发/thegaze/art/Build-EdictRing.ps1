Add-Type -AssemblyName System.Drawing
$dest=Join-Path $PSScriptRoot '../src/main/resources/assets/thegaze/textures/fx/edict_ring.png'
$b=[Drawing.Bitmap]::new(256,256,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
$c=@('#ff432047','#ff844cbb','#fff0c4ff','#ffdb567f','#ffffb9a4')|%{[Drawing.ColorTranslator]::FromHtml($_)}
for($y=0;$y -lt 256;$y++){for($x=0;$x -lt 256;$x++){
 $dx=$x-127.5;$dy=$y-127.5;$r=[Math]::Sqrt($dx*$dx+$dy*$dy);if($r -lt 76 -or $r -gt 126){continue}
 $t=[Math]::Atan2($dy,$dx)+[Math]::PI;$s=[Math]::Abs([Math]::Sin(4*$t));$g=[Math]::Abs([Math]::Sin(12*$t));$v=-1
 if($r -gt 108 -and $r -lt 113 -and $s -gt .13){$v=if($r -gt 111){2}else{1}}
 if($r -gt 100 -and $r -lt 102 -and $s -gt .2){$v=1}
 if($r -gt 93 -and $r -lt 100 -and ($g -lt .16) -and $s -gt .2){$v=3}
 if($r -gt 119 -and $r -lt 121 -and $s -lt .58){$v=3}
 $ang=$t % ([Math]::PI/4);if($ang -gt [Math]::PI/8){$ang=[Math]::PI/4-$ang}
 $lx=$r*[Math]::Sin($ang);$ly=$r*[Math]::Cos($ang)-102
 $diamond=[Math]::Abs($lx)/6+[Math]::Abs($ly)/24
 if($diamond -le 1 -and $diamond -gt .62){$v=if($diamond -gt .82){4}else{3}}
 if($diamond -lt .24){$v=2}
 if($v -ge 0){$b.SetPixel($x,$y,$c[$v])}
}}
$b.Save([IO.Path]::GetFullPath($dest),[Drawing.Imaging.ImageFormat]::Png);$b.Dispose()