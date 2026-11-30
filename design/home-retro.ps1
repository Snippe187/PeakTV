# Entwurf Startbildschirm im Retro-Look (design\home-retro.png). Masse wie auf der Box.
# -YouTubeShot: Bildschirmfoto der Box, aus dem das originale YouTube-Symbol ausgeschnitten wird.
param([Parameter(Mandatory = $true)][string]$YouTubeShot)
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'

function C($hex, $a = 255) { [Drawing.Color]::FromArgb($a, [Convert]::ToInt32($hex.Substring(0,2),16), [Convert]::ToInt32($hex.Substring(2,2),16), [Convert]::ToInt32($hex.Substring(4,2),16)) }
function Solid($hex, $a = 255) { New-Object Drawing.SolidBrush((C $hex $a)) }
function Pts([float[]]$v) { $l = for ($i=0; $i -lt $v.Length; $i+=2) { New-Object Drawing.PointF($v[$i], $v[$i+1]) }; ,([Drawing.PointF[]]$l) }
function Fade($y1, $y2, $a, $b, $aa = 255, $ba = 255) { New-Object Drawing.Drawing2D.LinearGradientBrush((New-Object Drawing.PointF(0, [float]$y1)), (New-Object Drawing.PointF(0, [float]$y2)), (C $a $aa), (C $b $ba)) }
function RoundPen($brush, $w) { $p = New-Object Drawing.Pen($brush, [float]$w); $p.StartCap='Round'; $p.EndCap='Round'; $p.LineJoin='Round'; $p }
function Round($x,$y,$w,$h,$r) { $p = New-Object Drawing.Drawing2D.GraphicsPath; $d=2*$r; $p.AddArc($x,$y,$d,$d,180,90); $p.AddArc($x+$w-$d,$y,$d,$d,270,90); $p.AddArc($x+$w-$d,$y+$h-$d,$d,$d,0,90); $p.AddArc($x,$y+$h-$d,$d,$d,90,90); $p.CloseFigure(); $p }
function Label($t, $x, $y, $w, $size, $brush, $align = 'Near', $style = 'Regular') {
    $f = New-Object Drawing.Font('Segoe UI', [float]$size, [Drawing.FontStyle]$style, [Drawing.GraphicsUnit]::Pixel)
    $s = New-Object Drawing.StringFormat; $s.Alignment = $align
    $g.DrawString($t, $f, $brush, (New-Object Drawing.RectangleF([float]$x, [float]$y, [float]$w, [float]($size * 1.5))), $s)
}

$root = Split-Path $PSScriptRoot -Parent
$icons = Join-Path $root 'launcher\src\main\res\drawable-nodpi'
$shot = New-Object Drawing.Bitmap($YouTubeShot)

$bmp = New-Object Drawing.Bitmap(1920, 1080)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAlias'; $g.InterpolationMode = 'HighQualityBicubic'
$g.FillRectangle((Fade 0 1010 '000000' '0E0A16'), 0, 0, 1920, 1010)

# Wellen bleiben (laufen wie bisher), jetzt in den Abendfarben
foreach ($w in @(@(760, 60, 'FF8A5C', 22, 0.0), @(850, 50, 'FF5E62', 28, 2.1), @(925, 38, '9A3F6E', 55, 4.0))) {
    $p = for ($x = 0; $x -le 1920; $x += 24) { $x; $w[0] + $w[1] * [Math]::Sin($x / 300.0 + $w[4]) }
    $g.FillPolygon((Solid $w[2] $w[3]), (Pts ([float[]](@($p) + @(1920, 1010, 0, 1010)))))
}

