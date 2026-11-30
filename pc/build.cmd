@echo off
cd /d "%~dp0"
for /f tokens^=2^ delims^=^" %%v in ('findstr /c:"const string Version" PeakTVCast.cs') do set VER=%%v
C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe /nologo /codepage:65001 /target:winexe /optimize+ /out:PeakTVCast-%VER%.exe /r:System.Windows.Forms.dll /r:System.Drawing.dll /r:System.Core.dll PeakTVCast.cs
