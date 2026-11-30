# Zeichnet 10 Vorschlaege fuer das PeakTV-Logo (design\peaktv-logo-10.png).
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'

function C($hex, $a = 255) { [Drawing.Color]::FromArgb($a, [Convert]::ToInt32($hex.Substring(0,2),16), [Convert]::ToInt32($hex.Substring(2,2),16), [Convert]::ToInt32($hex.Substring(4,2),16)) }
function Brush($hex, $a = 255) { New-Object Drawing.SolidBrush((C $hex $a)) }
function Grad($x1,$y1,$x2,$y2,$a,$b) { New-Object Drawing.Drawing2D.LinearGradientBrush((New-Object Drawing.PointF($x1,$y1)), (New-Object Drawing.PointF($x2,$y2)), (C $a), (C $b)) }
function Pen2($brush, $w) { $p = New-Object Drawing.Pen($brush, [float]$w); $p.StartCap='Round'; $p.EndCap='Round'; $p.LineJoin='Round'; $p }
function Pts([float[]]$v) { $l = for ($i=0; $i -lt $v.Length; $i+=2) { New-Object Drawing.PointF($v[$i], $v[$i+1]) }; ,([Drawing.PointF[]]$l) }
function Round($x,$y,$w,$h,$r) { $p = New-Object Drawing.Drawing2D.GraphicsPath; $d=2*$r; $p.AddArc($x,$y,$d,$d,180,90); $p.AddArc($x+$w-$d,$y,$d,$d,270,90); $p.AddArc($x+$w-$d,$y+$h-$d,$d,$d,0,90); $p.AddArc($x,$y+$h-$d,$d,$d,90,90); $p.CloseFigure(); $p }
function Word($g, $text, $cx, $y, $size, $brush, $style = 'Bold', $font = 'Segoe UI') {
    $f = New-Object Drawing.Font($font, [float]$size, [Drawing.FontStyle]$style, [Drawing.GraphicsUnit]::Pixel)
    $s = New-Object Drawing.StringFormat; $s.Alignment = 'Center'
    $g.DrawString($text, $f, $brush, (New-Object Drawing.RectangleF(($cx-250), $y, 500, ($size*1.5))), $s)
}

$names = 'Gipfel','Berg mit Play','Fernseher-Gipfel','Doppelgipfel','Monogramm PT','Kreis-Emblem','Wellen','Sonnenaufgang','Neon-Linie','Nur Schrift'
$W = 1040; $cw = 500; $ch = 270; $H = 80 + 5 * ($ch + 20)
$bmp = New-Object Drawing.Bitmap($W, $H)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAlias'
$g.Clear((C '05070D'))
$white = Brush 'FFFFFF'; $blue = Brush '6EA8FF'
Word $g 'PeakTV - 10 Logo-Vorschlaege' 520 20 30 $white

for ($i = 0; $i -lt 10; $i++) {
    $x = 10 + ($i % 2) * ($cw + 20); $y = 80 + [Math]::Floor($i / 2) * ($ch + 20)
    $g.FillPath((Brush '121829'), (Round $x $y $cw $ch 22))
    $g.DrawString("$($i+1)  $($names[$i])", (New-Object Drawing.Font('Segoe UI', 18, [Drawing.FontStyle]::Regular, [Drawing.GraphicsUnit]::Pixel)), (Brush '8D98B5'), ($x+16), ($y+12))
    $state = $g.Save(); $g.TranslateTransform($x + 250, $y + 40)   # Mitte oben = (0,0)
    switch ($i) {
        0 { $b = Grad -90 0 90 130 '5B8CFF' '9A4DFF'; $g.FillPolygon($b, (Pts -90,130, -20,20, 10,62, 35,35, 90,130)); $g.FillPolygon($white, (Pts -20,20, -37,47, -25,43, -17,52, -8,43, -3,44)); Word $g 'PeakTV' 0 140 50 $white }
        1 { $b = Grad 0 0 0 140 '00C6A7' '1E78FF'; $g.FillPolygon($b, (Pts -100,135, 0,5, 100,135)); $g.FillPolygon($white, (Pts -17,62, -17,112, 28,87)); Word $g 'PeakTV' 0 145 48 $white }
        2 { $g.DrawPath((Pen2 $blue 9), (Round (-95) 8 190 118 18)); $g.DrawLines((Pen2 $white 9), (Pts -68,100, -25,45, -2,72, 20,52, 68,100)); $g.DrawLine((Pen2 $blue 9), -42,142, 42,142); Word $g 'PeakTV' 0 148 46 $white }
        3 { $g.FillPolygon((Brush '7A4DFF'), (Pts -5,130, 55,35, 115,130)); $g.FillPolygon((Grad -100 20 40 130 '5BC8FF' '3B6BFF'), (Pts -110,130, -30,10, 50,130)); Word $g 'PEAK TV' 0 143 46 $white }
        4 { $g.FillPath((Grad -80 0 80 150 'FF8A3D' 'FF3D77'), (Round (-75) 2 150 140 38)); Word $g 'PT' 0 25 78 $white; $g.DrawLines((Pen2 $white 7), (Pts -45,36, 0,16, 45,36)); Word $g 'PeakTV' 0 150 42 $white }
        5 { $g.FillEllipse((Grad -90 0 90 180 '16213F' '2B4C9B'), -95, 0, 190, 190); $g.DrawEllipse((Pen2 $blue 5), -95, 0, 190, 190); $g.DrawLines((Pen2 $white 8), (Pts -55,98, -15,48, 6,74, 22,58, 55,98)); Word $g 'PEAKTV' 0 112 34 $white }
        6 { $cols = '6EA8FF','8F7BFF','B45CFF'; for ($k=0; $k -lt 3; $k++) { $o = $k*26; $g.DrawBezier((Pen2 (Brush $cols[$k]) 11), -120, (60+$o), -50, (-25+$o), 20, (115+$o), 120, (30+$o)) }; Word $g 'PeakTV' 0 142 50 $white }
        7 { $g.FillPie((Grad 0 10 0 130 'FFD35C' 'FF5E62'), -70, 20, 140, 140, 180, 180); $g.FillPolygon((Brush '2A3355'), (Pts -130,112, -55,42, -10,90, 35,55, 130,112)); $g.DrawLine((Pen2 (Brush 'FF8A5C') 6), -130,122, 130,122); Word $g 'PeakTV' 0 138 50 $white }
        8 { $pts = Pts -190,105, -95,105, -40,30, -12,72, 22,10, 85,105, 190,105; foreach ($s in @(@(22,35),@(12,80))) { $g.DrawLines((Pen2 (Brush '3EE6C4' $s[1]) $s[0]), $pts) }; $g.DrawLines((Pen2 (Brush 'C9FFF3') 5), $pts); Word $g 'peaktv' 0 130 50 (Brush '3EE6C4') 'Regular' 'Segoe UI Light' }
        9 { Word $g 'Peak' -52 40 76 $white; $g.FillPath((Grad 48 55 148 135 '5B8CFF' '9A4DFF'), (Round 48 53 100 74 18)); Word $g 'TV' 98 61 46 $white; $g.FillPolygon($blue, (Pts -112,48, -92,22, -72,48)) }
    }
    $g.Restore($state)
}
$out = Join-Path $PSScriptRoot 'peaktv-logo-10.png'
$bmp.Save($out, [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
"gespeichert: $out"
