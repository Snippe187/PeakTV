# Exportiert als Android-Icons: App-Symbole im Retro-Sonnen-Stil passend zu Logo 8.2 (designogo-retro.png).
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
$apps = 'PeakTV','PeakTV Cast','IPTV','Play Store','MX Player','Kodi','SmartTube','Miracast','Einstellungen','Versteckt'
function Fade($y1, $y2, $a, $b) { New-Object Drawing.Drawing2D.LinearGradientBrush((New-Object Drawing.PointF(0, $y1)), (New-Object Drawing.PointF(0, $y2)), (Color $a), (Color $b)) }
$tileColor = Color '121829'
$files = 'peaktv','cast','iptv','playstore','mxplayer','kodi','smarttube','miracast','settings','hidden'
$root = Split-Path $PSScriptRoot -Parent
$launcher = Join-Path $root 'launcher/src/main/res/drawable-nodpi'
$cast = Join-Path $root 'cast/src/main/res/drawable-nodpi'
New-Item -ItemType Directory -Force $launcher, $cast | Out-Null
# $framed = $true: mit eigener Kachel (nur als App-Symbol in Android-Listen). Sonst ohne Rahmen fuer die PeakTV-Kacheln.
function Render($i, $framed, $target) {
    $bmp = New-Object Drawing.Bitmap(192, 192)
    $g = [Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = 'AntiAlias'; $g.PixelOffsetMode = 'HighQuality'
    $x = 1.5; $y = 1.5
    if ($framed) {
        $g.TranslateTransform(12, 0); $g.ScaleTransform([float](168 / 153), [float](168 / 153))
        $path = Round $x $y 150 150 36
        $g.FillPath((New-Object Drawing.SolidBrush($tileColor)), $path)
        $g.DrawPath((New-Object Drawing.Pen((Color 'FF8A5C' 90), 2)), $path)
    } elseif ($apps[$i] -eq 'PeakTV') {
        $g.TranslateTransform(96, 96); $g.ScaleTransform(1.25, 1.25); $g.TranslateTransform(-($x + 75), -($y + 68))
    } else {
        # Ohne Kachel darf das Zeichen groesser sein
        $g.TranslateTransform(96, 96); $g.ScaleTransform(1.62, 1.62); $g.TranslateTransform(-($x + 75), -($y + 79))
    }
    $state = $g.Save()
    if ($apps[$i] -eq 'PeakTV') {
        # Logo 8.2 ohne Schrift: Streifensonne, Berglinie, zwei Striche.
        $g.TranslateTransform($x + 75, $y + 12); $g.ScaleTransform(0.62, 0.62)
        $g.FillPie((Fade 0 140 'FFD35C' 'FF5E62'), -85, 20, 170, 170, 180, 180)
        # Ohne Kachel werden die Streifen wirklich durchsichtig ausgeschnitten
        if ($framed) { $gap = New-Object Drawing.SolidBrush($tileColor) }
        else { $gap = New-Object Drawing.SolidBrush([Drawing.Color]::FromArgb(0, 0, 0, 0)); $g.CompositingMode = 'SourceCopy' }
        foreach ($s in @(@(58,4),@(72,6),@(87,8),@(103,9))) { $g.FillRectangle($gap, -90, $s[0], 180, $s[1]) }
        $g.FillPolygon($gap, (Pts -112,112, -40,56, -8,88, 28,62, 112,112))
        $g.CompositingMode = 'SourceOver'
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
    $bmp.Save($target, [Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $bmp.Dispose()
}
for ($i = 0; $i -lt $apps.Count; $i++) {
    if ($files[$i] -eq 'peaktv') {
        Render $i $true (Join-Path $launcher 'ic_peaktv.png')
        Render $i $false (Join-Path $launcher 'ic_peaktv_plain.png')
    } else { Render $i $false (Join-Path $launcher "ic_$($files[$i]).png") }
    if ($files[$i] -eq 'cast') { Render $i $true (Join-Path $cast 'ic_cast.png') }
}
"fertig"
