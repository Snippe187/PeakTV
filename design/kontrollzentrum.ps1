# Entwurf Kontrollzentrum zum Herunterziehen, wie das Schnellmenue am Samsung-Tablet (design\kontrollzentrum.png).
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'

function C($hex, $a = 255) { [Drawing.Color]::FromArgb($a, [Convert]::ToInt32($hex.Substring(0,2),16), [Convert]::ToInt32($hex.Substring(2,2),16), [Convert]::ToInt32($hex.Substring(4,2),16)) }
function Solid($hex, $a = 255) { New-Object Drawing.SolidBrush((C $hex $a)) }
function Pts([float[]]$v) { $l = for ($i=0; $i -lt $v.Length; $i+=2) { New-Object Drawing.PointF($v[$i], $v[$i+1]) }; ,([Drawing.PointF[]]$l) }
function RoundPen($brush, $w) { $p = New-Object Drawing.Pen($brush, [float]$w); $p.StartCap='Round'; $p.EndCap='Round'; $p.LineJoin='Round'; $p }
function Round($x,$y,$w,$h,$r) { $p = New-Object Drawing.Drawing2D.GraphicsPath; $d=2*$r; $p.AddArc($x,$y,$d,$d,180,90); $p.AddArc($x+$w-$d,$y,$d,$d,270,90); $p.AddArc($x+$w-$d,$y+$h-$d,$d,$d,0,90); $p.AddArc($x,$y+$h-$d,$d,$d,90,90); $p.CloseFigure(); $p }
function Fade($x1, $x2) { New-Object Drawing.Drawing2D.LinearGradientBrush((New-Object Drawing.PointF([float]$x1, 0)), (New-Object Drawing.PointF([float]$x2, 0)), (C 'FFD35C'), (C 'FF5E62')) }
function Label($t, $x, $y, $w, $size, $brush, $align = 'Center', $style = 'Regular') {
    $f = New-Object Drawing.Font('Segoe UI', [float]$size, [Drawing.FontStyle]$style, [Drawing.GraphicsUnit]::Pixel)
    $s = New-Object Drawing.StringFormat; $s.Alignment = $align
    $g.DrawString($t, $f, $brush, (New-Object Drawing.RectangleF([float]$x, [float]$y, [float]$w, [float]($size * 1.5))), $s)
}

# Zeichen auf einem Feld von -30..30
function Icon($name, $brush) {
    $p = RoundPen $brush 5
    switch ($name) {
        'ton' { $g.FillPolygon($brush, (Pts -22,-8, -10,-8, 2,-20, 2,20, -10,8, -22,8)); $g.DrawArc($p, -4,-12,22,24, -55, 110); $g.DrawArc($p, -6,-22,36,44, -55, 110) }
        'netz' { $g.DrawRectangle($p, -9,-22,18,13); $g.DrawRectangle($p, -24,9,16,12); $g.DrawRectangle($p, 8,9,16,12); $g.DrawLines($p, (Pts -16,9, -16,0, 16,0, 16,9)); $g.DrawLine($p, 0,-9, 0,0) }
        'bt' { $g.DrawLines($p, (Pts -13,-12, 13,12, 0,24, 0,-24, 13,-12, -13,12)) }
        'cast' { $g.DrawLines($p, (Pts -22,-6, -22,-18, 22,-18, 22,18, 6,18)); foreach ($r in 11,21) { $g.DrawArc($p, (-22-$r), (18-$r), (2*$r), (2*$r), 270, 90) }; $g.FillEllipse($brush, -25,15,7,7) }
        'anzeige' { $g.DrawLines($p, (Pts -24,6, -12,6, -5,-16, 5,18, 12,0, 24,0)) }
        'profil' { $g.DrawEllipse($p, -10,-22,20,20); $g.DrawArc($p, -22,4,44,36, 180, 180) }
        'rad' { foreach ($y in -14,0,14) { $g.DrawLine($p, -22,$y, 22,$y) }; $g.FillEllipse($brush, 4,-20,12,12); $g.FillEllipse($brush, -16,-6,12,12); $g.FillEllipse($brush, 0,8,12,12) }
        'standby' { $g.DrawArc($p, -21,-18,42,42, -60, 300); $g.DrawLine($p, 0,-24, 0,-2) }
    }
}

