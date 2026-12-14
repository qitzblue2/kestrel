# Builds the Microsoft Store package (.msix) from a finished `tauri build`.
# The Store signs the package itself, so this one is unsigned.
#
#   ./make-msix.ps1 -Version 1.0.40 -Out Kestrel-Launcher.msix `
#       -IdentityName 12345Kestrel.KestrelLauncher -Publisher "CN=..." -PublisherDisplayName "Kestrel"
#
# The identity values come from Partner Center (Product management > Product identity). Without
# them a placeholder identity is used, which is fine for testing but not for the Store.
param(
	[Parameter(Mandatory = $true)][string]$Version,
	[Parameter(Mandatory = $true)][string]$Out,
	[string]$IdentityName = 'Kestrel.KestrelLauncher.Test',
	[string]$Publisher = 'CN=KestrelTest',
	[string]$PublisherDisplayName = 'Kestrel'
)
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
$root = Resolve-Path "$here/../../.."
$release = "$root/target/release"

# The Store wants four numbers with the last one 0: 1.0.40 becomes 1.0.40.0.
$parts = $Version.Split('.')
while ($parts.Count -lt 3) { $parts += '0' }
$msixVersion = "$($parts[0]).$($parts[1]).$($parts[2]).0"

$stage = Join-Path ([System.IO.Path]::GetTempPath()) "kestrel-msix-$([guid]::NewGuid())"
New-Item -ItemType Directory -Path "$stage/Assets" | Out-Null

$exe = "$release/Kestrel Launcher.exe"
if (-not (Test-Path $exe)) { $exe = "$release/theseus_gui.exe" }
Copy-Item $exe "$stage/Kestrel Launcher.exe"
# The Kestrel Menu jars the launcher installs into instances (Tauri resources sit next to the exe).
Copy-Item "$root/apps/app/kestrel-menu" "$stage/kestrel-menu" -Recurse

$icons = "$root/apps/app/icons"
Copy-Item "$icons/StoreLogo.png" "$stage/Assets/StoreLogo.png"
Copy-Item "$icons/Square150x150Logo.png" "$stage/Assets/Square150x150Logo.png"
Copy-Item "$icons/Square44x44Logo.png" "$stage/Assets/Square44x44Logo.png"

function Escape([string]$text) { [System.Security.SecurityElement]::Escape($text) }
$manifest = Get-Content "$here/AppxManifest.xml" -Raw
$manifest = $manifest.Replace('{{IDENTITY_NAME}}', (Escape $IdentityName)).
	Replace('{{PUBLISHER}}', (Escape $Publisher)).
	Replace('{{PUBLISHER_DISPLAY_NAME}}', (Escape $PublisherDisplayName)).
	Replace('{{VERSION}}', $msixVersion)
Set-Content -Path "$stage/AppxManifest.xml" -Value $manifest -Encoding UTF8

$makeappx = Get-ChildItem "${env:ProgramFiles(x86)}\Windows Kits\10\bin\*\x64\makeappx.exe" |
	Sort-Object FullName -Descending | Select-Object -First 1
if (-not $makeappx) { throw 'makeappx.exe was not found; install the Windows SDK.' }

& $makeappx.FullName pack /d $stage /p $Out /o
if ($LASTEXITCODE -ne 0) { throw "makeappx failed with exit code $LASTEXITCODE" }
Remove-Item $stage -Recurse -Force
Write-Host "Made $Out (version $msixVersion, identity $IdentityName)"
