# 图标生成脚本：基于 ico.png 生成默认 mipmap 圆角图标
# （其他密度由 Android 自动缩放，无需单独生成）
Add-Type -AssemblyName System.Drawing

$source = "d:\05_tmp\player\ico.png"
$destDir = "d:\05_tmp\player\app\src\main\res\mipmap"
$size = 192

if (-not (Test-Path $destDir)) { New-Item -ItemType Directory -Path $destDir -Force | Out-Null }

function New-RoundedIcon {
    param([string]$Source, [string]$Dest, [int]$Size)
    $srcImg = [System.Drawing.Image]::FromFile($Source)
    $bmp = New-Object System.Drawing.Bitmap($Size, $Size)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.Clear([System.Drawing.Color]::Transparent)

    # 圆角矩形路径（圆角半径约为边长的 20%）
    $radius = [math]::Max(1, [int]($Size * 0.2))
    $d = $radius * 2
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $path.AddArc(0, 0, $d, $d, 180, 90)
    $path.AddArc($Size - $d, 0, $d, $d, 270, 90)
    $path.AddArc($Size - $d, $Size - $d, $d, $d, 0, 90)
    $path.AddArc(0, $Size - $d, $d, $d, 90, 90)
    $path.CloseFigure()

    $region = New-Object System.Drawing.Region($path)
    $g.SetClip($region, [System.Drawing.Drawing2D.CombineMode]::Replace)
    $g.DrawImage($srcImg, 0, 0, $Size, $Size)

    $bmp.Save($Dest, [System.Drawing.Imaging.ImageFormat]::Png)

    $region.Dispose(); $path.Dispose(); $g.Dispose(); $bmp.Dispose(); $srcImg.Dispose()
}

New-RoundedIcon -Source $source -Dest (Join-Path $destDir "ic_launcher.png") -Size $size
New-RoundedIcon -Source $source -Dest (Join-Path $destDir "ic_launcher_round.png") -Size $size
Write-Host "Generated default mipmap icons (${size}x${size})"