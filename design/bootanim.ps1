# Entwurf der Bootanimation mit Logo 8.2: Einzelbilder nach design\bootanim\part0 (Intro) und part1 (Schleife).
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'

function C($hex, $a = 255) { [Drawing.Color]::FromArgb([int][Math]::Max(0, [Math]::Min(255, $a)), [Convert]::ToInt32($hex.Substring(0,2),16), [Convert]::ToInt32($hex.Substring(2,2),16), [Convert]::ToInt32($hex.Substring(4,2),16)) }
function Pts([float[]]$v) { $l = for ($i=0; $i -lt $v.Length; $i+=2) { New-Object Drawing.PointF($v[$i], $v[$i+1]) }; ,([Drawing.PointF[]]$l) }
function Fade($y1, $y2, $a, $b) { New-Object Drawing.Drawing2D.LinearGradientBrush((New-Object Drawing.PointF(0, $y1)), (New-Object Drawing.PointF(0, $y2)), (C $a), (C $b)) }
function RoundPen($brush, $w) { $p = New-Object Drawing.Pen($brush, [float]$w); $p.StartCap='Round'; $p.EndCap='Round'; $p.LineJoin='Round'; $p }
# 0..1 innerhalb eines Zeitfensters, weich auslaufend
function Ease($t, $from, $to) { $x = [Math]::Max(0.0, [Math]::Min(1.0, ($t - $from) / ($to - $from))); 1 - [Math]::Pow(1 - $x, 3) }

$bg = '000000'
$line = @(@(-140,112), @(-112,112), @(-40,56), @(-8,88), @(28,62), @(112,112), @(140,112))

# Die ersten Punkte der Berglinie bis zum Anteil $part ihrer Laenge.
function PartLine($part) {
    $len = @(); $total = 0.0
    for ($i = 1; $i -lt $line.Count; $i++) { $l = [Math]::Sqrt([Math]::Pow($line[$i][0]-$line[$i-1][0], 2) + [Math]::Pow($line[$i][1]-$line[$i-1][1], 2)); $len += $l; $total += $l }
    $left = $total * $part; $out = @($line[0][0], $line[0][1])
    for ($i = 1; $i -lt $line.Count -and $left -gt 0; $i++) {
        $f = [Math]::Min(1.0, $left / $len[$i-1])
        $out += $line[$i-1][0] + ($line[$i][0] - $line[$i-1][0]) * $f
        $out += $line[$i-1][1] + ($line[$i][1] - $line[$i-1][1]) * $f
        $left -= $len[$i-1]
    }
    ,([float[]]$out)
}

# t = Sekunden im Intro (0..3), pulse = 0..1 fuer das Leuchten
function Frame($path, $t, $pulse) {
    $bmp = New-Object Drawing.Bitmap(1024, 576)
    $g = [Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAlias'
    $g.Clear((C $bg))
    $g.TranslateTransform(512, 86); $g.ScaleTransform(2.08, 2.08)

    $rise = Ease $t 0.3 2.0
    if ($rise -gt 0) {
        foreach ($k in 3,2,1) { $r = 85 + $k * (9 + 3 * $pulse); $g.SetClip((New-Object Drawing.RectangleF(-200, -60, 400, 164))); $g.FillEllipse((New-Object Drawing.SolidBrush((C 'FF8A5C' ((6 + 5 * $pulse) * $rise)))), [float](-$r), [float](105 - $r + (1 - $rise) * 95), [float](2*$r), [float](2*$r)); $g.ResetClip() }
        $g.SetClip((New-Object Drawing.RectangleF(-200, -60, 400, 165)))
        $g.FillEllipse((Fade 0 120 'FFD35C' 'FF5E62'), -85, [float](20 + (1 - $rise) * 95), 170, 170)
        # Streifen nur innerhalb der Sonne, nicht durch das Leuchten
        $sun = New-Object Drawing.Drawing2D.GraphicsPath; $sun.AddEllipse(-86, [float](19 + (1 - $rise) * 95), 172, 172); $g.SetClip($sun, 'Intersect')
        $gap = New-Object Drawing.SolidBrush((C $bg))
        foreach ($s in @(@(58,3),@(72,5),@(87,7),@(100,6))) { $g.FillRectangle($gap, -120, $s[0], 240, $s[1]) }
        $g.ResetClip()
    }

    $draw = Ease $t 0.0 1.3
    if ($draw -gt 0.01) {
        # Flaeche unter den Bergen verdeckt die Sonne
        $g.FillPolygon((New-Object Drawing.SolidBrush((C $bg))), (Pts -112,112.5, -40,56, -8,88, 28,62, 112,112.5))
        $g.DrawLines((RoundPen (Fade 40 130 'FFD35C' 'FF5E62') 6), (Pts (PartLine $draw)))
    }

    $grow = Ease $t 1.2 2.1
    if ($grow -gt 0.01) {
        $g.DrawLine((RoundPen (New-Object Drawing.SolidBrush((C 'FF5E62'))) 5), [float](-100 * $grow), 128, [float](100 * $grow), 128)
        $g.DrawLine((RoundPen (New-Object Drawing.SolidBrush((C 'FF5E62' 130))) 4), [float](-60 * $grow), 142, [float](60 * $grow), 142)
    }

    $text = Ease $t 1.8 2.8
    if ($text -gt 0) {
        $font = New-Object Drawing.Font('Segoe UI', [float]44, [Drawing.FontStyle]::Bold, [Drawing.GraphicsUnit]::Pixel)
        $center = New-Object Drawing.StringFormat; $center.Alignment = 'Center'
        $g.DrawString('P E A K T V', $font, (New-Object Drawing.SolidBrush((C 'FFC38A' (255 * $text)))), (New-Object Drawing.RectangleF(-250, [float](160 + (1 - $text) * 10), 500, 70)), $center)
    }
    $bmp.Save($path, [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
}

$dir = Join-Path $PSScriptRoot 'bootanim'
if (Test-Path $dir) { Get-ChildItem $dir -Recurse -Filter *.png | Remove-Item } # nur selbst erzeugte Bilder
$p0 = Join-Path $dir 'part0'; $p1 = Join-Path $dir 'part1'; $all = Join-Path $dir 'preview-frames'
New-Item -ItemType Directory -Force $p0, $p1, $all | Out-Null
for ($i = 0; $i -lt 72; $i++) { Frame (Join-Path $p0 ('{0:D4}.png' -f $i)) ($i / 24.0) 0 }
for ($i = 0; $i -lt 36; $i++) { Frame (Join-Path $p1 ('{0:D4}.png' -f $i)) 3.0 ((1 - [Math]::Cos(2 * [Math]::PI * $i / 36)) / 2) }
$n = 0
foreach ($f in @(Get-ChildItem $p0 *.png | Sort-Object Name) + @(Get-ChildItem $p1 *.png | Sort-Object Name) + @(Get-ChildItem $p1 *.png | Sort-Object Name)) { Copy-Item $f.FullName (Join-Path $all ('{0:D4}.png' -f $n)) -Force; $n++ }
"Bilder: $n"
