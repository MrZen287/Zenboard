$ErrorActionPreference = 'Stop'
if (!$env:JAVA_HOME) { $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr' }
if (!$env:GRADLE_USER_HOME) {
    $env:GRADLE_USER_HOME = "$env:USERPROFILE\.gradle"
}
if (!$env:ANDROID_HOME) {
    $env:ANDROID_HOME = $env:ANDROID_SDK_ROOT
    if (!$env:ANDROID_HOME) {
        $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
    }
}
$gradle = (Get-ChildItem "$env:GRADLE_USER_HOME\wrapper\dists\gradle-9.6.0-bin" -Recurse -Filter gradle.bat | Select-Object -First 1).FullName
if (!$gradle) { throw 'Gradle 9.6.0 missing. Check GRADLE_USER_HOME.' }
