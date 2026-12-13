; Windows installer for DexMate (Inno Setup 6).
; Build: iscc /DAppVersion=2.2.0 /DSourceDir=<repo>\dist\DexMate packaging\windows\dexmate.iss
; Add /DTestBuild for a side-by-side test installer (own AppId, folder and shortcuts) that never
; touches a real install. It still uses the same DexMateData folder unless DEXMATE_DATA_PATH is set.

#ifndef AppVersion
  #error Pass /DAppVersion=x.y.z
#endif
#ifndef SourceDir
  #error Pass /DSourceDir=<path to dist\DexMate>
#endif

#ifdef TestBuild
  #define MyAppId "{{8E0C5D7A-3B1F-4C2E-9A6D-DEC0DE210001}"
  #define MyAppName "DexMate Test"
  #define OutSuffix "-windows-test"
#else
  ; Same AppId as the upstream DexMate installer, so this upgrades an existing install
  #define MyAppId "{{F76DCB55-BB86-4281-B8DD-7589475A829D}"
  #define MyAppName "DexMate"
  #define OutSuffix "-windows"
#endif

[Setup]
AppId={#MyAppId}
AppName={#MyAppName}
AppVersion={#AppVersion}
AppVerName={#MyAppName} {#AppVersion}
AppPublisher=DexMate fork (mihaianon00)
AppPublisherURL=https://github.com/mihaianon00/DexMate
AppSupportURL=https://github.com/mihaianon00/DexMate
AppUpdatesURL=https://github.com/mihaianon00/DexMate/releases
DefaultDirName={localappdata}\Programs\{#MyAppName}
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputDir={#SourcePath}\..\..\dist
OutputBaseFilename=DexMate-Setup-{#AppVersion}{#OutSuffix}
SetupIconFile={#SourcePath}\..\..\version_1.0\US\mgdl\logo_ico.ico
UninstallDisplayIcon={app}\DexMate.exe
UninstallDisplayName={#MyAppName}
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
CloseApplications=yes
RestartApplications=no
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible

[Tasks]
Name: "startup"; Description: "Start {#MyAppName} when I sign in"; GroupDescription: "Start:"
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[InstallDelete]
; Files of an older version that the new one no longer ships
Type: filesandordirs; Name: "{app}\_internal"
; Inno never removes the shortcut of a task unticked on upgrade: do it here
Type: files; Name: "{userstartup}\{#MyAppName}.lnk"; Tasks: not startup

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\{#MyAppName}"; Filename: "{app}\DexMate.exe"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\DexMate.exe"; Tasks: desktopicon
Name: "{userstartup}\{#MyAppName}"; Filename: "{app}\DexMate.exe"; Tasks: startup

[Run]
Filename: "{app}\DexMate.exe"; Description: "{cm:LaunchProgram,{#MyAppName}}"; Flags: nowait postinstall skipifsilent

; Settings, history and the saved login live in %USERPROFILE%\DexMateData and are kept on uninstall.
