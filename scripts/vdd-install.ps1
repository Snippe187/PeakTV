# Installiert den virtuellen Monitor (muss als Administrator laufen).
# Entfernen: dasselbe Skript mit -Remove
param([switch]$Remove)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$files = Join-Path $root 'tools\vdd-dl\signed\files'
$log = Join-Path $root 'tools\vdd-dl\install.log'
"Start $(Get-Date)  Remove=$Remove" | Out-File $log -Encoding utf8
function Write-Log($t) { $t | Out-File $log -Append -Encoding utf8; Write-Host $t }

function Get-Vdd { Get-PnpDevice -Class Display -ErrorAction SilentlyContinue | Where-Object { (Get-PnpDeviceProperty -InstanceId $_.InstanceId -KeyName DEVPKEY_Device_HardwareIds).Data -contains 'Root\MttVDD' } }

try {
    if ($Remove) {
        foreach ($d in @(Get-Vdd)) {
            $inf = (Get-PnpDeviceProperty -InstanceId $d.InstanceId -KeyName DEVPKEY_Device_DriverInfPath).Data
            Write-Log (pnputil /remove-device $d.InstanceId | Out-String)
            if ($inf -like 'oem*.inf') { Write-Log (pnputil /delete-driver $inf /uninstall | Out-String) }
        }
        Write-Log 'FERTIG entfernt'
        return
    }

    if (Get-Vdd) { Write-Log 'FERTIG war schon installiert'; return }
    foreach ($n in 'MttVDD.dll', 'mttvdd.cat') {
        $s = Get-AuthenticodeSignature (Join-Path $files $n)
        if ($s.Status -ne 'Valid' -or $s.SignerCertificate.Subject -notlike 'CN=SignPath Foundation*') { throw "Signatur von $n passt nicht" }
    }

    # Ohne frischen Wiederherstellungspunkt wird nichts installiert.
    $name = "Vor PeakTV Monitor-Treiber $(Get-Date -Format 'dd.MM. HH:mm')"
    Checkpoint-Computer -Description $name -RestorePointType DEVICE_DRIVER_INSTALL -WarningAction SilentlyContinue
    if (-not (Get-ComputerRestorePoint | Where-Object Description -eq $name)) {
        throw 'KEIN-WIEDERHERSTELLUNGSPUNKT: Windows hat keinen neuen angelegt (Computerschutz aus oder schon einer in den letzten 24 h)'
    }
    Write-Log "Wiederherstellungspunkt: $name"

    if (-not (Test-Path C:\VirtualDisplayDriver)) {
        New-Item -ItemType Directory C:\VirtualDisplayDriver | Out-Null
        Copy-Item (Join-Path $files 'vdd_settings.xml') C:\VirtualDisplayDriver\
    }

    # Ein "Root"-Geraet muss erst angelegt werden (entspricht "Legacyhardware hinzufuegen").
    Add-Type -TypeDefinition @'
using System;
using System.ComponentModel;
using System.Runtime.InteropServices;
using System.Text;
public static class RootDevice {
    [StructLayout(LayoutKind.Sequential)] struct DevInfo { public int Size; public Guid Class; public int Inst; public IntPtr Reserved; }
    [DllImport("setupapi.dll", SetLastError=true, CharSet=CharSet.Unicode)] static extern bool SetupDiGetINFClass(string inf, out Guid g, StringBuilder name, int len, IntPtr req);
    [DllImport("setupapi.dll", SetLastError=true)] static extern IntPtr SetupDiCreateDeviceInfoList(ref Guid g, IntPtr hwnd);
    [DllImport("setupapi.dll", SetLastError=true, CharSet=CharSet.Unicode)] static extern bool SetupDiCreateDeviceInfo(IntPtr set, string name, ref Guid g, string desc, IntPtr hwnd, int flags, ref DevInfo d);
    [DllImport("setupapi.dll", SetLastError=true, CharSet=CharSet.Unicode)] static extern bool SetupDiSetDeviceRegistryProperty(IntPtr set, ref DevInfo d, int prop, byte[] buf, int len);
    [DllImport("setupapi.dll", SetLastError=true)] static extern bool SetupDiCallClassInstaller(int function, IntPtr set, ref DevInfo d);
    [DllImport("setupapi.dll")] static extern bool SetupDiDestroyDeviceInfoList(IntPtr set);
    [DllImport("newdev.dll", SetLastError=true, CharSet=CharSet.Unicode)] static extern bool UpdateDriverForPlugAndPlayDevices(IntPtr hwnd, string id, string inf, int flags, out bool reboot);
    static void Check(bool ok, string step) { if (!ok) throw new Exception(step + ": " + new Win32Exception(Marshal.GetLastWin32Error()).Message + " (0x" + Marshal.GetLastWin32Error().ToString("X") + ")"); }
    public static bool Install(string inf, string hardwareId) {
        Guid g; var name = new StringBuilder(64);
        Check(SetupDiGetINFClass(inf, out g, name, 64, IntPtr.Zero), "INF lesen");
        IntPtr set = SetupDiCreateDeviceInfoList(ref g, IntPtr.Zero);
        Check(set != new IntPtr(-1), "Liste");
        try {
            var d = new DevInfo(); d.Size = Marshal.SizeOf(typeof(DevInfo));
            Check(SetupDiCreateDeviceInfo(set, name.ToString(), ref g, null, IntPtr.Zero, 1, ref d), "Geraet anlegen");
            var id = Encoding.Unicode.GetBytes(hardwareId + "\0\0");
            Check(SetupDiSetDeviceRegistryProperty(set, ref d, 1, id, id.Length), "Hardware-ID");
            Check(SetupDiCallClassInstaller(0x19, set, ref d), "Registrieren");
            bool reboot;
            if (!UpdateDriverForPlugAndPlayDevices(IntPtr.Zero, hardwareId, inf, 1, out reboot)) {
                int error = Marshal.GetLastWin32Error();
                SetupDiCallClassInstaller(0x05, set, ref d); // leeres Geraet wieder entfernen
                throw new Exception("Treiber installieren: " + new Win32Exception(error).Message + " (0x" + error.ToString("X") + ")");
            }
            return reboot;
        } finally { SetupDiDestroyDeviceInfoList(set); }
    }
}
'@
    $reboot = [RootDevice]::Install((Join-Path $files 'MttVDD.inf'), 'Root\MttVDD')
    Start-Sleep -Seconds 3
    Write-Log (Get-Vdd | Format-List Status, FriendlyName, InstanceId, Problem | Out-String)
    Write-Log "FERTIG installiert, Neustart noetig: $reboot"
} catch {
    Write-Log "FEHLER: $($_.Exception.Message)"
}
