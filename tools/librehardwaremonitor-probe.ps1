<#
    Tries to load LibreHardwareMonitor with its dependencies preloaded, using a C#
    assembly resolver instead of a PowerShell script block.
#>
param([string]$OutputFile)

$ErrorActionPreference = 'Stop'
if (-not $OutputFile) {
    $OutputFile = if ($PSScriptRoot) { Join-Path $PSScriptRoot 'lhm-probe4.txt' } else { Join-Path $env:TEMP 'lhm-probe4.txt' }
}

$version = 'v0.9.6'
$root = Join-Path $env:TEMP 'lhm-probe'
$full = Join-Path $root 'full'
$minimal = Join-Path $root 'minimal'

function Write-Report([string]$text) {
    Write-Output $text
    Add-Content -Path $OutputFile -Value $text -Encoding UTF8
}

if (Test-Path $OutputFile) { Remove-Item $OutputFile -Force }

$admin = ([Security.Principal.WindowsPrincipal] [Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole]::Administrator)
Write-Report ("Administrator   : " + $admin)

# Download if needed
$mainDll = Join-Path $full 'LibreHardwareMonitorLib.dll'
if (-not (Test-Path $mainDll)) {
    New-Item -ItemType Directory -Force -Path $full | Out-Null
    $zip = Join-Path $root 'lhm.zip'
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -Uri "https://github.com/LibreHardwareMonitor/LibreHardwareMonitor/releases/download/$version/LibreHardwareMonitor.zip" -OutFile $zip -UseBasicParsing
    Expand-Archive -Path $zip -DestinationPath $full -Force
}

# Files downloaded with Expand-Archive can carry the "downloaded from internet" mark,
# which the CLR refuses to load
Get-ChildItem $full -Filter *.dll | Unblock-File -ErrorAction SilentlyContinue

$candidates = @(
    'LibreHardwareMonitorLib.dll',
    'DiskInfoToolkit.dll',
    'HidSharp.dll',
    'RAMSPDToolkit-NDD.dll',
    'BlackSharp.Core.dll',
    'System.Memory.dll',
    'System.Numerics.Vectors.dll',
    'System.Buffers.dll',
    'System.Runtime.CompilerServices.Unsafe.dll'
)

if (Test-Path $minimal) { Remove-Item $minimal -Recurse -Force }
New-Item -ItemType Directory -Force -Path $minimal | Out-Null
foreach ($name in $candidates) {
    Copy-Item (Join-Path $full $name) $minimal -Force
}

$size = (Get-ChildItem $minimal -Filter *.dll | Measure-Object -Property Length -Sum).Sum
Write-Report ("=== minimal set: " + (Get-ChildItem $minimal -Filter *.dll).Count + " files, " + [math]::Round($size / 1MB, 2) + " MB ===")

# A C# resolver: a PowerShell script block used as ResolveEventHandler may be invoked
# from a thread without a runspace, and then it silently returns nothing
$resolverSource = @"
using System;
using System.IO;
using System.Reflection;

public static class LhmAssemblyResolver
{
    public static string Directory;

    public static Assembly Resolve(object sender, ResolveEventArgs args)
    {
        try
        {
            string simpleName = new AssemblyName(args.Name).Name;
            string candidate = Path.Combine(Directory, simpleName + ".dll");
            if (File.Exists(candidate))
            {
                return Assembly.LoadFile(candidate);
            }
        }
        catch
        {
        }
        return null;
    }
}
"@
Add-Type -TypeDefinition $resolverSource -Language CSharp
[LhmAssemblyResolver]::Directory = $minimal
[AppDomain]::CurrentDomain.add_AssemblyResolve([ResolveEventHandler][LhmAssemblyResolver]::Resolve)

# Preload in dependency order: once an assembly is in the domain the binder finds it
$preloadOrder = @('System.Runtime.CompilerServices.Unsafe.dll', 'System.Buffers.dll',
                  'System.Numerics.Vectors.dll', 'System.Threading.Tasks.Extensions.dll',
                  'System.Memory.dll')
foreach ($name in $preloadOrder) {
    $path = Join-Path $minimal $name
    if (Test-Path $path) {
        try {
            $loaded = [System.Reflection.Assembly]::LoadFile($path)
            Write-Report ("  preloaded: " + $name + " " + $loaded.GetName().Version)
        } catch {
            Write-Report ("  FAILED preload: " + $name + " - " + $_.Exception.Message)
        }
    }
}

function Write-Hardware($hw, [int]$level) {
    $pad = ' ' * ($level * 2)
    $hw.Update()
    Write-Report ("{0}HardwareType: {1} | Name: {2} | Identifier: {3}" -f $pad, $hw.HardwareType, $hw.Name, $hw.Identifier)
    foreach ($sensor in $hw.Sensors) {
        Write-Report ("{0}  SensorType: {1} | Name: {2} | Identifier: {3} | Value: {4}" -f `
            $pad, $sensor.SensorType, $sensor.Name, $sensor.Identifier, $sensor.Value)
    }
    foreach ($sub in $hw.SubHardware) { Write-Hardware $sub ($level + 1) }
}

try {
    $library = [System.Reflection.Assembly]::LoadFile((Join-Path $minimal 'LibreHardwareMonitorLib.dll'))
    Write-Report ("Library loaded  : " + $library.GetName().Version)

    $computer = New-Object LibreHardwareMonitor.Hardware.Computer
    foreach ($name in @('IsCpuEnabled', 'IsGpuEnabled', 'IsMemoryEnabled', 'IsMotherboardEnabled',
                        'IsControllerEnabled', 'IsStorageEnabled', 'IsNetworkEnabled', 'IsPsuEnabled', 'IsBatteryEnabled')) {
        if ($computer.PSObject.Properties[$name]) { $computer.$name = $true }
    }

    $computer.Open()
    Write-Report "Open()          : OK"
    Write-Report ""
    Write-Report "=== hardware ==="
    foreach ($hw in $computer.Hardware) { Write-Hardware $hw 0 }
    $computer.Close()
    Write-Report ""
    Write-Report "=== RESULT: the minimal set works ==="
} catch {
    Write-Report "Open()          : FAILED"
    Write-Report ("Error           : " + $_.Exception.Message)
    if ($_.Exception.InnerException) { Write-Report ("Inner           : " + $_.Exception.InnerException.Message) }
    $fusion = $_.Exception.FusionLog
    if (-not $fusion -and $_.Exception.InnerException) { $fusion = $_.Exception.InnerException.FusionLog }
    if ($fusion) {
        Write-Report ""
        Write-Report "=== fusion log ==="
        Write-Report $fusion
    }
    Write-Report ""
    Write-Report "=== RESULT: still failing, see the error above ==="
}

Write-Report ""
Write-Report ("Report saved to: " + $OutputFile)