# Kopfzeile: kleines Logo, Profil, Knoepfe, Wetter/Datum/Uhr
$logo = New-Object Drawing.Bitmap((Join-Path $icons 'ic_peaktv.png'))
$g.DrawImage($logo, 36, 22, 96, 96)
Label 'Alex' 138 44 300 34 (Solid 'FFFFFF') 'Near' 'Bold'
foreach ($b in @(@(687, 281, 'Kontrollzentrum'), @(986, 247, 'Einstellungen'))) {
    $g.FillPath((Solid '121829'), (Round $b[0] 24 $b[1] 83 24)); $g.DrawPath((New-Object Drawing.Pen((C 'FF8A5C' 120), [float]2)), (Round $b[0] 24 $b[1] 83 24))
    Label $b[2] $b[0] 45 $b[1] 29 (Solid 'FFFFFF') 'Center'
}
Label ([string][char]0x2601 + '  1' + [char]0xB0 + 'C    Mo., 30. Nov.') 1130 30 610 30 (Solid 'FFC38A') 'Far'
Label '18:06' 1750 22 140 44 (Solid 'FFFFFF') 'Far' 'Bold'

function Section($t, $y) {
    Label $t 48 $y 600 22 (Solid 'FFC38A') 'Near' 'Bold'
    $g.DrawLine((RoundPen (Solid 'FF5E62' 90) 2), 330, ($y + 17), 1872, ($y + 17))
}
function Tile($x, $y, $name, $icon, $focus) {
    $r = if ($focus) { Round ($x - 11) ($y - 10) 202 182 28 } else { Round $x $y 180 162 27 }
    if ($focus) { foreach ($k in 3,2,1) { $g.DrawPath((New-Object Drawing.Pen((C 'FF8A5C' (60 - $k * 15)), [float]($k * 8))), $r) } }
    $g.FillPath((Solid '121829' $(if ($focus) { 255 } else { 215 })), $r)
    if ($focus) { $g.DrawPath((New-Object Drawing.Pen((Fade ($y - 12) ($y + 175) 'FFD35C' 'FF5E62'), [float]6)), $r) }
    else { $g.DrawPath((New-Object Drawing.Pen((C 'FF8A5C' 55), [float]2)), $r) }
    if ($icon -eq 'youtube') {
        # Nur die rote Flaeche uebernehmen, ohne den alten Kachelhintergrund
        $st = $g.Save(); $g.SetClip((Round ($x + 46) ($y + 43) 87 61 15))
        $g.DrawImage($shot, (New-Object Drawing.Rectangle(($x + 46), ($y + 43), 87, 61)), (New-Object Drawing.Rectangle(709, 223, 87, 61)), [Drawing.GraphicsUnit]::Pixel); $g.Restore($st)
    }
    else { $i = New-Object Drawing.Bitmap((Join-Path $icons "ic_$icon.png")); $g.DrawImage($i, ($x + 42), ($y + 26), 96, 96); $i.Dispose() }
    Label $name $x ($y + 118) 180 21 (Solid $(if ($focus) { 'FFFFFF' } else { 'D5DAEA' })) 'Center'
}

Section 'ZULETZT GENUTZT' 130
$recent = @(@('PeakTV Cast','cast'), @('Miracast','miracast'), @('SettingsMbox','settings'), @('YouTube','youtube'), @('MX Player','mxplayer'))
for ($i = 0; $i -lt $recent.Count; $i++) { Tile (60 + 201 * $i) 179 $recent[$i][0] $recent[$i][1] $false }
Section 'MEINE APPS' 380
$apps = @(@('IPTV','iptv'), @('Kodi','kodi'), @('Miracast','miracast'), @('MX Player','mxplayer'), @('PeakTV Cast','cast'), @('Play Store','playstore'), @('SmartTube','smarttube'), @('YouTube','youtube'), @('Versteckte Apps','hidden'))
for ($i = $apps.Count - 1; $i -ge 0; $i--) { Tile (60 + 303 * ($i % 6)) (434 + 183 * [Math]::Floor($i / 6)) $apps[$i][0] $apps[$i][1] ($i -eq 0) }

$g.FillRectangle((Solid '000000'), 0, 1008, 1920, 72)
$out = Join-Path $PSScriptRoot 'home-retro.png'
$bmp.Save($out, [Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose(); $shot.Dispose()
"gespeichert: $out"
