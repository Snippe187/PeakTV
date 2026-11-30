# Entwurf "Wer schaut?" im Retro-Look (design\login-retro.png), 1920x1080 wie am Fernseher.
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'

function C($hex, $a = 255) { [Drawing.Color]::FromArgb($a, [Convert]::ToInt32($hex.Substring(0,2),16), [Convert]::ToInt32($hex.Substring(2,2),16), [Convert]::ToInt32($hex.Substring(4,2),16)) }
function Solid($hex, $a = 255) { New-Object Drawing.SolidBrush((C $hex $a)) }
function Pts([float[]]$v) { $l = for ($i=0; $i -lt $v.Length; $i+=2) { New-Object Drawing.PointF($v[$i], $v[$i+1]) }; ,([Drawing.PointF[]]$l) }
function Fade($y1, $y2, $a, $b) { New-Object Drawing.Drawing2D.LinearGradientBrush((New-Object Drawing.PointF(0, $y1)), (New-Object Drawing.PointF(0, $y2)), (C $a), (C $b)) }
function RoundPen($brush, $w) { $p = New-Object Drawing.Pen($brush, [float]$w); $p.StartCap='Round'; $p.EndCap='Round'; $p.LineJoin='Round'; $p }
function Round($x,$y,$w,$h,$r) { $p = New-Object Drawing.Drawing2D.GraphicsPath; $d=2*$r; $p.AddArc($x,$y,$d,$d,180,90); $p.AddArc($x+$w-$d,$y,$d,$d,270,90); $p.AddArc($x+$w-$d,$y+$h-$d,$d,$d,0,90); $p.AddArc($x,$y+$h-$d,$d,$d,90,90); $p.CloseFigure(); $p }
function Text($t, $y, $size, $brush, $cx = 960, $style = 'Bold') {
    $f = New-Object Drawing.Font('Segoe UI', [float]$size, [Drawing.FontStyle]$style, [Drawing.GraphicsUnit]::Pixel)
    $s = New-Object Drawing.StringFormat; $s.Alignment = 'Center'
    $g.DrawString($t, $f, $brush, (New-Object Drawing.RectangleF([float]($cx-600), [float]$y, 1200, [float]($size*1.5))), $s)
}

$bmp = New-Object Drawing.Bitmap(1920, 1080)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAlias'
$g.Clear((C '000000'))

# Logo wie am Ende der Bootanimation, oben und etwas kleiner
$state = $g.Save(); $g.TranslateTransform(960, 40); $g.ScaleTransform(1.9, 1.9)
foreach ($k in 3,2,1) { $r = 85 + $k*10; $g.SetClip((New-Object Drawing.RectangleF(-200,-60,400,164))); $g.FillEllipse((Solid 'FF8A5C' 10), -$r, (105-$r), (2*$r), (2*$r)); $g.ResetClip() }
$g.SetClip((New-Object Drawing.RectangleF(-200,-60,400,165)))
$g.FillEllipse((Fade 0 120 'FFD35C' 'FF5E62'), -85, 20, 170, 170)
$disc = New-Object Drawing.Drawing2D.GraphicsPath; $disc.AddEllipse(-86, 19, 172, 172); $g.SetClip($disc, 'Intersect')
foreach ($s in @(@(58,3),@(72,5),@(87,7),@(100,6))) { $g.FillRectangle((Solid '000000'), -120, $s[0], 240, $s[1]) }
$g.ResetClip()
$g.FillPolygon((Solid '000000'), (Pts -112,112.5, -40,56, -8,88, 28,62, 112,112.5))
$g.DrawLines((RoundPen (Fade 40 130 'FFD35C' 'FF5E62') 6), (Pts -140,112, -112,112, -40,56, -8,88, 28,62, 112,112, 140,112))
$g.DrawLine((RoundPen (Solid 'FF5E62') 5), -100,128, 100,128); $g.DrawLine((RoundPen (Solid 'FF5E62' 130) 4), -60,142, 60,142)
$g.Restore($state)

Text 'W E R   S C H A U T ?' 370 58 (Solid 'FFC38A')

# Profil "Alex", ausgewaehlt: Leuchten, Verlaufsrand
foreach ($k in 4,3,2,1) { $g.DrawPath((New-Object Drawing.Pen((C 'FF8A5C' (46 - $k*9)), [float]($k*9))), (Round 612 512 316 316 48)) }
$g.FillPath((Solid '121829'), (Round 612 512 316 316 48))
$g.DrawPath((New-Object Drawing.Pen((Fade 505 835 'FFD35C' 'FF5E62'), [float]8)), (Round 612 512 316 316 48))
$g.FillEllipse((Fade 556 724 'FFD35C' 'FF5E62'), 690, 560, 160, 160)
Text 'N' 585 80 (Solid '121829') 770
Text 'Alex' 745 46 (Solid 'FFFFFF') 770

# "+ Neu", nicht ausgewaehlt
$g.FillPath((Solid '0C101C'), (Round 1002 522 296 296 44))
$g.DrawPath((New-Object Drawing.Pen((C 'FF8A5C' 100), [float]3)), (Round 1002 522 296 296 44))
$g.DrawLine((RoundPen (Solid 'FF8A5C') 10), 1110, 640, 1190, 640); $g.DrawLine((RoundPen (Solid 'FF8A5C') 10), 1150, 600, 1150, 680)
Text 'Neu' 745 40 (Solid 'C7CEDF') 1150 'Regular'

# Horizont unten
$g.DrawLines((RoundPen (Fade 880 1000 'FF8A5C' 'FF5E62') 4), (Pts -10,1000, 250,1000, 470,900, 580,955, 700,915, 880,1000, 1040,1000, 1220,915, 1350,975, 1480,885, 1720,1000, 1930,1000))
$g.DrawLine((RoundPen (Solid 'FF5E62' 150) 3), 360, 1030, 1560, 1030); $g.DrawLine((RoundPen (Solid 'FF5E62' 80) 3), 660, 1056, 1260, 1056)

$out = Join-Path $PSScriptRoot 'login-retro.png'
$bmp.Save($out, [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
"gespeichert: $out"
