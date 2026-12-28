# One-click HarmonyOS NEXT Release .hap builder for Windows
# Automatically builds in an ASCII temp folder (since DevEco hvigor rejects non-ASCII paths)
# and exports GameBox-3.2.0-HarmonyOS-unsigned.hap into harmonyos/outputs/
$ErrorActionPreference = 'Stop'

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$stage = Join-Path $env:TEMP 'GameBoxHarmonyBuild'
New-Item -ItemType Directory -Force -Path $stage | Out-Null

Write-Host "[1/3] Syncing HarmonyOS project to ASCII staging dir: $stage"
robocopy $scriptDir $stage /MIR /XD build .hvigor oh_modules outputs /NFL /NDL /NJH /NJS | Out-Null
if ($LASTEXITCODE -ge 8) { throw "robocopy failed with exit code $LASTEXITCODE" }

$devecoRoot = if (Test-Path 'D:\DevEco Studio') { 'D:\DevEco Studio' } else { 'C:\Program Files\Huawei\DevEco Studio' }
$env:DEVECO_SDK_HOME = "$devecoRoot\sdk"
$env:PATH = "$devecoRoot\tools\node;$devecoRoot\tools\ohpm\bin;$devecoRoot\tools\hvigor\bin;$env:PATH"

Write-Host "[2/3] Compiling ArkTS & packaging HarmonyOS NEXT Release .hap..."
Push-Location $stage
& "$devecoRoot\tools\hvigor\bin\hvigorw.bat" --mode module -p product=default -p buildMode=release assembleHap --no-daemon
$ec = $LASTEXITCODE
Pop-Location
if ($ec -ne 0) { throw "hvigor assembleHap failed with exit code $ec" }

$hap = Get-ChildItem "$stage\entry\build" -Recurse -Filter '*.hap' | Select-Object -First 1
$appJson = Get-Content -Raw -Encoding UTF8 (Join-Path $scriptDir 'AppScope\app.json5')
$ver = if ($appJson -match '"versionName"\s*:\s*"([^"]+)"') { $Matches[1] } else { '3.4.0' }
$outDir = Join-Path $scriptDir 'outputs'
New-Item -ItemType Directory -Force -Path $outDir | Out-Null
$outFile = Join-Path $outDir "GameBox-$ver-HarmonyOS-unsigned.hap"
Copy-Item $hap.FullName $outFile -Force
Write-Host "[3/3] Done! Exported: $outFile ($($hap.Length) bytes)"
