<#
    klock installer for Windows.

        irm https://raw.githubusercontent.com/NoOneWasTaken/klock/main/installScripts/install.ps1 | iex

    Installs the latest release binary to C:\Program Files\klock, adds it to the machine
    PATH, rolls back to the previous binary if anything fails, and finishes by running
    `klock init` to create %USERPROFILE%\.klock.

    Run from an elevated PowerShell session (Program Files and the machine PATH both
    require it).
#>

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'

$repo = 'NoOneWasTaken/klock'
$asset = 'klock-windows-x64.exe'
$installPath = Join-Path $env:ProgramFiles 'klock'
$exePath = Join-Path $installPath 'klock.exe'
$workDir = Join-Path $env:TEMP "klock-install-$([guid]::NewGuid().ToString('N') )"
$downloadPath = Join-Path $workDir 'klock.exe'
$backupPath = Join-Path $workDir 'klock.bak.exe'

$script:installed = $false
$script:hadBackup = $false

function Write-Info
{
    param([string]$Message) Write-Host "[klock] $Message" -ForegroundColor Cyan
}
function Write-Ok
{
    param([string]$Message) Write-Host "[klock] $Message" -ForegroundColor Green
}
function Write-Warn
{
    param([string]$Message) Write-Host "[klock] $Message" -ForegroundColor Yellow
}
function Write-Err
{
    param([string]$Message) Write-Host "[error] $Message" -ForegroundColor Red
}

function Remove-WorkDir
{
    if (Test-Path $workDir)
    {
        Remove-Item -Recurse -Force $workDir -ErrorAction SilentlyContinue
    }
}

function Invoke-Rollback
{
    param([string]$Reason)

    if ($Reason)
    {
        Write-Err $Reason
    }
    Write-Warn 'Install failed. Rolling back...'

    if ($script:hadBackup -and (Test-Path $backupPath))
    {
        New-Item -ItemType Directory -Force -Path $installPath | Out-Null
        Copy-Item $backupPath $exePath -Force
        Write-Warn 'Restored the previous version.'
    }
    elseif ($script:installed)
    {
        Remove-Item -Force $exePath -ErrorAction SilentlyContinue
        Write-Warn 'No previous version to restore. Removed the partial install.'
    }
    else
    {
        Write-Warn 'Nothing was installed. Leaving the system as it was.'
    }

    Remove-WorkDir
    exit 1
}

# ---------------------------------------------------------------- pre-flight

$identity = [Security.Principal.WindowsIdentity]::GetCurrent()
if (-not ([Security.Principal.WindowsPrincipal]$identity).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator))
{
    Write-Err 'This installer needs an elevated PowerShell session.'
    Write-Err 'Right-click PowerShell, choose "Run as administrator", and try again.'
    exit 1
}

$arch = $env:PROCESSOR_ARCHITECTURE
if ($arch -ne 'AMD64')
{
    Write-Err "No prebuilt binary for $arch."
    Write-Err "Releases cover x64 Windows; build from source for anything else:"
    Write-Err "  https://github.com/$repo#build-from-source"
    exit 1
}

New-Item -ItemType Directory -Force -Path $workDir | Out-Null

if (Test-Path $exePath)
{
    Copy-Item $exePath $backupPath -Force
    $script:hadBackup = $true
    Write-Info "Backed up the existing install at $exePath."
}

# ---------------------------------------------------------------- install

try
{
    Write-Info "Downloading the latest release ($asset)..."
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -Uri "https://github.com/$repo/releases/latest/download/$asset" `
                      -OutFile $downloadPath -UseBasicParsing

    if (-not (Test-Path $downloadPath) -or (Get-Item $downloadPath).Length -eq 0)
    {
        Invoke-Rollback 'Downloaded file is empty.'
    }

    Write-Info "Installing to $exePath..."
    New-Item -ItemType Directory -Force -Path $installPath | Out-Null
    Move-Item $downloadPath $exePath -Force
    $script:installed = $true

    Write-Info 'Adding klock to the machine PATH...'
    $machinePath = [Environment]::GetEnvironmentVariable('Path', 'Machine')
    $entries = $machinePath -split ';' | Where-Object { $_ -ne '' }
    if ($entries -notcontains $installPath)
    {
        [Environment]::SetEnvironmentVariable('Path',"$machinePath;$installPath".Replace(';;', ';'), 'Machine')
    }
    # The PATH edit only reaches new sessions, so this one gets it by hand -- `klock init`
    # below still has to run.
    if (($env:Path -split ';') -notcontains $installPath)
    {
        $env:Path = "$env:Path;$installPath"
    }

    Write-Info 'Verifying...'
    $versionOutput = (& $exePath --version) -join ' '
    if ($LASTEXITCODE -ne 0)
    {
        Invoke-Rollback "The installed binary exited with code $LASTEXITCODE."
    }
}
catch
{
    Invoke-Rollback $_.Exception.Message
}

# Past this point the binary is known good; an init failure is a fixable setup problem,
# not a reason to tear the install back out.
Remove-WorkDir
Write-Ok "Installed $versionOutput"

# ---------------------------------------------------------------- first-run setup

Write-Info 'Setting up %USERPROFILE%\.klock...'
& $exePath init
if ($LASTEXITCODE -ne 0)
{
    Write-Host ''
    Write-Warn 'klock is installed, but setup did not complete.'
    Write-Warn 'Run "klock doctor" to see what is missing, then "klock init" again.'
    exit 1
}

Write-Host ''
Write-Ok 'Done. Open a new terminal and run "klock" to open your vault.'
