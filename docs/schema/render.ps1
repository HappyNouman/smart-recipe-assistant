# Renders docs/schema/schema.html to the database diagrams in docs/ with headless Edge.
# Run after every schema change:  powershell -File docs/schema/render.ps1
$ErrorActionPreference = 'Stop'
$edge = @("${env:ProgramFiles(x86)}\Microsoft\Edge\Application\msedge.exe",
          "$env:ProgramFiles\Microsoft\Edge\Application\msedge.exe") | Where-Object { Test-Path $_ } | Select-Object -First 1
if (-not $edge) { throw 'Microsoft Edge was not found' }

$html = (Resolve-Path "$PSScriptRoot\schema.html").Path -replace '\\', '/'
$docs = (Resolve-Path "$PSScriptRoot\..").Path
$variants = @{ winter = @{ size = '1860,1950'; file = 'Database_Schema_Winter.png' }
               summer = @{ size = '2940,1970'; file = 'Database_Schema_Summer.png' } }

foreach ($name in $variants.Keys) {
    $v = $variants[$name]
    $png = Join-Path $docs $v.file
    Remove-Item $png -ErrorAction SilentlyContinue
    # Start-Process, because Edge writes harmless warnings to stderr
    Start-Process -FilePath $edge -Wait -WindowStyle Hidden -ArgumentList @(
        '--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1.25',
        "--window-size=$($v.size)", "--screenshot=`"$png`"", "`"file:///$($html)?v=$name`"")
    if (-not (Test-Path $png)) { throw "Edge did not create $png" }
    Write-Output "Rendered $png"
}
