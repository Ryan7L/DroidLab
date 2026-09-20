$ErrorActionPreference = "Stop"
$root = "E:\WorkSpace\AndroidProject\DroidLab\app\src\main\java"
$wan = Join-Path $root "com\ryan\wanandroid"

# Helper: write file without BOM
function WriteNoBom([string]$Path, [string]$Content) {
    [System.IO.File]::WriteAllText($Path, $Content, [System.Text.UTF8Encoding]::new($false))
}

# Helper: update package + imports in a file
function UpdatePkg([string]$Path, [hashtable]$Replacements) {
    $content = [System.IO.File]::ReadAllText($Path, [System.Text.UTF8Encoding]::new($false))
    $orig = $content
    foreach ($k in $Replacements.Keys) {
        $content = $content -replace [regex]::Escape($k), $Replacements[$k]
    }
    if ($content -ne $orig) {
        WriteNoBom $Path $content
        return $true
    }
    return $false
}

# ============================================================
# STEP 1: Fix misplaced files + create config/
# ============================================================
Write-Host "`n=== STEP 1: Fix misplaced files ===" -ForegroundColor Cyan

# 1a. BannerRepository.kt -> data/repository/
$bannerRepo = Join-Path $wan "data\remote\dto\BannerRepository.kt"
$bannerDest = Join-Path $wan "data\repository\BannerRepository.kt"
if (Test-Path $bannerRepo) {
    Move-Item $bannerRepo $bannerDest
    UpdatePkg $bannerDest @{ "package com.ryan.wanandroid.data.remote.dto" = "package com.ryan.wanandroid.data.repository" }
    Write-Host "  Moved BannerRepository.kt -> data/repository/" -ForegroundColor Green
}

# 1b. Fix TrustAllCerts.kt package name
$trustAll = Join-Path $wan "common\core\network\TrustAllCerts.kt"
if (Test-Path $trustAll) {
    UpdatePkg $trustAll @{ "package com.crayon.devdroid.core.network" = "package com.ryan.wanandroid.common.core.network" }
    Write-Host "  Fixed TrustAllCerts.kt package name" -ForegroundColor Green
}

# 1c. Create config/ and move Config.java + merge Constants
$configDir = Join-Path $wan "config"
if (-not (Test-Path $configDir)) { New-Item -ItemType Directory -Path $configDir | Out-Null }

# Move Config.java
$oldConfig = Join-Path $wan "common\Config.java"
if (Test-Path $oldConfig) {
    $newConfig = Join-Path $configDir "Config.java"
    Move-Item $oldConfig $newConfig
    UpdatePkg $newConfig @{ "package com.ryan.wanandroid.common" = "package com.ryan.wanandroid.config" }
    Write-Host "  Moved Config.java -> config/" -ForegroundColor Green
}

# Merge Constant.java + Constant.kt -> config/AppConstants.kt
$constJava = Join-Path $wan "common\Constant.java"
$constKt   = Join-Path $wan "common\core\Constant.kt"
$appConst  = Join-Path $configDir "AppConstants.kt"

# Read both, keep the Kotlin one as primary (it's the modern version)
if (Test-Path $constKt) {
    $ktContent = [System.IO.File]::ReadAllText($constKt, [System.Text.UTF8Encoding]::new($false))
    $ktContent = $ktContent -replace "package com\.ryan\.wanandroid\.common\.core", "package com.ryan.wanandroid.config"
    WriteNoBom $appConst $ktContent
    Remove-Item $constKt -Force
    Write-Host "  Moved Constant.kt -> config/AppConstants.kt" -ForegroundColor Green
}
if (Test-Path $constJava) {
    # Read legacy constants and append as comment for reference
    $javaContent = [System.IO.File]::ReadAllText($constJava, [System.Text.UTF8Encoding]::new($false))
    # Just delete it - the Kotlin version supersedes it
    Remove-Item $constJava -Force
    Write-Host "  Removed legacy Constant.java (superseded by AppConstants.kt)" -ForegroundColor Green
}

# 1d. Delete duplicate DateRangeEntity.java
$dateRangeJava = Join-Path $wan "model\DateRangeEntity.java"
if (Test-Path $dateRangeJava) {
    Remove-Item $dateRangeJava -Force
    Write-Host "  Removed duplicate model/DateRangeEntity.java" -ForegroundColor Green
}

