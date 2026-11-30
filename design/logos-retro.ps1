# App-Symbole im Retro-Sonnen-Stil passend zu Logo 8.2 (designogo-retro.png).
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
function Glyph($g, $name, $br) {
    $pen = New-Object Drawing.Pen($br, [float]6)
    $pen.StartCap = 'Round'; $pen.EndCap = 'Round'; $pen.LineJoin = 'Round'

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
    $pen.Dispose()
}

$apps = 'PeakTV','PeakTV Cast','IPTV','Play Store','MX Player','Kodi','SmartTube','Miracast','Einstellungen','Versteckt'
$cw = 190; $W = $cw*5 + 60; $H = 90 + 2*200
$bmp = New-Object Drawing.Bitmap($W, $H)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
$g.Clear((Color '05070D'))
$soft = New-Object Drawing.SolidBrush((Color 'C7CEDF'))
$head = New-Object Drawing.Font('Segoe UI', 24, [Drawing.FontStyle]::Bold, [Drawing.GraphicsUnit]::Pixel)
$small = New-Object Drawing.Font('Segoe UI', 17, [Drawing.FontStyle]::Regular, [Drawing.GraphicsUnit]::Pixel)
$center = New-Object Drawing.StringFormat; $center.Alignment = 'Center'
$g.DrawString('App-Symbole im Retro-Sonnen-Stil', $head, (New-Object Drawing.SolidBrush((Color 'FFC38A'))), 30, 22)
function Fade($y1, $y2, $a, $b) { New-Object Drawing.Drawing2D.LinearGradientBrush((New-Object Drawing.PointF(0, $y1)), (New-Object Drawing.PointF(0, $y2)), (Color $a), (Color $b)) }
$tileColor = Color '121829'

for ($i = 0; $i -lt $apps.Count; $i++) {
    $x = 50 + ($i % 5) * $cw; $y = 80 + [Math]::Floor($i / 5) * 200
    $path = Round $x $y 150 150 36
    $g.FillPath((New-Object Drawing.SolidBrush($tileColor)), $path)
    $g.DrawPath((New-Object Drawing.Pen((Color 'FF8A5C' 90), 2)), $path)
    $state = $g.Save()
    if ($apps[$i] -eq 'PeakTV') {
        # Logo 8.2 ohne Schrift: Streifensonne, Berglinie, zwei Striche.
        $g.TranslateTransform($x + 75, $y + 12); $g.ScaleTransform(0.62, 0.62)
        $g.FillPie((Fade 0 140 'FFD35C' 'FF5E62'), -85, 20, 170, 170, 180, 180)
        $gap = New-Object Drawing.SolidBrush($tileColor)
        foreach ($s in @(@(58,4),@(72,6),@(87,8),@(103,9))) { $g.FillRectangle($gap, -90, $s[0], 180, $s[1]) }
        $g.FillPolygon($gap, (Pts -112,112, -40,56, -8,88, 28,62, 112,112))
        $line = New-Object Drawing.Pen((Fade 40 130 'FFD35C' 'FF5E62'), [float]9); $line.StartCap='Round'; $line.EndCap='Round'; $line.LineJoin='Round'
        $g.DrawLines($line, (Pts -105,112, -90,112, -40,56, -8,88, 28,62, 90,112, 105,112))
        $a = New-Object Drawing.Pen((Color 'FF5E62'), [float]9); $a.StartCap='Round'; $a.EndCap='Round'
        $g.DrawLine($a, -72,136, 72,136); $g.DrawLine($a, -38,158, 38,158)
    } else {
        # Gleiche Farben, Zeichen als Verlauf, unten zwei Horizontstriche wie im Logo.
        $g.TranslateTransform($x + 21, $y + 8); $g.ScaleTransform(1.08, 1.08)
        Glyph $g $apps[$i] (Fade 15 85 'FFD35C' 'FF5E62')
        $g.Restore($state); $state = $g.Save()
        $a = New-Object Drawing.Pen((Color 'FF5E62'), [float]4); $a.StartCap='Round'; $a.EndCap='Round'
        $b = New-Object Drawing.Pen((Color 'FF5E62' 130), [float]3); $b.StartCap='Round'; $b.EndCap='Round'
        $g.DrawLine($a, $x+38, $y+118, $x+112, $y+118); $g.DrawLine($b, $x+55, $y+131, $x+95, $y+131)
    }
    $g.Restore($state)
    $g.DrawString($apps[$i], $small, $soft, (New-Object Drawing.RectangleF(($x-20), ($y+158), 190, 26)), $center)
}
$out = Join-Path $PSScriptRoot 'logo-retro.png'
$bmp.Save($out, [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose()
"gespeichert: $out"
