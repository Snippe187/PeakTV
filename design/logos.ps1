# Zeichnet die Logo-Entwuerfe als Vorschaubild (design\logo-entwuerfe.png).
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'

function Color($hex, $a = 255) { [Drawing.Color]::FromArgb($a, [Convert]::ToInt32($hex.Substring(0,2),16), [Convert]::ToInt32($hex.Substring(2,2),16), [Convert]::ToInt32($hex.Substring(4,2),16)) }
function Round($x, $y, $w, $h, $r) {
    $p = New-Object Drawing.Drawing2D.GraphicsPath
    $d = 2 * $r
    $p.AddArc($x, $y, $d, $d, 180, 90); $p.AddArc($x+$w-$d, $y, $d, $d, 270, 90)
    $p.AddArc($x+$w-$d, $y+$h-$d, $d, $d, 0, 90); $p.AddArc($x, $y+$h-$d, $d, $d, 90, 90)
    $p.CloseFigure(); $p
}
function Pts([float[]]$v) { $l = for ($i=0; $i -lt $v.Length; $i+=2) { New-Object Drawing.PointF($v[$i], $v[$i+1]) }; ,([Drawing.PointF[]]$l) }

# Alle Zeichen auf einem 100x100-Feld, nur Linien und einfache Flaechen.
function Glyph($g, $name, $ink) {
    $pen = New-Object Drawing.Pen($ink, 6)
    $pen.StartCap = 'Round'; $pen.EndCap = 'Round'; $pen.LineJoin = 'Round'
    $br = New-Object Drawing.SolidBrush($ink)
    switch ($name) {
        'PeakTV' { $g.DrawLines($pen, (Pts 18,70, 40,34, 52,52, 62,40, 82,70)); $g.DrawLine($pen, 18,70, 82,70) }
        'PeakTV Cast' { $g.DrawPath($pen, (Round 18 26 64 42 8)); $g.DrawLine($pen, 38,79, 62,79); $g.DrawLines($pen, (Pts 34,57, 46,41, 53,50, 58,45, 66,57)) }
        'IPTV' { $g.DrawPath($pen, (Round 18 34 64 44 10)); $g.DrawLines($pen, (Pts 36,18, 50,33, 64,18)); $g.FillPolygon($br, (Pts 43,45, 43,67, 62,56)) }
        'Play Store' { $g.DrawPath($pen, (Round 24 36 52 44 9)); $g.DrawArc($pen, 37,19, 26,32, 180, 180); $g.FillPolygon($br, (Pts 50,46, 54,55, 63,58, 54,61, 50,70, 46,61, 37,58, 46,55)) }
        'MX Player' { $g.DrawEllipse($pen, 20,20, 60,60); $g.FillPolygon($br, (Pts 42,36, 42,64, 66,50)) }
        'Kodi' { $g.DrawLines($pen, (Pts 18,48, 50,20, 82,48)); $g.DrawLines($pen, (Pts 27,43, 27,79, 73,79, 73,43)); $g.FillPolygon($br, (Pts 43,48, 43,69, 61,58.5)) }
        'SmartTube' { $g.DrawPath($pen, (Round 18 24 64 46 14)); $g.DrawLine($pen, 34,81, 66,81); $g.FillPolygon($br, (Pts 54,31, 39,49, 49,49, 45,63, 61,44, 51,44)) }
        'Miracast' { $g.DrawLines($pen, (Pts 20,46, 20,28, 80,28, 80,74, 58,74)); foreach ($r in 16,30) { $g.DrawArc($pen, 20-$r, 74-$r, 2*$r, 2*$r, 270, 90) }; $g.FillEllipse($br, 16,70, 10,10) }
        'Einstellungen' { $y=30; foreach ($k in 62,36,56) { $g.DrawLine($pen, 20,$y, 80,$y); $g.FillEllipse($br, $k-8,$y-8, 16,16); $y+=20 } }
        'Versteckt' { foreach ($p in @(@(24,24),@(54,24),@(24,54))) { $g.DrawPath($pen, (Round $p[0] $p[1] 22 22 6)) }; foreach ($dx in 56,66,76) { $g.FillEllipse($br, $dx-3.5, 62, 7,7) } }
    }
    $pen.Dispose(); $br.Dispose()
}

