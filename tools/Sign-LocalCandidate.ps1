# Local Android candidate only. Run in PowerShell 7 on Windows under the same account for every update.
[CmdletBinding()]
param(
    [switch] $InitializeKey,
    [switch] $KeyOnly,
    [string] $OutputDirectory = "$env:LOCALAPPDATA\Thakkir\Releases\AndroidRC"
)
$ErrorActionPreference = "Stop"
if (-not $IsWindows) { throw "Windows DPAPI and PowerShell 7 are required." }
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$keys = [IO.Path]::GetFullPath("$env:LOCALAPPDATA\Thakkir\Signing\AndroidRC")
$out = [IO.Path]::GetFullPath($OutputDirectory)
foreach ($dir in $keys,$out) {
    if ($dir -eq $repo -or $dir.StartsWith($repo + '\', [StringComparison]::OrdinalIgnoreCase)) {
        throw "Keep keys and release output outside the repository."
    }
}
$java = "$env:JAVA_HOME\bin"
$tools = "$env:ANDROID_HOME\build-tools\36.0.0"
$aliasName = "thakkir-local-rc"
$store = "$keys\local-rc.p12"
$wrapped = "$keys\local-rc.dpapi"
$cert = "$keys\local-rc.der"
if ($env:THAKKIR_RC_SECRET) { throw "THAKKIR_RC_SECRET is reserved for this command." }
function Confirm-NativeResult([string] $Step) {
    if ($LASTEXITCODE -ne 0) { throw "$Step failed ($LASTEXITCODE)" }
}
try {
    if ($InitializeKey) {
        if ((Test-Path $store) -or (Test-Path $wrapped) -or (Test-Path $cert)) {
            throw "Candidate signing material already exists. Never overwrite it."
        }
        [void][IO.Directory]::CreateDirectory($keys)
        $env:THAKKIR_RC_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(36))
        $sealed = ConvertTo-SecureString $env:THAKKIR_RC_SECRET -AsPlainText -Force | ConvertFrom-SecureString
        [IO.File]::WriteAllText($wrapped, $sealed)
        & "$java\keytool.exe" -genkeypair -alias $aliasName -storetype PKCS12 -keystore $store -storepass:env THAKKIR_RC_SECRET -keyalg RSA -keysize 3072 -sigalg SHA256withRSA -validity 3650 -dname "CN=Thakkir local test,OU=Android candidate,O=Thakkir contributors"
        Confirm-NativeResult "Candidate key creation"
        & "$java\keytool.exe" -exportcert -alias $aliasName -keystore $store -storepass:env THAKKIR_RC_SECRET -file $cert
        Confirm-NativeResult "Public certificate export"
    } else {
        $secret = Get-Content -Raw -LiteralPath $wrapped | ConvertTo-SecureString
        $env:THAKKIR_RC_SECRET = [Net.NetworkCredential]::new('', $secret).Password
    }
    $expected = (Get-FileHash -Algorithm SHA256 -LiteralPath $cert).Hash
    if ($KeyOnly) { Write-Output "Local test certificate SHA-256 $expected"; return }
    $apk = "$repo\androidApp\build\outputs\apk\release\androidApp-release-unsigned.apk"
    $bundle = "$repo\androidApp\build\outputs\bundle\release\androidApp-release.aab"
    $info = & "$tools\aapt.exe" dump badging $apk
    Confirm-NativeResult "Package check"
    if (-not ($info -match "^package: name='com\.thakkir\.poc\.rc' ") -or ($info -match "application-debuggable")) {
        throw "Expected a non-debuggable local RC APK."
    }
    $archive = [IO.Compression.ZipFile]::OpenRead($bundle)
    try {
        $entry = $archive.GetEntry("base/manifest/AndroidManifest.xml")
        $reader = [IO.StreamReader]::new($entry.Open(), [Text.Encoding]::UTF8)
        try {
            if (-not $reader.ReadToEnd().Contains("com.thakkir.poc.rc")) { throw "Unexpected bundle identity" }
        } finally { $reader.Dispose() }
    } finally { $archive.Dispose() }
    [void][IO.Directory]::CreateDirectory($out)
    $signed = "$out\Thakkir-RC.apk"
    $aab = "$out\Thakkir-RC.aab"
    & "$tools\zipalign.exe" -c -P 16 4 $apk
    Confirm-NativeResult "APK alignment"
    & "$tools\apksigner.bat" sign --ks $store --ks-key-alias $aliasName --ks-pass env:THAKKIR_RC_SECRET --key-pass env:THAKKIR_RC_SECRET --out $signed $apk
    Confirm-NativeResult "APK signing"
    $signers = & "$tools\apksigner.bat" verify --verbose --print-certs $signed
    Confirm-NativeResult "APK signature verification"
    if (-not ($signers -match "certificate SHA-256 digest: $expected")) { throw "APK certificate mismatch" }
    & "$tools\zipalign.exe" -c -P 16 4 $signed
    Confirm-NativeResult "Signed APK alignment"
    & "$java\jarsigner.exe" -keystore $store -storepass:env THAKKIR_RC_SECRET -signedjar $aab $bundle $aliasName
    Confirm-NativeResult "AAB signing"
    $verification = & "$java\jarsigner.exe" "-J-Duser.language=en" -verify -keystore $store -storepass:env THAKKIR_RC_SECRET $aab $aliasName
    Confirm-NativeResult "AAB signature verification"
    if (-not ($verification -match "jar verified")) { throw "AAB signature missing" }
    $signer = & "$java\keytool.exe" "-J-Duser.language=en" -printcert -jarfile $aab
    Confirm-NativeResult "AAB certificate check"
    if (-not (($signer -replace ':','') -match "SHA256\s+$expected")) { throw "AAB certificate mismatch" }
    Get-FileHash -Algorithm SHA256 -LiteralPath $signed,$aab | ForEach-Object {
        "$($_.Hash)  $([IO.Path]::GetFileName($_.Path))"
    } | Set-Content -LiteralPath "$out\SHA256SUMS.txt"
    Write-Output "Verified local test APK and bundle in $out"
} finally {
    $env:THAKKIR_RC_SECRET = $null
}
