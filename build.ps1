param([string]$Sdk=$env:ANDROID_HOME,[string]$Tools='36.0.0',[string]$Platform='android-35',[string]$AndroidJar="",[string]$BuildDir="$PSScriptRoot\..\build")
$ErrorActionPreference="Stop"
function Assert-ToolExit { if ($LASTEXITCODE -ne 0){throw "Build step failed with code $LASTEXITCODE"} }
$toolsPath=Join-Path $Sdk "build-tools\$Tools"
if(!$AndroidJar){$AndroidJar=Join-Path $Sdk "platforms\$Platform\android.jar"}
$out=[IO.Path]::GetFullPath($BuildDir)
$dir=Join-Path $out ([guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Force -Path "$dir\classes","$dir\gen","$dir\dex"|Out-Null
& "$toolsPath\aapt2.exe" compile --dir "$PSScriptRoot\res" -o "$dir\resources.zip"
Assert-ToolExit
& "$toolsPath\aapt2.exe" link -o "$dir\raw.apk" -I $AndroidJar --manifest "$PSScriptRoot\AndroidManifest.xml" --java "$dir\gen" "$dir\resources.zip"
Assert-ToolExit
$source=(Get-ChildItem -Path "$PSScriptRoot\src","$dir\gen" -Filter "*.java" -Recurse).FullName
& javac --release 8 -encoding UTF-8 -classpath $AndroidJar -d "$dir\classes" @source
Assert-ToolExit
& jar cf "$dir\classes.jar" -C "$dir\classes" .
Assert-ToolExit
& java -Xmx512m -cp "$toolsPath\lib\d8.jar" com.android.tools.r8.D8 --lib $AndroidJar --min-api 28 --output "$dir\dex" "$dir\classes.jar"
Assert-ToolExit
& jar uf "$dir\raw.apk" -C "$dir\dex" classes.dex
Assert-ToolExit
& "$toolsPath\zipalign.exe" -f 4 "$dir\raw.apk" "$dir\aligned.apk"
Assert-ToolExit
$key="$out\local-signing.p12"
$pass="$out\key.txt"
if(!(Test-Path -LiteralPath $key)){
    [Guid]::NewGuid().ToString("N")|Set-Content -LiteralPath $pass -Encoding ascii
    & keytool -genkeypair -keystore $key -storepass:file $pass -alias local -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Campus Link Personal Build" -storetype PKCS12
    Assert-ToolExit
}
& java -jar "$toolsPath\lib\apksigner.jar" sign --ks $key --ks-pass "file:$pass" --out "$out\CampusLink.apk" "$dir\aligned.apk"
Assert-ToolExit
& java -jar "$toolsPath\lib\apksigner.jar" verify --verbose "$out\CampusLink.apk"
Assert-ToolExit
Write-Output "$out\CampusLink.apk"
