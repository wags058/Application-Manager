@echo off
setlocal
cd /d "%~dp0"
set "RECORDS=data.example.json"
if exist data.json set "RECORDS=data.json"
set "UPDATE_KEY="
if exist modulus set "UPDATE_KEY=/resource:modulus,update-key"
"%WINDIR%\Microsoft.NET\Framework\v4.0.30319\csc.exe" /target:winexe /optimize+ /win32icon:app.ico /resource:%RECORDS%,records %UPDATE_KEY% /r:System.Runtime.Serialization.dll /r:System.Drawing.dll /r:System.Windows.Forms.dll /out:ApplicationManager.exe Manager.cs Desktop.cs Flags.cs
exit /b %errorlevel%
