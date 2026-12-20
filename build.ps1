$ErrorActionPreference = 'Stop'
$sdk = $env:ANDROID_HOME
if (!$sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
$jdk = $env:JAVA_HOME
if (!$jdk) { $jdk = 'C:/Program Files/Android/Android Studio/jbr' }
$tools = Join-Path $sdk 'build-tools/35.0.1'
$android = Join-Path $sdk 'platforms/android-35/android.jar'
function Invoke-BuildTool($executable, [string[]]$arguments) {
    & $executable @arguments
    if ($LASTEXITCODE -ne 0) { throw "$executable failed ($LASTEXITCODE)" }
}
$env:JAVA_HOME = $jdk
$env:Path = "$jdk/bin;$env:Path"
Push-Location $PSScriptRoot
try {
    New-Item -Force -ItemType Directory build/classes,build/dex | Out-Null
    Invoke-BuildTool "$tools/aapt2.exe" @('compile','--dir','res','-o','build/resources.zip')
    Invoke-BuildTool "$tools/aapt2.exe" @('link','-I',$android,'--manifest','AndroidManifest.xml','-o','build/resources.apk','build/resources.zip')
    $sources = @(Get-ChildItem src/*.java | ForEach-Object FullName)
    Invoke-BuildTool "$jdk/bin/javac.exe" (@('--release','8','-encoding','UTF-8','-classpath',$android,'-d','build/classes') + $sources)
    $classes = @(Get-ChildItem build/classes -Recurse -Filter *.class | ForEach-Object FullName)
    Invoke-BuildTool "$tools/d8.bat" (@('--lib',$android,'--min-api','28','--output','build/dex') + $classes)
    Copy-Item build/resources.apk build/unaligned.apk -Force
    Invoke-BuildTool "$jdk/bin/jar.exe" @('uf','build/unaligned.apk','-C','build/dex','classes.dex')
    Invoke-BuildTool "$tools/zipalign.exe" @('-f','4','build/unaligned.apk','build/aligned.apk')
    $key = Join-Path $env:USERPROFILE '.android/recent-apps-closer.jks'
    if (!(Test-Path $key)) {
        New-Item -Force -ItemType Directory (Split-Path $key) | Out-Null
        Invoke-BuildTool "$jdk/bin/keytool.exe" @('-genkeypair','-keystore',$key,'-storepass','android','-keypass','android',
            '-alias','release','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=Recent Apps Closer')
    }
    Invoke-BuildTool "$tools/apksigner.bat" @('sign','--ks',$key,'--ks-pass','pass:android','--out','build/recent-apps-closer.apk','build/aligned.apk')
    Invoke-BuildTool "$tools/apksigner.bat" @('verify','--verbose','build/recent-apps-closer.apk')
} finally {
    Pop-Location
}
