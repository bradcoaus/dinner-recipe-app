# Build check script for dinner-recipe-app
$buildDir = "C:\Users\Brad\agent-work\dinner-recipe-app"
$gradlePath = "$buildDir\gradlew.bat"

Write-Host "=== Building dinner-recipe-app ===" -ForegroundColor Cyan

# Run the build and capture output to a file
& $gradlePath clean assembleDebug --stacktrace 2>&1 | Tee-Object -FilePath "$buildDir\build.log.txt"

Write-Host ""
Write-Host "=== Checking results ===" -ForegroundColor Yellow

$exitCode = $LASTEXITCODE
if ($exitCode -eq 0) {
    Write-Host "BUILD SUCCESS!" -ForegroundColor Green
} else {
    Write-Host "BUILD FAILED (exit code: $exitCode)" -ForegroundColor Red
}

# Check for APK
$apkPath = "$buildDir\app\build\outputs\apk\debug\app-debug.apk"
if (Test-Path $apkPath) {
    Write-Host "APK created successfully!" -ForegroundColor Green
    Write-Host "  Path: $apkPath" -ForegroundColor Cyan
    Write-Host "  Size: $(([System.IO.File]::GetLength($apkPath) / 1MB, 'N0')) MB" -ForegroundColor Cyan
} else {
    Write-Host "No APK found in expected location." -ForegroundColor Yellow
}

# Show last 50 lines of build log if it exists
if (Test-Path "$buildDir\build.log.txt") {
    $lines = Get-Content "$buildDir\build.log.txt" -ErrorAction SilentlyContinue
    Write-Host ""
    Write-Host "=== Last 50 lines of build output ===" -ForegroundColor Cyan
    for ($i = [Math]::Max(0, $lines.Count - 50); $i -lt $lines.Count; $i++) {
        Write-Host "  $($lines[$i])"
    }
}

# Cleanup temporary log file
if (Test-Path "$buildDir\build.log.txt") {
    Remove-Item "$buildDir\build.log.txt" -Force
}