$apps = 'PeakTV','PeakTV Cast','IPTV','Play Store','MX Player','Kodi','SmartTube','Miracast','Einstellungen','Versteckt'
$grad = @('5B8CFF/7A4DFF','00C6A7/1E78FF','FF8A3D/FF3D77','22C1C3/3BD16F','6A5BFF/B24DFF','1FB6FF/2563EB','FF5A5F/C81D4E','34D399/0E9F9A','8A94A8/4B5568','64748B/334155')
$neon = '6EA8FF','3EE6C4','FFA45C','5BE584','B48CFF','4CC9FF','FF6B81','4ADEB0','C3CBDA','9FB0C8'
$pastel = 'BFD4FF','B5F0E2','FFD6B0','C5F2CF','DCCBFF','BDE6FF','FFC2CB','BCEFDD','DDE2EC','CBD5E1'
$styles = 'A  Farbverlauf', 'B  Dunkles Glas', 'C  Flach und hell'

$cw = 190; $rowH = 255; $W = $cw*5 + 60; $H = 70 + 3*(2*205 + 60)
$bmp = New-Object Drawing.Bitmap($W, $H)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
$g.Clear((Color '0B0F1A'))
$white = New-Object Drawing.SolidBrush((Color 'FFFFFF'))
$soft = New-Object Drawing.SolidBrush((Color 'C7CEDF'))
$head = New-Object Drawing.Font('Segoe UI', 24, [Drawing.FontStyle]::Bold, [Drawing.GraphicsUnit]::Pixel)
$small = New-Object Drawing.Font('Segoe UI', 17, [Drawing.FontStyle]::Regular, [Drawing.GraphicsUnit]::Pixel)
$center = New-Object Drawing.StringFormat; $center.Alignment = 'Center'
$g.DrawString('PeakTV - neue Logos (Entwuerfe). YouTube bleibt unveraendert.', $head, $white, 30, 22)

$top = 70
for ($s = 0; $s -lt 3; $s++) {
    $g.DrawString($styles[$s], $head, $white, 30, $top + 12)
    for ($i = 0; $i -lt $apps.Count; $i++) {
        $x = 30 + ($i % 5) * $cw + 20; $y = $top + 60 + [Math]::Floor($i / 5) * 200
        $path = Round $x $y 150 150 36
        if ($s -eq 0) {
            $c = $grad[$i].Split('/')
            $b = New-Object Drawing.Drawing2D.LinearGradientBrush((New-Object Drawing.PointF($x, $y)), (New-Object Drawing.PointF(($x+150), ($y+150))), (Color $c[0]), (Color $c[1]))
            $g.FillPath($b, $path); $ink = Color 'FFFFFF'
        } elseif ($s -eq 1) {
            $b = New-Object Drawing.SolidBrush((Color '1B2233'))
            $g.FillPath($b, $path)
            $g.DrawPath((New-Object Drawing.Pen((Color $neon[$i] 90), 2)), $path)
            $glow = New-Object Drawing.SolidBrush((Color $neon[$i] 28)); $g.FillEllipse($glow, $x+25, $y+25, 100, 100)
            $ink = Color $neon[$i]
        } else {
            $b = New-Object Drawing.SolidBrush((Color $pastel[$i])); $g.FillPath($b, $path); $ink = Color '141A2B'
        }
        $state = $g.Save()
        $g.TranslateTransform($x + 15, $y + 15); $g.ScaleTransform(1.2, 1.2)
        Glyph $g $apps[$i] $ink
        $g.Restore($state)
        $g.DrawString($apps[$i], $small, $soft, (New-Object Drawing.RectangleF(($x-20), ($y+158), 190, 26)), $center)
    }
    $top += 2*205 + 60
}
$out = Join-Path $PSScriptRoot 'logo-entwuerfe.png'
$bmp.Save($out, [Drawing.Imaging.ImageFormat]::Png)
$g.Dispose(); $bmp.Dispose()
"gespeichert: $out ($W x $H)"