$bmp = New-Object Drawing.Bitmap(1920, 1080)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAlias'
# dahinter: abgedunkelter Startbildschirm (angedeutet)
$g.Clear((C '060509'))
for ($i = 0; $i -lt 6; $i++) { $g.FillPath((Solid '121829' 110), (Round (60 + 303*$i) 800 180 162 27)) }

# Das Blatt, das von oben herunterfaehrt
$sheet = Round 260 (-60) 1400 790 56
$g.FillPath((Solid '0F1320' 248), $sheet)
$g.DrawPath((New-Object Drawing.Pen((C 'FF8A5C' 110), [float]2)), $sheet)

Label '13:20' 320 34 400 76 (Solid 'FFFFFF') 'Near' 'Bold'
Label 'Montag, 30. November' 322 130 600 30 (Solid 'FFC38A') 'Near'
Label ([string][char]0x2602 + '  1' + [char]0xB0 + 'C') 1200 56 400 40 (Solid 'FFC38A') 'Far'
Label 'Alex' 1200 118 400 30 (Solid 'C7CEDF') 'Far'

# Runde Schnellknoepfe, 4 pro Reihe; leuchtend = eingeschaltet
$tiles = @(@('ton','Ton an',$true), @('netz','LAN verbunden',$true), @('bt','Bluetooth',$true), @('cast','PeakTV Cast',$false),
           @('anzeige','Leistungsanzeige',$true), @('profil','Profil wechseln',$false), @('rad','Einstellungen',$false), @('standby','Standby',$false))
for ($i = 0; $i -lt $tiles.Count; $i++) {
    $cx = 470 + ($i % 4) * 327; $cy = 255 + [Math]::Floor($i / 4) * 180
    if ($tiles[$i][2]) { $g.FillEllipse((Fade ($cx-58) ($cx+58)), ($cx-58), ($cy-58), 116, 116); $ink = Solid '121829' }
    else { $g.FillEllipse((Solid '1D2335'), ($cx-58), ($cy-58), 116, 116); $ink = Solid 'D5DAEA' }
    if ($i -eq 0) { $g.DrawEllipse((New-Object Drawing.Pen((C 'FFFFFF'), [float]5)), ($cx-66), ($cy-66), 132, 132) }   # ausgewaehlt
    $st = $g.Save(); $g.TranslateTransform($cx, $cy); Icon $tiles[$i][0] $ink; $g.Restore($st)
    Label $tiles[$i][1] ($cx-150) ($cy+72) 300 26 (Solid 'E8EBF5')
}

# Lautstaerke-Regler wie der breite Schieber am Tablet
$g.FillPath((Solid '1D2335'), (Round 340 580 1240 76 38))
$g.FillPath((Fade 340 960), (Round 340 580 600 76 38))
$st = $g.Save(); $g.TranslateTransform(392, 618); Icon 'ton' (Solid '121829'); $g.Restore($st)
$g.FillEllipse((Solid 'FFFFFF'), 908, 592, 52, 52)
Label '7 / 15' 1380 598 170 30 (Solid 'FFFFFF') 'Far' 'Bold'

# Griff zum Zurueckschieben
$g.FillPath((Solid 'FF8A5C' 170), (Round 890 692 140 10 5))
Label 'So sieht es aus, wenn es von oben heruntergezogen ist' 0 1010 1920 26 (Solid '8D98B5')

$out = Join-Path $PSScriptRoot 'kontrollzentrum.png'
$bmp.Save($out, [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
"gespeichert: $out"
