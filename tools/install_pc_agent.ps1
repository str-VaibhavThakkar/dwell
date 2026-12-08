# Installs the Dwell PC agent to start at Windows login (per-user, no admin needed).
# Usage:  powershell -ExecutionPolicy Bypass -File tools\install_pc_agent.ps1 -Phone 192.168.1.20 -Token <token>
#         add -Uninstall to remove it.
param(
    [string]$Phone,
    [string]$Token,
    [int]$Port = 8000,
    [switch]$Uninstall
)
$ErrorActionPreference = "Stop"
$startup = [Environment]::GetFolderPath("Startup")
$lnk = Join-Path $startup "Dwell PC Agent.lnk"

if ($Uninstall) {
    if (Test-Path $lnk) { Remove-Item $lnk; Write-Host "Removed $lnk" } else { Write-Host "Not installed." }
    [Environment]::SetEnvironmentVariable("DWELL_TOKEN", $null, "User")
    [Environment]::SetEnvironmentVariable("DWELL_PHONE", $null, "User")
    [Environment]::SetEnvironmentVariable("DWELL_PORT", $null, "User")
    exit 0
}
if (-not $Phone -or -not $Token) { throw "Pass -Phone <dock ip> and -Token <token> (shown on the dock's Telemetry page)." }

$agent = Join-Path $PSScriptRoot "pc_agent.py"
$pyw = (Get-Command pythonw.exe -ErrorAction SilentlyContinue).Source
if (-not $pyw) { throw "pythonw.exe not found on PATH. Install Python 3 first." }
$py = Join-Path (Split-Path $pyw) "python.exe"

Write-Host "Installing dependencies..."
& $py -m pip install --user -q -r (Join-Path $PSScriptRoot "requirements-pc-agent.txt")

# Token goes in a user env var, not the shortcut, so it isn't visible in the process command line.
[Environment]::SetEnvironmentVariable("DWELL_PHONE", $Phone, "User")
[Environment]::SetEnvironmentVariable("DWELL_TOKEN", $Token, "User")
[Environment]::SetEnvironmentVariable("DWELL_PORT", "$Port", "User")

$sh = (New-Object -ComObject WScript.Shell).CreateShortcut($lnk)
$sh.TargetPath = $pyw
$sh.Arguments = "`"$agent`""
$sh.WorkingDirectory = $PSScriptRoot
$sh.Save()
Write-Host "Installed: $lnk"

$env:DWELL_PHONE = $Phone; $env:DWELL_TOKEN = $Token; $env:DWELL_PORT = "$Port"
Start-Process -FilePath $pyw -ArgumentList "`"$agent`"" -WorkingDirectory $PSScriptRoot
Write-Host "Agent started. PC stats should appear on the dock within a few seconds."
