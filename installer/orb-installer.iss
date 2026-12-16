; Inno Setup 6 Script untuk Orb (Windows Assistive Touch Utility)
; Membungkus aplikasi native Orb.exe + mini Java runtime + auto-admin Task Scheduler
; + Uninstaller resmi Windows menjadi satu file installer dist\OrbSetup-1.0.0.exe.

#define MyAppName "Orb"
#define MyAppVersion "1.0.0"
#define MyAppPublisher "Orb Team UPNVJ"
#define MyAppExeName "Orb.exe"
#define MyTaskName "OrbAutoStart"

[Setup]
AppId={{7E8E6F21-8C9A-4D4B-9D31-5B4A3C1E2F90}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} {#MyAppVersion}
AppPublisher={#MyAppPublisher}
DefaultDirName={autopf}\{#MyAppName}
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=yes
AllowNoIcons=yes
PrivilegesRequired=admin
OutputDir=..\dist
OutputBaseFilename=OrbSetup-{#MyAppVersion}
SetupIconFile=..\src\main\resources\icons\orb.ico
UninstallDisplayIcon={app}\{#MyAppExeName}
UninstallDisplayName={#MyAppName}
Compression=lzma2/ultra64
SolidCompression=yes
WizardStyle=modern dynamic
WizardImageFile=wizard-banner-light.png
WizardImageFileDynamicDark=wizard-banner-dark.png
WizardSmallImageFile=..\src\main\resources\icons\orb-icon.png
WizardImageStretch=yes
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
CloseApplications=yes
RestartApplications=no

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; GroupDescription: "Shortcuts:"
Name: "startmenuicon"; Description: "Create a Start Menu shortcut"; GroupDescription: "Shortcuts:"
Name: "autostart"; Description: "Start {#MyAppName} automatically as Administrator when Windows starts"; GroupDescription: "Startup:"

[Files]
Source: "..\target\app-image\Orb\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; IconFilename: "{app}\{#MyAppExeName}"; Tasks: startmenuicon
Name: "{group}\Uninstall {#MyAppName}"; Filename: "{uninstallexe}"; Tasks: startmenuicon
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; IconFilename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Registry]
; Bersihkan juga entry Run non-admin saat uninstall jika user pernah mengganti mode startup di Settings
Root: HKCU; Subkey: "Software\Microsoft\Windows\CurrentVersion\Run"; ValueType: none; ValueName: "{#MyAppName}"; Flags: uninsdeletevalue

[Run]
; Daftarkan Windows Scheduled Task (ONLOGON + HIGHEST) agar Orb otomatis jalan sebagai Administrator saat boot tanpa popup UAC
Filename: "schtasks.exe"; Parameters: "/Create /F /SC ONLOGON /RL HIGHEST /TN ""{#MyTaskName}"" /TR ""\""{app}\{#MyAppExeName}\"""""; Flags: runhidden; Tasks: autostart
Filename: "{app}\{#MyAppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(MyAppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent

[UninstallRun]
Filename: "taskkill"; Parameters: "/F /IM {#MyAppExeName}"; Flags: runhidden; RunOnceId: "KillOrbBeforeUninstall"
Filename: "schtasks.exe"; Parameters: "/Delete /TN ""{#MyTaskName}"" /F"; Flags: runhidden; RunOnceId: "DeleteOrbAutoStartTask"