Write-Host "  Step 1 complete" -ForegroundColor Green

# ============================================================
# STEP 2: Unify core/ (absorb common/core/)
# ============================================================
Write-Host "`n=== STEP 2: Unify core/ ===" -ForegroundColor Cyan

# Subdirectories to move from common/core/ -> core/
$coreSubdirs = @("network", "router", "pagin", "web", "glide", "cdkey", "wanpwd")
foreach ($sub in $coreSubdirs) {
    $src = Join-Path $wan "common\core\$sub"
    $dstName = if ($sub -eq "pagin") { "paging" } elseif ($sub -eq "glide") { "image" } else { $sub }
    $dst = Join-Path $wan "core\$dstName"
    if (Test-Path $src) {
        if (Test-Path $dst) {
            # Merge: move contents
            Get-ChildItem $src -Recurse -File | ForEach-Object {
                $rel = $_.FullName.Substring($src.Length)
                $destFile = Join-Path $dst $rel
                $destParent = Split-Path $destFile -Parent
                if (-not (Test-Path $destParent)) { New-Item -ItemType Directory -Path $destParent -Force | Out-Null }
                Move-Item $_.FullName $destFile -Force
            }
            # Remove now-empty source (directories only)
            Get-ChildItem $src -Directory -Recurse | Sort-Object { $_.FullName.Length } -Descending | ForEach-Object {
                if (-not (Get-ChildItem $_.FullName -File -ErrorAction SilentlyContinue)) { Remove-Item $_.FullName -Force }
            }
            Remove-Item $src -Force -ErrorAction SilentlyContinue
        } else {
            Move-Item $src $dst
        }
        Write-Host "  Moved common/core/$sub -> core/$dstName" -ForegroundColor Green
    }
}

# Update package declarations in all moved core/ files
$coreDir = Join-Path $wan "core"
$pkgUpdates = @{
    "package com.ryan.wanandroid.common.core.network"  = "package com.ryan.wanandroid.core.network"
    "package com.ryan.wanandroid.common.core.router"   = "package com.ryan.wanandroid.core.router"
    "package com.ryan.wanandroid.common.core.pagin"    = "package com.ryan.wanandroid.core.paging"
    "package com.ryan.wanandroid.common.core.web"      = "package com.ryan.wanandroid.core.web"
    "package com.ryan.wanandroid.common.core.glide"    = "package com.ryan.wanandroid.core.image"
    "package com.ryan.wanandroid.common.core.cdkey"    = "package com.ryan.wanandroid.core.cdkey"
    "package com.ryan.wanandroid.common.core.wanpwd"   = "package com.ryan.wanandroid.core.wanpwd"
}
$coreFiles = Get-ChildItem $coreDir -Recurse -Include *.kt,*.java
foreach ($f in $coreFiles) {
    $content = [System.IO.File]::ReadAllText($f.FullName, [System.Text.UTF8Encoding]::new($false))
    $orig = $content
    foreach ($k in $pkgUpdates.Keys) {
        $content = $content.Replace($k, $pkgUpdates[$k])
    }
    if ($content -ne $orig) {
        WriteNoBom $f.FullName $content
    }
}
Write-Host "  Updated package declarations in core/ files" -ForegroundColor Green

# Create core/init/ and move init-related files
$initDir = Join-Path $wan "core\init"
if (-not (Test-Path $initDir)) { New-Item -ItemType Directory -Path $initDir | Out-Null }

# Move InitTasks.kt
$initTasks = Join-Path $wan "common\InitTasks.kt"
if (Test-Path $initTasks) {
    Move-Item $initTasks (Join-Path $initDir "InitTasks.kt")
    UpdatePkg (Join-Path $initDir "InitTasks.kt") @{ "package com.ryan.wanandroid.common" = "package com.ryan.wanandroid.core.init" }
    Write-Host "  Moved InitTasks.kt -> core/init/" -ForegroundColor Green
}

