$ErrorActionPreference = "Stop"
$root = "E:\WorkSpace\AndroidProject\DroidLab\app\src\main\java"
$manifest = "E:\WorkSpace\AndroidProject\DroidLab\app\src\main\AndroidManifest.xml"

# ============================================================
# Step 1: module/ -> feature/ (directory rename)
# ============================================================
Write-Host "=== Step 1: Rename module/ to feature/ ===" -ForegroundColor Cyan
$modulePath = Join-Path $root "com\ryan\wanandroid\module"
$featurePath = Join-Path $root "com\ryan\wanandroid\feature"
if (Test-Path $modulePath) {
    Rename-Item $modulePath "feature"
    Write-Host "  Renamed module/ -> feature/" -ForegroundColor Green
}

# Update package declarations in all moved files
$featureFiles = Get-ChildItem -Path $featurePath -Recurse -Include *.kt,*.java
foreach ($f in $featureFiles) {
    $content = Get-Content $f.FullName -Raw -Encoding UTF8
    $newContent = $content -replace 'package com\.ryan\.wanandroid\.module\.', 'package com.ryan.wanandroid.feature.'
    if ($content -ne $newContent) {
        Set-Content $f.FullName $newContent -NoNewline -Encoding UTF8
    }
}
Write-Host "  Updated package declarations in feature/ files" -ForegroundColor Green

# ============================================================
# Step 2: ui/trending -> feature/trending
# ============================================================
Write-Host "=== Step 2: Move ui/trending -> feature/trending ===" -ForegroundColor Cyan
$uiTrending = Join-Path $root "com\ryan\wanandroid\ui\trending"
$featureTrending = Join-Path $featurePath "trending"
if (Test-Path $uiTrending) {
    Move-Item $uiTrending $featureTrending
    Write-Host "  Moved ui/trending -> feature/trending" -ForegroundColor Green
    # Remove empty ui/ dir if only recreate_anim remains later
}

# Update package declarations in trending files
$trendingFiles = Get-ChildItem -Path $featureTrending -Recurse -Include *.kt,*.java
foreach ($f in $trendingFiles) {
    $content = Get-Content $f.FullName -Raw -Encoding UTF8
    $newContent = $content -replace 'package com\.ryan\.wanandroid\.ui\.trending', 'package com.ryan.wanandroid.feature.trending'
    if ($content -ne $newContent) {
        Set-Content $f.FullName $newContent -NoNewline -Encoding UTF8
    }
}
Write-Host "  Updated package declarations in trending files" -ForegroundColor Green

# ============================================================
# Step 3: ui/mine -> merge into feature/mine
# ============================================================
Write-Host "=== Step 3: Merge ui/mine into feature/mine ===" -ForegroundColor Cyan
$uiMine = Join-Path $root "com\ryan\wanandroid\ui\mine"
$featureMine = Join-Path $featurePath "mine"
if (Test-Path $uiMine) {
    # Copy each subdirectory from ui/mine into feature/mine
    Get-ChildItem -Path $uiMine -Directory | ForEach-Object {
        $destDir = Join-Path $featureMine $_.Name
        if (-not (Test-Path $destDir)) {
            New-Item -ItemType Directory -Path $destDir -Force | Out-Null
        }
        Get-ChildItem -Path $_.FullName -Recurse -File | ForEach-Object {
            $relativePath = $_.FullName.Substring($uiMine.Length)
            $destFile = Join-Path $featureMine $relativePath
            $destParent = Split-Path $destFile -Parent
            if (-not (Test-Path $destParent)) {
                New-Item -ItemType Directory -Path $destParent -Force | Out-Null
            }
            Move-Item $_.FullName $destFile
        }
    }
    # Remove empty ui/mine
    Remove-Item $uiMine -Recurse -Force
    Write-Host "  Merged ui/mine into feature/mine" -ForegroundColor Green
}

# Update package declarations in merged mine files
$mineFiles = Get-ChildItem -Path $featureMine -Recurse -Include *.kt,*.java
foreach ($f in $mineFiles) {
    $content = Get-Content $f.FullName -Raw -Encoding UTF8
    $newContent = $content -replace 'package com\.ryan\.wanandroid\.ui\.mine', 'package com.ryan.wanandroid.feature.mine'
    if ($content -ne $newContent) {
        Set-Content $f.FullName $newContent -NoNewline -Encoding UTF8
    }
}
Write-Host "  Updated package declarations in mine files" -ForegroundColor Green

