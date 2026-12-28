# 需要 JDK 17 和 Android SDK。优先使用当前仓库的命令行工具。
$ErrorActionPreference='Stop'
Push-Location $PSScriptRoot
try {
    $tools=Join-Path (Split-Path -Parent $PSScriptRoot) '.tools\android'
    $jdk=Join-Path $env:USERPROFILE '.jdks\corretto-17.0.21.1'
    if (Test-Path "$jdk\bin\javac.exe") { $env:JAVA_HOME=$jdk }
    if (Test-Path "$tools\platforms\android-35\android.jar") {
        $env:ANDROID_HOME=$tools
        $env:ANDROID_USER_HOME="$tools\user"
        $env:GRADLE_USER_HOME="$tools\gradle-home"
    }
    $gradle="$tools\gradle-8.11.1\bin\gradle.bat"
    if (!(Test-Path $gradle)) { $gradle="$PSScriptRoot\gradlew.bat" }
    $buildTools="$env:ANDROID_HOME\build-tools\35.0.0"
    $env:PATH="$env:JAVA_HOME\bin;$env:PATH"
    if (!(Test-Path app/src/debug/res/raw/lan_cert.crt)) { throw '请先执行 docker/prepare.ps1' }
    & $gradle '-PtrainlogLan=true' :app:assembleRelease --console=plain
    if ($LASTEXITCODE) { throw '构建失败' }

    # 签名密钥单独保存，不放入 APK、版本库或 Docker 镜像。
    New-Item -ItemType Directory -Force .signing,docker/download | Out-Null
    if (!(Test-Path .signing/trainlog.p12)) {
        if (Test-Path .signing/pass) { throw '找不到原签名密钥，请检查备份' }
        $secret=New-Object byte[] 36
        $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
        $rng.GetBytes($secret)
        $rng.Dispose()
        [Convert]::ToBase64String($secret) | Set-Content -Encoding ascii .signing/pass
        & "$env:JAVA_HOME\bin\keytool.exe" -genkeypair -keyalg RSA -keysize 3072 -validity 10950 -alias trainlog -keystore .signing/trainlog.p12 -storetype PKCS12 -storepass:file .signing/pass -dname 'CN=TrainLog Mobile'
        if ($LASTEXITCODE) { throw '签名密钥生成失败' }
    }
    $apk='app/build/outputs/apk/release/TrainLog.apk'
    & "$buildTools\apksigner.bat" sign --ks .signing/trainlog.p12 --ks-pass file:.signing/pass --ks-key-alias trainlog --out $apk app/build/outputs/apk/release/app-release-unsigned.apk
    if ($LASTEXITCODE) { throw '签名失败' }
    & "$buildTools\apksigner.bat" verify --verbose $apk
    if ($LASTEXITCODE) { throw '签名验证失败' }
    & "$buildTools\zipalign.exe" -c -P 16 4 $apk
    if ($LASTEXITCODE) { throw '对齐检查失败' }
    $version=(Get-Content app/build/outputs/apk/release/output-metadata.json -Raw | ConvertFrom-Json).elements[0].versionName
    if ($version -notmatch '^\d+\.\d+\.\d+$') { throw '无法读取版本号' }
    $package="docker/download/TrainLog-$version.apk"
    Copy-Item $apk $package -Force
    Get-FileHash $package
} finally { Pop-Location }
