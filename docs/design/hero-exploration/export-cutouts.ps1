# Deterministic size export only; retain original generated PNG alpha and masters.
Add-Type -AssemblyName System.Drawing
$assetRoot = Join-Path $PSScriptRoot 'assets/cutouts'
foreach ($characterId in @('seoha','kael','lea')) {
    $source = [Drawing.Bitmap]::FromFile((Join-Path $assetRoot "$characterId-v1.png"))
    $targetWidth = 640
    $targetHeight = [int][Math]::Round($source.Height * $targetWidth / $source.Width)
    $target = [Drawing.Bitmap]::new($targetWidth,$targetHeight,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $graphics = [Drawing.Graphics]::FromImage($target)
    $graphics.Clear([Drawing.Color]::Transparent)
    $graphics.CompositingMode = [Drawing.Drawing2D.CompositingMode]::SourceCopy
    $graphics.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $graphics.DrawImage($source,0,0,$targetWidth,$targetHeight)
    $target.Save((Join-Path $assetRoot "$characterId-v1-640.png"),[Drawing.Imaging.ImageFormat]::Png)
    $graphics.Dispose()
    $target.Dispose()
    $source.Dispose()
}
