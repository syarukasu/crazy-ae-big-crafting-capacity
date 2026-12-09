$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$libs = Join-Path $root 'libs'
New-Item -ItemType Directory -Force -Path $libs | Out-Null
$dependencies = @(
    @{
        Name = 'appliedenergistics2-forge-15.4.10.jar'
        Url = 'https://github.com/AppliedEnergistics/Applied-Energistics-2/releases/download/forge/v15.4.10/appliedenergistics2-forge-15.4.10.jar'
        Sha256 = 'FBFEE05C6674CB6B00FE425E945CA4818D41EB34069B60DCB4A36221A0390FCC'
    },
    @{
        Name = 'CrazyAE-1.20.1-1.1.jar'
        Url = $null
        Sha256 = '4560E2F92071DF49F6E60283038CA061AD89EAA7093F39FE23B9C4AAB9645E34'
    }
)
foreach ($dependency in $dependencies) {
    $path = Join-Path $libs $dependency.Name
    if (!(Test-Path -LiteralPath $path)) {
        if ($null -eq $dependency.Url) {
            throw "Place $($dependency.Name) in $libs by hand"
        }
        Invoke-WebRequest -Uri $dependency.Url -OutFile $path
    }
    if ((Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash -ne $dependency.Sha256) {
        throw "Dependency checksum mismatch: $($dependency.Name)"
    }
    Write-Host "Verified $($dependency.Name)"
}
