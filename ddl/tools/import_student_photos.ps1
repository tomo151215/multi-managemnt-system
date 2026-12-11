# Rebuild the bundled demo portraits (Windows PowerShell). Normal DB setup uses the bundled files.
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http,System.Drawing
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$revision = '9181896a62ee223c29bd284818a1b970103c204c'
$dataset = 'lambdaWalker/ds.photo_id'
$viewer = 'https://datasets-server.huggingface.co'
$root = Join-Path $PSScriptRoot '../../multi-management-system/src/main/webapp/WEB-INF/student-photos'
$dest = [IO.Directory]::CreateDirectory((Join-Path $root 'demo')).FullName
$client = [Net.Http.HttpClient]::new()
$client.Timeout = [TimeSpan]::FromSeconds(60)
$client.DefaultRequestHeaders.UserAgent.ParseAdd('CampusOne-DemoPhotos/1.0')

function Read-Batch($items) {
    $requests = foreach ($item in $items) { $client.GetByteArrayAsync([Uri]$item.Url) }
    for ($i = 0; $i -lt $items.Count; $i++) {
        $task = @($requests)[$i]
        for ($try = 1; ; $try++) {
            try {
                $bytes = $task.GetAwaiter().GetResult()
                [pscustomobject]@{ Item = $items[$i]; Bytes = $bytes }
                break
            } catch {
                if ($try -ge 4) { throw "Unable to fetch dataset item $($items[$i].Index): $($_.Exception.GetBaseException().Message)" }
                Start-Sleep -Seconds (3 * $try)
                $task = $client.GetByteArrayAsync([Uri]$items[$i].Url)
            }
        }
    }
}

function Save-Portrait($bytes, $path) {
    $stream = [IO.MemoryStream]::new($bytes)
    $source = [Drawing.Image]::FromStream($stream)
    $image = [Drawing.Bitmap]::new(160,160)
    $graphics = [Drawing.Graphics]::FromImage($image)
    try {
        $graphics.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $graphics.DrawImage($source,0,0,160,160)
        $image.Save($path,[Drawing.Imaging.ImageFormat]::Jpeg)
    } finally {
        $graphics.Dispose(); $image.Dispose(); $source.Dispose(); $stream.Dispose()
    }
}

try {
    $candidates = @{ man = [Collections.Generic.List[object]]::new(); woman = [Collections.Generic.List[object]]::new() }
    for ($offset = 0; $offset -lt 10000; $offset += 400) {
        $pages = @(foreach ($n in 0..3) {
            $index = $offset + 100*$n
            @{ Index = $index; Url = "$viewer/rows?dataset=$dataset&config=default&split=body&offset=$index&length=100" }
        })
        foreach ($page in (Read-Batch $pages)) {
            $data = [Text.Encoding]::UTF8.GetString($page.Bytes) | ConvertFrom-Json
            foreach ($entry in $data.rows) {
                # Use the generator's fictional character prompt, never infer attributes from a face.
                if ($entry.row.prompt -notmatch '\bA (man|woman)\b[^.]*?\bapproximately (\d+) years old') { continue }
                $group = $Matches[1]
                $age = [int]$Matches[2]
                if ($age -lt 18 -or $age -gt 35) { continue }
                $url = $entry.row.image.src
                if (!$url.StartsWith("$viewer/cached-assets/$dataset/--/$revision/")) { throw 'Dataset revision has changed.' }
                $candidates[$group].Add(@{ Index = $entry.row_idx; Url = $url; Distance = [Math]::Abs($age-21) })
            }
        }
        if ($candidates.man.Count -ge 500 -and $candidates.woman.Count -ge 500) { break }
    }
    foreach ($group in @('man','woman')) {
        if ($candidates[$group].Count -lt 500) { throw "Insufficient source portraits: $group" }
        $candidates[$group] = @($candidates[$group] | Sort-Object { $_.Distance }, { $_.Index })
    }
    $used = @{ man = 0; woman = 0 }
    $jobs = @(for ($n = 0; $n -lt 1000; $n++) {
        $group = if (($n + [Math]::Floor($n/32)) % 2 -eq 0) { 'man' } else { 'woman' }
        $item = $candidates[$group][$used[$group]]
        $used[$group]++
        $item.File = '{0:d4}.jpg' -f ($n+1)
        $item
    })
    for ($n = 0; $n -lt $jobs.Count; $n += 6) {
        $batch = @($jobs[$n..([Math]::Min($n+5,$jobs.Count-1))])
        foreach ($download in (Read-Batch $batch)) {
            Save-Portrait $download.Bytes (Join-Path $dest $download.Item.File)
        }
        if ($n % 150 -eq 0) { Write-Host "Saved $($n+$batch.Count) / 1000 portraits" }
    }
    $manifest = @('file,source_body_row') + @($jobs | ForEach-Object { "$($_.File),$($_.Index)" })
    [IO.File]::WriteAllLines((Join-Path $root 'sources.csv'), [string[]]$manifest, [Text.UTF8Encoding]::new($false))
} finally { $client.Dispose() }
