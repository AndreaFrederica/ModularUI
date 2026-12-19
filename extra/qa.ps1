param(
    [ValidateSet('1.7.10','1.20.1')][string]$Target,
    [switch]$World,
    [string]$Prism = "$env:LOCALAPPDATA/Programs/PrismLauncher/prismlauncher.exe",
    [string]$Instances = "$env:APPDATA/PrismLauncher/instances",
    [int]$TimeoutSeconds = 300
)
$ErrorActionPreference = 'Stop'
$targets = if ($Target) { @($Target) } else { @('1.7.10','1.20.1') }
$pending = @{}
$markers = @()
try {
    foreach ($version in $targets) {
        $tag = $version.Replace('.','')
        $id = "MUIExtra-QA-$tag"
        $dir = Join-Path $Instances "$id/minecraft"
        $jar = "modularui-extra-0.1.0-$version.jar"
        $source = Join-Path $PSScriptRoot "build/$jar"
        $dest = Join-Path $dir "mods/$jar"
        if (!(Test-Path "$dir/mods")) { throw "Missing QA instance $id" }
        $log = Join-Path $dir 'muiextra-qa.log'
        if (Test-Path $log) { Move-Item -LiteralPath $log -Destination "$log.$([DateTime]::Now.Ticks)" }
        Copy-Item -LiteralPath $source -Destination $dest -Force
        if ((Get-FileHash $source).Hash -ne (Get-FileHash $dest).Hash) { throw "Artifact mismatch $id" }
        if (Test-Path "$dir/muiextra-world.enabled") { throw "Existing world marker in $id" }
        $flags = @('qa')
        if ($World) { $flags += 'world' }
        foreach ($flag in $flags) {
            $marker = Join-Path $dir "muiextra-$flag.enabled"
            New-Item -ItemType File -Path $marker | Out-Null
            $markers += $marker
        }
        $pending[$tag] = $dir
        Start-Process -FilePath $Prism -ArgumentList '-l',$id -WindowStyle Hidden
        Start-Sleep -Seconds 3
    }
    $deadline = [DateTime]::UtcNow.AddSeconds($TimeoutSeconds)
    while ($pending.Count -gt 0) {
        if ([DateTime]::UtcNow -gt $deadline) { throw "QA timeout $($pending.Keys)" }
        Start-Sleep -Seconds 2
        foreach ($tag in @($pending.Keys)) {
            $dir = $pending[$tag]
            $log = Join-Path $dir 'muiextra-qa.log'
            if (!(Test-Path $log)) { continue }
            $lines = Get-Content -LiteralPath $log
            if ($lines -match '^FAIL') { throw "$tag $($lines -match '^FAIL')" }
            if ($lines -notcontains 'PASS widget gallery') { continue }
            if ($World -and $lines -notcontains 'PASS in-world protocol') { continue }
            foreach ($test in 'demo','nested form','DOM dispatch + stale handle','search + slider','picker + dropdown','config + virtualization','document channel') {
                if ($lines -notcontains "PASS $test") { throw "$tag missing $test" }
            }
            foreach ($name in 'demo','settings','gallery') {
                if (!($lines -match "^CAPTURE $name ")) { throw "$tag missing screenshot $name" }
                Copy-Item -LiteralPath "$dir/muiextra-$name.png" -Destination "$PSScriptRoot/build/$tag-muiextra-$name.png"
            }
            Copy-Item -LiteralPath $log -Destination "$PSScriptRoot/build/runtime-$tag.log"
            Write-Output "PASS $tag world=$World"
            $pending.Remove($tag)
        }
    }
} finally {
    foreach ($marker in $markers) { Remove-Item -LiteralPath $marker -ErrorAction SilentlyContinue }
}