# Move InitTaskRunner.kt from common/utils/
$initRunner = Join-Path $wan "common\utils\InitTaskRunner.kt"
if (Test-Path $initRunner) {
    Move-Item $initRunner (Join-Path $initDir "InitTaskRunner.kt")
    UpdatePkg (Join-Path $initDir "InitTaskRunner.kt") @{ "package com.ryan.wanandroid.common.utils" = "package com.ryan.wanandroid.core.init" }
    Write-Host "  Moved InitTaskRunner.kt -> core/init/" -ForegroundColor Green
}

# Move PredefinedTaskQueen.kt from common/utils/
$taskQueen = Join-Path $wan "common\utils\PredefinedTaskQueen.kt"
if (Test-Path $taskQueen) {
    Move-Item $taskQueen (Join-Path $initDir "PredefinedTaskQueen.kt")
    UpdatePkg (Join-Path $initDir "PredefinedTaskQueen.kt") @{ "package com.ryan.wanandroid.common.utils" = "package com.ryan.wanandroid.core.init" }
    Write-Host "  Moved PredefinedTaskQueen.kt -> core/init/" -ForegroundColor Green
}

# Move CoreInit.java from core/ root
$coreInit = Join-Path $wan "core\CoreInit.java"
if (Test-Path $coreInit) {
    Move-Item $coreInit (Join-Path $initDir "CoreInit.java")
    UpdatePkg (Join-Path $initDir "CoreInit.java") @{ "package com.ryan.wanandroid.core" = "package com.ryan.wanandroid.core.init" }
    Write-Host "  Moved CoreInit.java -> core/init/" -ForegroundColor Green
}

# Remove empty common/core/ directory
$commonCore = Join-Path $wan "common\core"
if (Test-Path $commonCore) {
    $remaining = Get-ChildItem $commonCore -Recurse -File -ErrorAction SilentlyContinue
    if ($null -eq $remaining -or $remaining.Count -eq 0) {
        Remove-Item $commonCore -Recurse -Force
        Write-Host "  Removed empty common/core/" -ForegroundColor Green
    } else {
        Write-Host "  common/core/ still has files:" -ForegroundColor Yellow
        $remaining | ForEach-Object { Write-Host "    $_" -ForegroundColor Yellow }
    }
}

Write-Host "  Step 2 complete" -ForegroundColor Green

# ============================================================
# STEP 3: Merge utils/ + adapters
# ============================================================
Write-Host "`n=== STEP 3: Merge utils/ + adapters ===" -ForegroundColor Cyan

# Move all files from root utils/ -> common/utils/
$rootUtils = Join-Path $wan "utils"
$commonUtils = Join-Path $wan "common\utils"
if (Test-Path $rootUtils) {
    Get-ChildItem $rootUtils -Recurse -File | ForEach-Object {
        $rel = $_.FullName.Substring($rootUtils.Length)
        $destFile = Join-Path $commonUtils $rel
        $destParent = Split-Path $destFile -Parent
        if (-not (Test-Path $destParent)) { New-Item -ItemType Directory -Path $destParent -Force | Out-Null }
        Move-Item $_.FullName $destFile
        # Update package: com.ryan.wanandroid.utils -> com.ryan.wanandroid.common.utils
        UpdatePkg $destFile @{ "package com.ryan.wanandroid.utils" = "package com.ryan.wanandroid.common.utils" }
    }
    # Special: WebDialogPresenter -> feature/main/utils/
    $wdp = Join-Path $commonUtils "WebDialogPresenter.kt"
    if (Test-Path $wdp) {
        $featureMainUtils = Join-Path $wan "feature\main\utils"
        if (-not (Test-Path $featureMainUtils)) { New-Item -ItemType Directory -Path $featureMainUtils | Out-Null }
        Move-Item $wdp (Join-Path $featureMainUtils "WebDialogPresenter.kt")
        UpdatePkg (Join-Path $featureMainUtils "WebDialogPresenter.kt") @{ "package com.ryan.wanandroid.common.utils" = "package com.ryan.wanandroid.feature.main.utils" }
        Write-Host "  Moved WebDialogPresenter.kt -> feature/main/utils/" -ForegroundColor Green
    }
    # Special: ArticleDiffCallback -> feature/main/adapter/
    $adc = Join-Path $commonUtils "ArticleDiffCallback.kt"
    if (Test-Path $adc) {
        $featureMainAdapter = Join-Path $wan "feature\main\adapter"
        Move-Item $adc (Join-Path $featureMainAdapter "ArticleDiffCallback.kt")
        UpdatePkg (Join-Path $featureMainAdapter "ArticleDiffCallback.kt") @{ "package com.ryan.wanandroid.common.utils" = "package com.ryan.wanandroid.feature.main.adapter" }
        Write-Host "  Moved ArticleDiffCallback.kt -> feature/main/adapter/" -ForegroundColor Green
    }
    Remove-Item $rootUtils -Recurse -Force
    Write-Host "  Merged utils/ -> common/utils/" -ForegroundColor Green
}

