param(
    [int]$Port = 8080
)

$ErrorActionPreference = "Stop"

function Resolve-JavaBin {
    $cmd = Get-Command javac -ErrorAction SilentlyContinue
    if ($cmd) {
        return Split-Path $cmd.Source -Parent
    }
    $fallback = "C:\Program Files\Android\Android Studio\jbr\bin"
    if (Test-Path (Join-Path $fallback "javac.exe")) {
        return $fallback
    }
    throw "Java 17+ JDK (javac/java) not found on PATH or in Android Studio JBR."
}

$javaBin = Resolve-JavaBin
$javac = Join-Path $javaBin "javac.exe"
$java = Join-Path $javaBin "java.exe"

New-Item -ItemType Directory -Force -Path "out" | Out-Null
$mainFiles = Get-ChildItem -Path "src\main\java" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
& $javac --release 17 -encoding UTF-8 -d "out" $mainFiles
Copy-Item -Path "src\main\resources\*" -Destination "out" -Recurse -Force

Write-Host "Starting Smart BMI Calculator on http://localhost:$Port/" -ForegroundColor Cyan
& $java -cp "out" com.smartbmi.MainServer $Port