# ============================================================
# Step 4: ui/common/recreate_anim -> feature/recreate_anim
# ============================================================
Write-Host "=== Step 4: Move ui/common/recreate_anim -> feature/recreate_anim ===" -ForegroundColor Cyan
$recreateAnim = Join-Path $root "com\ryan\wanandroid\ui\common\recreate_anim"
$featureRecreate = Join-Path $featurePath "recreate_anim"
if (Test-Path $recreateAnim) {
    Move-Item $recreateAnim $featureRecreate
    Write-Host "  Moved ui/common/recreate_anim -> feature/recreate_anim" -ForegroundColor Green
}

# Update package declarations
$recreateFiles = Get-ChildItem -Path $featureRecreate -Recurse -Include *.kt,*.java
foreach ($f in $recreateFiles) {
    $content = Get-Content $f.FullName -Raw -Encoding UTF8
    $newContent = $content -replace 'package com\.ryan\.wanandroid\.ui\.common\.recreate_anim', 'package com.ryan.wanandroid.feature.recreate_anim'
    if ($content -ne $newContent) {
        Set-Content $f.FullName $newContent -NoNewline -Encoding UTF8
    }
}
Write-Host "  Updated package declarations in recreate_anim files" -ForegroundColor Green

# Clean up empty ui/ directory
$uiPath = Join-Path $root "com\ryan\wanandroid\ui"
if (Test-Path $uiPath) {
    $remaining = Get-ChildItem -Path $uiPath -Recurse -File
    if ($null -eq $remaining -or $remaining.Count -eq 0) {
        Remove-Item $uiPath -Recurse -Force
        Write-Host "  Removed empty ui/ directory" -ForegroundColor Green
    } else {
        Write-Host "  ui/ still has files, not removing" -ForegroundColor Yellow
    }
}

# ============================================================
# Step 5: Global import replacement
# ============================================================
Write-Host "=== Step 5: Global import replacement ===" -ForegroundColor Cyan

# Get ALL source files in the project
$allFiles = Get-ChildItem -Path $root -Recurse -Include *.kt,*.java
$count = 0

foreach ($f in $allFiles) {
    $content = Get-Content $f.FullName -Raw -Encoding UTF8
    $original = $content
    
    # Replace module -> feature in imports
    $content = $content -replace 'import com\.ryan\.wanandroid\.module\.', 'import com.ryan.wanandroid.feature.'
    
    # Replace ui.trending -> feature.trending in imports
    $content = $content -replace 'import com\.ryan\.wanandroid\.ui\.trending', 'import com.ryan.wanandroid.feature.trending'
    
    # Replace ui.mine -> feature.mine in imports
    $content = $content -replace 'import com\.ryan\.wanandroid\.ui\.mine', 'import com.ryan.wanandroid.feature.mine'
    
    # Replace ui.common.recreate_anim -> feature.recreate_anim in imports
    $content = $content -replace 'import com\.ryan\.wanandroid\.ui\.common\.recreate_anim', 'import com.ryan.wanandroid.feature.recreate_anim'
    
    # Also replace in string literals / class references (e.g., Router, Intent)
    $content = $content -replace 'com\.ryan\.wanandroid\.module\.', 'com.ryan.wanandroid.feature.'
    $content = $content -replace 'com\.ryan\.wanandroid\.ui\.trending', 'com.ryan.wanandroid.feature.trending'
    $content = $content -replace 'com\.ryan\.wanandroid\.ui\.mine', 'com.ryan.wanandroid.feature.mine'
    $content = $content -replace 'com\.ryan\.wanandroid\.ui\.common\.recreate_anim', 'com.ryan.wanandroid.feature.recreate_anim'
    
    if ($content -ne $original) {
        Set-Content $f.FullName $content -NoNewline -Encoding UTF8
        $count++
    }
}
Write-Host "  Updated imports in $count files" -ForegroundColor Green