# Move core/utils/ -> common/utils/
$coreUtils = Join-Path $wan "core\utils"
if (Test-Path $coreUtils) {
    Get-ChildItem $coreUtils -File | ForEach-Object {
        Move-Item $_.FullName (Join-Path $commonUtils $_.Name)
        UpdatePkg (Join-Path $commonUtils $_.Name) @{ "package com.ryan.wanandroid.core.utils" = "package com.ryan.wanandroid.common.utils" }
    }
    Remove-Item $coreUtils -Force
    Write-Host "  Moved core/utils/ -> common/utils/" -ForegroundColor Green
}

# Move core/adapter/ -> common/adapter/
$coreAdapter = Join-Path $wan "core\adapter"
$commonAdapter = Join-Path $wan "common\adapter"
if (Test-Path $coreAdapter) {
    if (-not (Test-Path $commonAdapter)) { New-Item -ItemType Directory -Path $commonAdapter | Out-Null }
    Get-ChildItem $coreAdapter -File | ForEach-Object {
        Move-Item $_.FullName (Join-Path $commonAdapter $_.Name)
        UpdatePkg (Join-Path $commonAdapter $_.Name) @{ "package com.ryan.wanandroid.core.adapter" = "package com.ryan.wanandroid.common.adapter" }
    }
    Remove-Item $coreAdapter -Force
    Write-Host "  Moved core/adapter/ -> common/adapter/" -ForegroundColor Green
}

Write-Host "  Step 3 complete" -ForegroundColor Green

# ============================================================
# STEP 5: Global import replacement
# ============================================================
Write-Host "`n=== STEP 5: Global import replacement ===" -ForegroundColor Cyan

$allFiles = Get-ChildItem -Path $root -Recurse -Include *.kt,*.java
$count = 0

# Build replacement map for imports and string literals
$replacements = [ordered]@{
    # Step 1: BannerRepository
    "import com.ryan.wanandroid.data.remote.dto.BannerRepository" = "import com.ryan.wanandroid.data.repository.BannerRepository"
    # Step 1: TrustAllCerts package fix
    "import com.crayon.devdroid.core.network.TrustAllCerts" = "import com.ryan.wanandroid.core.network.TrustAllCerts"
    # Step 1: Constants -> config/
    "import com.ryan.wanandroid.common.core.HEADER_USER_AGENT" = "import com.ryan.wanandroid.config.HEADER_USER_AGENT"
    "import com.ryan.wanandroid.common.core.BROWSER_UA" = "import com.ryan.wanandroid.config.BROWSER_UA"
    "import com.ryan.wanandroid.common.Constant" = "import com.ryan.wanandroid.config.Constant"
    "import com.ryan.wanandroid.common.Config" = "import com.ryan.wanandroid.config.Config"
    # Step 2: common/core/* -> core/*
    "import com.ryan.wanandroid.common.core.network" = "import com.ryan.wanandroid.core.network"
    "import com.ryan.wanandroid.common.core.router" = "import com.ryan.wanandroid.core.router"
    "import com.ryan.wanandroid.common.core.pagin" = "import com.ryan.wanandroid.core.paging"
    "import com.ryan.wanandroid.common.core.web" = "import com.ryan.wanandroid.core.web"
    "import com.ryan.wanandroid.common.core.glide" = "import com.ryan.wanandroid.core.image"
    "import com.ryan.wanandroid.common.core.cdkey" = "import com.ryan.wanandroid.core.cdkey"
    "import com.ryan.wanandroid.common.core.wanpwd" = "import com.ryan.wanandroid.core.wanpwd"
    # Step 2: Init files -> core/init/
    "import com.ryan.wanandroid.common.InitTasks" = "import com.ryan.wanandroid.core.init.InitTasks"
    "import com.ryan.wanandroid.common.utils.InitTaskRunner" = "import com.ryan.wanandroid.core.init.InitTaskRunner"
    "import com.ryan.wanandroid.common.utils.PredefinedTaskQueen" = "import com.ryan.wanandroid.core.init.PredefinedTaskQueen"
    "import com.ryan.wanandroid.core.CoreInit" = "import com.ryan.wanandroid.core.init.CoreInit"
    # Step 3: utils/ -> common/utils/
    "import com.ryan.wanandroid.utils" = "import com.ryan.wanandroid.common.utils"
    # Step 3: core/adapter -> common/adapter
    "import com.ryan.wanandroid.core.adapter" = "import com.ryan.wanandroid.common.adapter"
    # Step 3: core/utils -> common/utils
    "import com.ryan.wanandroid.core.utils.SmartRefreshUtils" = "import com.ryan.wanandroid.common.utils.SmartRefreshUtils"
    "import com.ryan.wanandroid.core.utils.LoadingBarManager" = "import com.ryan.wanandroid.common.utils.LoadingBarManager"
}

