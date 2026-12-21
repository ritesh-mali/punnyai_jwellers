# ==============================================================================
# PUNNYAI JEWELERS — One-Command Local Startup (Windows PowerShell)
# Usage: .\start.ps1
# Reads secrets from .env (copy .env.example -> .env first).
# ==============================================================================
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $root

if (-not (Test-Path "$root\.env")) {
    Write-Host "ERROR: .env not found. Copy .env.example to .env and configure DB_USERNAME / DB_PASSWORD / JWT_SECRET." -ForegroundColor Red
    exit 1
}

# Load .env into current session
Get-Content "$root\.env" | ForEach-Object {
    if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
        $k = $matches[1].Trim()
        $v = $matches[2].Trim()
        [System.Environment]::SetEnvironmentVariable($k, $v, "Process")
    }
}

# Select JDK 21 if installed
$jdk21 = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -Filter "jdk-21*" -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
if (-not $jdk21) {
    $jdk21 = Get-ChildItem "$env:LOCALAPPDATA\Programs\Eclipse Adoptium" -Directory -Filter "jdk-21*" -ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty FullName
}
if ($jdk21) {
    $env:JAVA_HOME = $jdk21
    $env:PATH = "$jdk21\bin;$env:PATH"
    Write-Host "Using JAVA_HOME=$jdk21" -ForegroundColor Cyan
}

Write-Host "Starting Spring Boot backend on http://localhost:8080 ..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\backend'; mvn spring-boot:run"

Write-Host "Starting Vite React frontend on http://localhost:5173 ..." -ForegroundColor Green
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\frontend'; npm.cmd run dev"

Write-Host ""
Write-Host "PUNNYAI JEWELERS launched:" -ForegroundColor Yellow
Write-Host "  Storefront : http://localhost:5173"
Write-Host "  3D Lab     : http://localhost:5173/dev/models"
Write-Host "  Admin Panel: http://localhost:5173/admin"
Write-Host "  Swagger UI : http://localhost:8080/swagger-ui.html"
