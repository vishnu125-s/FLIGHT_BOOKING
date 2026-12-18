$ErrorActionPreference = "Stop"

function Find-Jdk21Plus {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    $candidates += Get-ChildItem "C:\Program Files\Java","C:\Program Files\Eclipse Adoptium","C:\Program Files\Microsoft" -Directory -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }
    $candidates += Get-ChildItem "$env:USERPROFILE\.vscode\extensions\redhat.java-*\jre\*" -Directory -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }

    foreach ($dir in $candidates) {
        $javac = Join-Path $dir "bin\javac.exe"
        if (Test-Path $javac) {
            $verLine = (& $javac -version 2>&1) | Out-String
            if ($verLine -match 'javac\s+(\d+)') {
                if ([int]$Matches[1] -ge 21) {
                    return $dir
                }
            }
        }
    }
    return $null
}

$jdk = Find-Jdk21Plus
if (-not $jdk) {
    Write-Error "JDK 21+ not found. Set JAVA_HOME to a JDK 21+ installation."
    exit 1
}

$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$env:Path"

$clearEnvPwd = $false
if ([string]::IsNullOrEmpty($env:DB_PASSWORD)) {
    $sec = Read-Host "Enter DB_PASSWORD for PostgreSQL user flight_app" -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try {
        $env:DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
        $clearEnvPwd = $true
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    }
}

$repoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $repoRoot
try {
    & .\mvnw.cmd spring-boot:run "--spring.profiles.active=postgres"
} finally {
    Pop-Location
    if ($clearEnvPwd) {
        Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue
    }
}
