param(
    [switch]$Preview
)

$ErrorActionPreference = 'Stop'
$appDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$scriptPath = $MyInvocation.MyCommand.Path

if ([System.Threading.Thread]::CurrentThread.ApartmentState -ne [System.Threading.ApartmentState]::STA) {
    $argList = @('-NoProfile', '-ExecutionPolicy', 'Bypass', '-WindowStyle', 'Hidden', '-STA', '-File', "`"$scriptPath`"")
    if ($Preview) { $argList += '-Preview' }
    Start-Process -FilePath "$PSHOME\powershell.exe" -ArgumentList $argList -WindowStyle Hidden
    exit 0
}

if (-not $Preview) {
    # Gracefully signal any previous instance to close so it releases WebView2 & tray icon
    $sig = $null
    if ([System.Threading.EventWaitHandle]::TryOpenExisting('Local\OnePieceGear5Wallpaper_ExitSignal', [ref]$sig)) {
        try {
            $sig.Set() | Out-Null
            Start-Sleep -Milliseconds 900
        } finally {
            $sig.Dispose()
        }
    }

    # Fallback: if an older v1 instance without ExitSignal is still running, stop it cleanly
    $others = Get-CimInstance Win32_Process -Filter "Name = 'powershell.exe'" -ErrorAction SilentlyContinue |
        Where-Object { $_.ProcessId -ne $PID -and $_.CommandLine -like '*Start-Wallpaper.ps1*' -and $_.CommandLine -notlike '*-Preview*' }
    foreach ($proc in $others) {
        Stop-Process -Id $proc.ProcessId -Force -ErrorAction SilentlyContinue
        $stoppedAny = $true
    }
    if ($stoppedAny) {
        Start-Sleep -Milliseconds 600
    }
}

$coreDll = Join-Path $appDir 'Microsoft.Web.WebView2.Core.dll'
$wfDll = Join-Path $appDir 'Microsoft.Web.WebView2.WinForms.dll'
$codePath = Join-Path $appDir 'src\Program.cs'

Add-Type -Path $coreDll
Add-Type -Path $wfDll

$code = [System.IO.File]::ReadAllText($codePath)
$refs = @(
    'System.dll',
    'System.Drawing.dll',
    'System.Windows.Forms.dll',
    $coreDll,
    $wfDll
)

Add-Type -TypeDefinition $code -ReferencedAssemblies $refs -Language CSharp
[OnePieceWallpaper.Program]::Run($appDir, $scriptPath, [bool]$Preview)
