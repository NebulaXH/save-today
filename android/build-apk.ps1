$ErrorActionPreference = "Stop"

$jdkBin = "C:\Program Files\Microsoft\jdk-17.0.12.7-hotspot\bin"
$javac = Join-Path $jdkBin "javac.exe"
$java = Join-Path $jdkBin "java.exe"
$keytool = Join-Path $jdkBin "keytool.exe"

$bt = "D:\android\sdk\build-tools\android-14"
$aapt2 = Join-Path $bt "aapt2.exe"
$d8Jar = Join-Path $bt "lib\d8.jar"
$zipalign = Join-Path $bt "zipalign.exe"
$apksignerJar = Join-Path $bt "lib\apksigner.jar"
$lambdaStubs = Join-Path $bt "core-lambda-stubs.jar"

$platDir = Get-ChildItem "D:\android\sdk\platforms" -Directory | Select-Object -First 1
$androidJar = Join-Path $platDir.FullName "android.jar"

$proj = "E:\Gemini\save-today-app"
$ghRepo = Join-Path $proj "gh-repo"
$build = Join-Path $proj "build"
$genSrc = Join-Path $build "gen"
$classes = Join-Path $build "classes"
$dexOut = Join-Path $build "dex"
$distDir = Join-Path $proj "dist"

$ks = if ($env:SAVETODAY_KEYSTORE) { $env:SAVETODAY_KEYSTORE } else { Join-Path $proj "savetoday-release.keystore" }
$ksAlias = if ($env:SAVETODAY_KEY_ALIAS) { $env:SAVETODAY_KEY_ALIAS } else { "savetoday" }
$ksPass = $env:SAVETODAY_KS_PASS
$keyPass = if ($env:SAVETODAY_KEY_PASS) { $env:SAVETODAY_KEY_PASS } else { $ksPass }

if (-not $ksPass) {
  $sec = Read-Host "Enter keystore password (or set SAVETODAY_KS_PASS)" -AsSecureString
  $bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
  try { $ksPass = [System.Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr) }
  finally { [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
  $keyPass = $ksPass
}
if (-not $ksPass) { throw "Keystore password is required via SAVETODAY_KS_PASS or interactive prompt" }

# Sync single-source-of-truth HTML from gh-repo/docs/index.html to android assets
$docsHtml = Join-Path $ghRepo "docs\index.html"
if (Test-Path $docsHtml) {
  Copy-Item $docsHtml (Join-Path $proj "assets\index.html") -Force
  Copy-Item $docsHtml (Join-Path $ghRepo "android\assets\index.html") -Force
}
Copy-Item (Join-Path $proj "src\com\guian\savetoday\MainActivity.java") (Join-Path $ghRepo "android\src\com\guian\savetoday\MainActivity.java") -Force
Copy-Item (Join-Path $proj "AndroidManifest.xml") (Join-Path $ghRepo "android\AndroidManifest.xml") -Force
Copy-Item (Join-Path $proj "build-apk.ps1") (Join-Path $ghRepo "android\build-apk.ps1") -Force

Remove-Item $build -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $genSrc, $classes, $dexOut, $distDir | Out-Null

if (-not (Test-Path $ks)) {
  & $keytool -genkeypair -noprompt -keystore $ks -storepass $ksPass -alias $ksAlias -keypass $keyPass -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=SaveToday, OU=App, O=Community, L=CN, ST=CN, C=CN"
  if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}

& $aapt2 compile --dir (Join-Path $proj "res") -o (Join-Path $build "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

$unaligned = Join-Path $build "app-unaligned.apk"
& $aapt2 link -o $unaligned `
  -I $androidJar `
  --manifest (Join-Path $proj "AndroidManifest.xml") `
  --java $genSrc `
  -A (Join-Path $proj "assets") `
  --min-sdk-version 24 `
  --target-sdk-version 34 `
  --version-code 4 `
  --version-name "1.1.1" `
  (Join-Path $build "res.zip")
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

$javaFiles = @(
  (Join-Path $proj "src\com\guian\savetoday\MainActivity.java"),
  (Join-Path $genSrc "com\guian\savetoday\R.java")
)
& $javac -source 8 -target 8 -encoding UTF-8 -bootclasspath "$androidJar;$lambdaStubs" -d $classes $javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

$classFiles = @(Get-ChildItem $classes -Recurse -Filter *.class | ForEach-Object { $_.FullName })
& $java -Xmx512m -cp $d8Jar com.android.tools.r8.D8 --min-api 24 --lib $androidJar --output $dexOut @classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open($unaligned, [System.IO.Compression.ZipArchiveMode]::Update)
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, (Join-Path $dexOut "classes.dex"), "classes.dex") | Out-Null
$zip.Dispose()

$aligned = Join-Path $build "app-aligned.apk"
& $zipalign -f -p 4 $unaligned $aligned
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

$outApk = Join-Path $distDir "今日省钱.apk"
$hadKsEnv = Test-Path Env:SAVETODAY_KS_PASS
$hadKeyEnv = Test-Path Env:SAVETODAY_KEY_PASS
$prevKsEnv = $env:SAVETODAY_KS_PASS
$prevKeyEnv = $env:SAVETODAY_KEY_PASS
$env:SAVETODAY_KS_PASS = $ksPass
$env:SAVETODAY_KEY_PASS = $keyPass
try {
  & $java -jar $apksignerJar sign --ks $ks --ks-pass "env:SAVETODAY_KS_PASS" --ks-key-alias $ksAlias --key-pass "env:SAVETODAY_KEY_PASS" --out $outApk $aligned
  if ($LASTEXITCODE -ne 0) { throw "apksigner sign failed" }
} finally {
  if ($hadKsEnv) { $env:SAVETODAY_KS_PASS = $prevKsEnv } else { Remove-Item Env:SAVETODAY_KS_PASS -ErrorAction SilentlyContinue }
  if ($hadKeyEnv) { $env:SAVETODAY_KEY_PASS = $prevKeyEnv } else { Remove-Item Env:SAVETODAY_KEY_PASS -ErrorAction SilentlyContinue }
}

& $java -jar $apksignerJar verify --verbose $outApk
if ($LASTEXITCODE -ne 0) { throw "apksigner verify failed" }

Copy-Item $outApk (Join-Path $ghRepo "dist\今日省钱.apk") -Force
Copy-Item $outApk "C:\Users\14386\Desktop\今日省钱.apk" -Force
Write-Host "SAVETODAY_APK_OK: $outApk ($( (Get-Item $outApk).Length ) bytes)"
