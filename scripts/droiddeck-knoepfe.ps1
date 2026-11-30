# Legt fuer Droid Deck Verknuepfungen zum neuesten PeakTVCast und das Profil "PeakTV" mit drei Knoepfen an.
# Nach einer neuen PC-Version einfach noch einmal ausfuehren. Droid Deck wird dabei neu gestartet.
$ErrorActionPreference = 'Stop'
$projekt = Split-Path $PSScriptRoot -Parent
$exe = Get-ChildItem "$projekt\pc\PeakTVCast-V.*.exe" | Sort-Object { [int]($_.BaseName -replace '.*V\.', '') } | Select-Object -Last 1
$ziel = "$projekt\pc\droiddeck"
New-Item -ItemType Directory -Force $ziel | Out-Null

$knoepfe = @(
    @{ name = 'TV Spiegeln';  arg = '--spiegeln';  symbol = 'cast';              farbe = '#E65100' },
    @{ name = 'TV Erweitern'; arg = '--erweitern'; symbol = 'desktop_windows';   farbe = '#4A148C' },
    @{ name = 'TV Trennen';   arg = '--trennen';   symbol = 'stop_screen_share'; farbe = '#424242' }
)
$shell = New-Object -ComObject WScript.Shell
foreach ($k in $knoepfe) {
    $l = $shell.CreateShortcut("$ziel\$($k.name).lnk")
    $l.TargetPath = $exe.FullName; $l.Arguments = $k.arg; $l.WorkingDirectory = $exe.DirectoryName
    $l.Save()
}

$ordner = "$env:APPDATA\DroidDeck\Profiles"
$datei = "$ordner\peaktv.json"
$spalte = 0
$buttons = foreach ($k in $knoepfe) {
    [ordered]@{
        id = "peaktv$spalte"; row = 0; column = $spalte; label = $k.name; iconBase64 = $null; iconName = $k.symbol
        backgroundColor = $k.farbe; activeColor = $null; dynamicType = $null
        action = [ordered]@{ type = 'launch_app'; parameters = @{ path = "$ziel\$($k.name).lnk" } }
        longPressAction = $null; doubleTapAction = $null; toggle = $false; activeAction = $null; activeLabel = $null
        activeIconName = $null; activeIconBase64 = $null; dynamicParameters = $null; columnSpan = 1; rowSpan = 1
    }
    $spalte++
}
$profil = [ordered]@{ id = 'peaktv'; name = 'PeakTV'; rows = 3; columns = 4; isDefault = $false; buttons = @($buttons); autoSwitchApps = $null }

$programm = "$env:LOCALAPPDATA\DroidDeckPC\current\DroidDeck.exe"
$lief = Get-Process DroidDeck -ErrorAction SilentlyContinue
if ($lief) { $lief | Stop-Process -Force; $lief | Wait-Process -Timeout 10 -ErrorAction SilentlyContinue }
$sicherung = "$projekt\backup\droiddeck-profile-" + (Get-Date -Format 'yyyyMMdd-HHmmss')
Copy-Item $ordner $sicherung -Recurse
[IO.File]::WriteAllText($datei, ($profil | ConvertTo-Json -Depth 6), (New-Object Text.UTF8Encoding($false)))
if ($lief) { Start-Process $programm }
"Programm: $($exe.Name)  |  Profil: $datei  |  Sicherung: $sicherung"
