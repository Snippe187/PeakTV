# Fuenf Varianten von Logo 8 "Sonnenaufgang" (designpeaktv-logo-8-varianten.png).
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

$names = 'Verfeinert','Retro-Sonne','Rundes Emblem','Im Fernseher','App-Kachel'
$W = 1040; $cw = 500; $ch = 300; $H = 80 + 3 * ($ch + 20)
$bmp = New-Object Drawing.Bitmap($W, $H)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAlias'
$g.Clear((C '05070D'))
$white = Brush 'FFFFFF'
Word $g '5 Varianten von Logo 8' 520 20 30 $white
function Sun($top, $bottom) { Grad 0 $top 0 $bottom 'FFD35C' 'FF5E62' }

for ($i = 0; $i -lt 5; $i++) {
    $x = 10 + ($i % 2) * ($cw + 20); $y = 80 + [Math]::Floor($i / 2) * ($ch + 20)
    if ($i -eq 4) { $x = 270 }
    $g.FillPath((Brush '121829'), (Round $x $y $cw $ch 22))
    $g.DrawString("8.$($i+1)  $($names[$i])", (New-Object Drawing.Font('Segoe UI', 18, [Drawing.FontStyle]::Regular, [Drawing.GraphicsUnit]::Pixel)), (Brush '8D98B5'), ($x+16), ($y+12))
    $state = $g.Save(); $g.TranslateTransform($x + 250, $y + 40)
    switch ($i) {
        0 {
            $g.FillEllipse((Brush 'FF8A5C' 30), -95, -2, 190, 190); $g.SetClip((New-Object Drawing.RectangleF(-200, -10, 400, 150)))
            $g.FillEllipse((Sun 10 150), -70, 22, 140, 140)
            $g.FillPolygon((Brush '3C4670'), (Pts -150,140, -60,62, -15,112, 20,90, 80,140))
            $g.FillPolygon((Brush '252E4F'), (Pts -90,140, 45,48, 160,140))
            $g.FillPolygon((Brush 'FFC9A3'), (Pts 45,48, 20,65, 34,63, 44,73, 55,62, 70,68))
            $g.ResetClip()
            $g.DrawLine((Pen2 (Brush 'FF8A5C') 6), -150,150, 150,150); $g.DrawLine((Pen2 (Brush 'FF8A5C' 150) 4), -95,164, 95,164)
            Word $g 'PeakTV' 0 176 52 $white
        }
        1 {
            $g.FillPie((Sun 0 140), -85, 20, 170, 170, 180, 180)
            $gap = Brush '121829'; foreach ($s in @(@(58,3),@(72,5),@(87,7),@(103,9))) { $g.FillRectangle($gap, -90, $s[0], 180, $s[1]) }
            $g.FillPolygon((Brush '121829'), (Pts -112,112, -40,56, -8,88, 28,62, 112,112))
            $g.DrawLines((Pen2 (Sun 40 130) 6), (Pts -140,112, -112,112, -40,56, -8,88, 28,62, 112,112, 140,112))
            $g.DrawLine((Pen2 (Brush 'FF5E62') 5), -100,128, 100,128); $g.DrawLine((Pen2 (Brush 'FF5E62' 130) 4), -60,142, 60,142)
            Word $g 'P E A K T V' 0 164 44 (Brush 'FFC38A')
        }
        2 {
            $circle = New-Object Drawing.Drawing2D.GraphicsPath; $circle.AddEllipse(-115, 0, 230, 230)
            $g.FillPath((Grad 0 0 0 230 '2A2350' '5A2E5E'), $circle); $g.SetClip($circle)
            $g.FillEllipse((Sun 35 160), -58, 38, 116, 116)
            $g.FillPolygon((Brush '191F3A'), (Pts -125,160, -45,85, -8,125, 35,92, 125,160))
            $g.FillRectangle((Brush '191F3A'), -125, 158, 250, 80)
            $g.ResetClip(); $g.DrawEllipse((Pen2 (Sun 0 230) 6), -115, 0, 230, 230)
            Word $g 'PeakTV' 0 167 34 $white
        }
        3 {
            $screen = Round (-115) 8 230 140 22
            $g.FillPath((Brush '1C2444'), $screen); $g.SetClip($screen)
            $g.FillEllipse((Sun 35 150), -52, 45, 104, 104)
            $g.FillPolygon((Brush '0E1430'), (Pts -125,150, -55,82, -12,125, 30,95, 125,150))
            $g.ResetClip(); $g.DrawPath((Pen2 (Brush 'FF8A5C') 8), $screen)
            $g.DrawLine((Pen2 (Brush 'FF8A5C') 8), -48,167, 48,167)
            Word $g 'PeakTV' 0 180 50 $white
        }
        4 {
            $tile = Round (-90) 5 180 180 44
            $g.FillPath((Grad 0 5 0 185 '3B2C75' 'FF6F61'), $tile); $g.SetClip($tile)
            $g.FillEllipse((Brush 'FFE08A'), -42, 55, 84, 84)
            $g.FillPolygon((Brush '4A2F63'), (Pts -100,160, -45,95, -5,140, 25,115, 100,185, -100,185))
            $g.FillPolygon((Brush '1B1E38'), (Pts -100,190, 30,112, 100,165, 100,190))
            $g.ResetClip()
            Word $g 'PeakTV' 0 196 46 $white
        }
    }
    $g.Restore($state)
}
$out = Join-Path $PSScriptRoot 'peaktv-logo-8-varianten.png'
$bmp.Save($out, [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
"gespeichert: $out"