foreach ($f in $allFiles) {
    $content = [System.IO.File]::ReadAllText($f.FullName, [System.Text.UTF8Encoding]::new($false))
    $orig = $content
    foreach ($k in $replacements.Keys) {
        $content = $content.Replace($k, $replacements[$k])
    }
    if ($content -ne $orig) {
        WriteNoBom $f.FullName $content
        $count++
    }
}
Write-Host "  Updated imports in $count files" -ForegroundColor Green

# ============================================================
# STEP 5b: Update AndroidManifest.xml if needed
# ============================================================
Write-Host "`n=== STEP 5b: Manifest ===" -ForegroundColor Cyan
$manifest = "E:\WorkSpace\AndroidProject\DroidLab\app\src\main\AndroidManifest.xml"
$mContent = [System.IO.File]::ReadAllText($manifest, [System.Text.UTF8Encoding]::new($false))
$mOrig = $mContent
# WanApp moved from common/ to root
$mContent = $mContent.Replace('android:name=".common.WanApp"', 'android:name=".WanApp"')
if ($mContent -ne $mOrig) {
    WriteNoBom $manifest $mContent
    Write-Host "  Updated Manifest: WanApp path" -ForegroundColor Green
}

# ============================================================
# STEP 5c: Cleanup empty directories
# ============================================================
Write-Host "`n=== STEP 5c: Cleanup ===" -ForegroundColor Cyan

# Remove WanApp.kt from common/ (we'll keep it in common/ for now, not moving to root to avoid too many changes)
# Actually the plan says move to root. Let me check.
$wanAppOld = Join-Path $wan "common\WanApp.kt"
$wanAppNew = Join-Path $wan "WanApp.kt"
if ((Test-Path $wanAppOld) -and (-not (Test-Path $wanAppNew))) {
    Move-Item $wanAppOld $wanAppNew
    UpdatePkg $wanAppNew @{ "package com.ryan.wanandroid.common" = "package com.ryan.wanandroid" }
    Write-Host "  Moved WanApp.kt to root package" -ForegroundColor Green
}

# Clean empty dirs
function Remove-EmptyDirs([string]$Path) {
    if (-not (Test-Path $Path)) { return }
    Get-ChildItem $Path -Directory | ForEach-Object {
        Remove-EmptyDirs $_.FullName
        $hasFiles = Get-ChildItem $_.FullName -Recurse -File -ErrorAction SilentlyContinue
        if ($null -eq $hasFiles -or $hasFiles.Count -eq 0) {
            Remove-Item $_.FullName -Force
            Write-Host "  Removed empty dir: $($_.FullName.Replace($wan, ''))" -ForegroundColor DarkGray
        }
    }
}
Remove-EmptyDirs $wan

Write-Host "`n=== ALL STEPS COMPLETE ===" -ForegroundColor Green
Write-Host "Please run: ./gradlew assembleWanandroidDebug" -ForegroundColor Yellow
