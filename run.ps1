#!/usr/bin/env pwsh
# Student Vault - Run Script
# Usage: Run with PowerShell:  .\run.ps1

# Ensure Maven is on PATH (safe to include even if already there)
$env:PATH = "C:\compilersDevlopement\apache-maven-3.9.6\bin;" + $env:PATH

# Move to the project root (where pom.xml lives)
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $scriptDir

Write-Host ""
Write-Host "  Student Vault - Starting..." -ForegroundColor Cyan
Write-Host "  Directory: $scriptDir" -ForegroundColor DarkGray
Write-Host ""

# Run and filter out WARNING lines
mvn javafx:run 2>&1 | Where-Object { $_ -notmatch '^(\s*)WARNING' }
