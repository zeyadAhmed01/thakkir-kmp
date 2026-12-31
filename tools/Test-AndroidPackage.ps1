# Inspect final APK or AAB entries, including decompressed assets and ELF load segments.
[CmdletBinding()]
param([Parameter(Mandatory)][string] $Package)
$ErrorActionPreference = 'Stop'
$path = (Resolve-Path -LiteralPath $Package).Path
$prefix = if ($path.EndsWith('.aab')) { 'base/' } else { '' }
$hashes = @{
    'assets/bukhari0.txt' = 'bef82fd01b3f0eb9545de45730a29dabe7daa98c9f5c7619a794ae4ff6aceff0'
    'assets/bukhari1.txt' = '26a3cb0bb8718db36715765d28a8c201d6c0a77739fffe091c00d890643837f8'
    'assets/muslim0.txt' = '399ac842f07b4ef035e3a958ebda2f3d690edb4bde59b22cc6063278f2a93e18'
    'assets/muslim1.txt' = '84e700d63dda503fc6058cfe31af121bbae1d6bc2cef48d033ce58e07b442d39'
    'assets/quran.txt' = 'bf4f57b968d03f4131c070b1e285da9be0e0a108a21c910e872801ca273312c8'
    'assets/quran-data.xml' = '8867c1d88191472adec9db694b3cd9f135b1a2ef580574d32cf888dcb22c5c7a'
    'res/raw/adhan.ogg' = '3b350bc210d657727578ed977e32323c06b63c2088c3ebcea9fc9afb7d487702'
}
function Get-EntryDigest($Entry) {
    if (!$Entry) { throw 'Archive entry missing' }
    $stream = $Entry.Open()
    try { (Get-FileHash -InputStream $stream -Algorithm SHA256).Hash }
    finally { $stream.Dispose() }
}
function Confirm-LoadSegments($Entry) {
    $stream = $Entry.Open()
    $bytes = [IO.MemoryStream]::new()
    try {
        $stream.CopyTo($bytes)
        $elf = $bytes.ToArray()
    } finally { $stream.Dispose(); $bytes.Dispose() }
    if ([BitConverter]::ToUInt32($elf,0) -ne 0x464c457f -or $elf[5] -ne 1) { throw 'Expected little-endian ELF' }
    if ($elf[4] -eq 2) {
        $offset = [BitConverter]::ToUInt64($elf,32)
        $header = 54
    } elseif ($elf[4] -eq 1) {
        $offset = [BitConverter]::ToUInt32($elf,28)
        $header = 42
    } else { throw 'Unsupported ELF class' }
    $size = [BitConverter]::ToUInt16($elf,$header)
    $count = [BitConverter]::ToUInt16($elf,($header+2))
    $loads = 0
    for ($index = 0; $index -lt $count; $index++) {
        $start = $offset + $index * $size
        if ([BitConverter]::ToUInt32($elf,$start) -ne 1) { continue }
        $loads++
        $align = if ($elf[4] -eq 2) { [BitConverter]::ToUInt64($elf,($start+48)) }
                 else { [BitConverter]::ToUInt32($elf,($start+28)) }
        if ($align -lt 16384) { throw "ELF segment alignment $align in $($Entry.FullName)" }
    }
    if (!$loads) { throw "Missing load segments in $($Entry.FullName)" }
}

$zip = [IO.Compression.ZipFile]::OpenRead($path)
try {
    foreach ($name in $hashes.Keys) {
        $entry = $zip.GetEntry($prefix + $name)
        # Optimized resources may be renamed by AAPT.
        if (!$entry -and $name.EndsWith('.ogg')) {
            $audio = @($zip.Entries | Where-Object { $_.FullName -like "$($prefix)res/*.ogg" })
            if ($audio.Count -eq 1) { $entry = $audio[0] }
        }
        if (!$entry -or (Get-EntryDigest $entry) -ne $hashes[$name]) { throw "Asset mismatch for $name" }
    }
    $licenses = Get-ChildItem "$PSScriptRoot/../androidApp/src/main/assets/licenses/*.txt"
    foreach ($file in $licenses) {
        $entry = $zip.GetEntry($prefix + 'assets/licenses/' + $file.Name)
        if ((Get-EntryDigest $entry) -ne (Get-FileHash $file.FullName).Hash) { throw "Notice mismatch for $file" }
    }
    $libs = @($zip.Entries | Where-Object { $_.FullName -like "$($prefix)lib/*.so" })
    if (!$libs.Count) { throw 'Expected bundled SQLite' }
    foreach ($lib in $libs) { Confirm-LoadSegments $lib }
    Write-Output "Verified $($hashes.Count) assets, $($licenses.Count) notices, $($libs.Count) ELF libraries in $path"
} finally { $zip.Dispose() }
