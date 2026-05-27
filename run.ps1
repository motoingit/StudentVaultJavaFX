# ─────────────────────────────────────────────────────────────────────────────
# Student Vault — Run Script
# Usage: Right-click this file → "Run with PowerShell"
#        OR from any terminal:  .\run.ps1
# ─────────────────────────────────────────────────────────────────────────────

# Ensure Maven is on PATH (safe to include even if already there)
$env:PATH = "C:\compilersDevlopement\apache-maven-3.9.6\bin;" + $env:PATH

# Move to the project root (where pom.xml lives) regardless of where the
# script is called from — this is the key fix for the "No plugin found" error.
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $scriptDir

Write-Host ""
Write-Host "  ★ Student Vault — Starting..." -ForegroundColor Cyan
Write-Host "  Directory: $scriptDir" -ForegroundColor DarkGray
Write-Host ""

# Run — suppress the Java 25 restricted-method WARNINGS (they are harmless)
mvn javafx:run 2>&1 | Where-Object { $_ -notmatch "^WARNING" }