# ============================================================
# Step 6: Update AndroidManifest.xml
# ============================================================
Write-Host "=== Step 6: Update AndroidManifest.xml ===" -ForegroundColor Cyan
if (Test-Path $manifest) {
    $mContent = Get-Content $manifest -Raw -Encoding UTF8
    $mContent = $mContent -replace '\.module\.', '.feature.'
    $mContent = $mContent -replace '\.ui\.mine\.', '.feature.mine.'
    $mContent = $mContent -replace '\.ui\.common\.recreate_anim', '.feature.recreate_anim'
    Set-Content $manifest $mContent -NoNewline -Encoding UTF8
    Write-Host "  Updated AndroidManifest.xml" -ForegroundColor Green
}

# ============================================================
# Step 7: Update RouterMap if it references old paths
# ============================================================
Write-Host "=== Step 7: Check RouterMap ===" -ForegroundColor Cyan
$routerMapPath = Join-Path $root "com\ryan\wanandroid\common\core\router\RouterMap.kt"
if (Test-Path $routerMapPath) {
    $rContent = Get-Content $routerMapPath -Raw -Encoding UTF8
    $rContent = $rContent -replace 'com\.ryan\.wanandroid\.module\.', 'com.ryan.wanandroid.feature.'
    $rContent = $rContent -replace 'com\.ryan\.wanandroid\.ui\.mine', 'com.ryan.wanandroid.feature.mine'
    $rContent = $rContent -replace 'com\.ryan\.wanandroid\.ui\.common\.recreate_anim', 'com.ryan.wanandroid.feature.recreate_anim'
    Set-Content $routerMapPath $rContent -NoNewline -Encoding UTF8
    Write-Host "  Updated RouterMap.kt" -ForegroundColor Green
}

# ============================================================
# Step 8: Update XML layout files (tools:context references)
# ============================================================
Write-Host "=== Step 8: Update XML layout files ===" -ForegroundColor Cyan
$resPath = "E:\WorkSpace\AndroidProject\DroidLab\app\src\main\res"
$xmlFiles = Get-ChildItem -Path $resPath -Recurse -Include *.xml
$xmlCount = 0
foreach ($f in $xmlFiles) {
    $content = Get-Content $f.FullName -Raw -Encoding UTF8
    $original = $content
    $content = $content -replace 'com\.ryan\.wanandroid\.module\.', 'com.ryan.wanandroid.feature.'
    $content = $content -replace 'com\.ryan\.wanandroid\.ui\.mine\.', 'com.ryan.wanandroid.feature.mine.'
    $content = $content -replace 'com\.ryan\.wanandroid\.ui\.common\.recreate_anim', 'com.ryan.wanandroid.feature.recreate_anim'
    if ($content -ne $original) {
        Set-Content $f.FullName $content -NoNewline -Encoding UTF8
        $xmlCount++
    }
}
Write-Host "  Updated $xmlCount XML files" -ForegroundColor Green

# ============================================================
# Step 9: Check droidlab module for cross-references
# ============================================================
Write-Host "=== Step 9: Check droidlab module ===" -ForegroundColor Cyan
$droidlabRoot = "E:\WorkSpace\AndroidProject\DroidLab\droidlab\src\main\java"
if (Test-Path $droidlabRoot) {
    $dlFiles = Get-ChildItem -Path $droidlabRoot -Recurse -Include *.kt,*.java
    $dlCount = 0
    foreach ($f in $dlFiles) {
        $content = Get-Content $f.FullName -Raw -Encoding UTF8
        $original = $content
        $content = $content -replace 'com\.ryan\.wanandroid\.module\.', 'com.ryan.wanandroid.feature.'
        $content = $content -replace 'com\.ryan\.wanandroid\.ui\.trending', 'com.ryan.wanandroid.feature.trending'
        $content = $content -replace 'com\.ryan\.wanandroid\.ui\.mine', 'com.ryan.wanandroid.feature.mine'
        $content = $content -replace 'com\.ryan\.wanandroid\.ui\.common\.recreate_anim', 'com.ryan.wanandroid.feature.recreate_anim'
        if ($content -ne $original) {
            Set-Content $f.FullName $content -NoNewline -Encoding UTF8
            $dlCount++
        }
    }
    Write-Host "  Updated $dlCount droidlab files" -ForegroundColor Green
}

Write-Host "`n=== Done! ===" -ForegroundColor Green
Write-Host "Please verify with: ./gradlew assembleWanandroidDebug" -ForegroundColor Yellow
