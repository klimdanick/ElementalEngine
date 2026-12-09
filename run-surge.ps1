# Builds and runs Elemental Surge on Windows without Maven: fetches the LWJGL/JOML jars once, compiles engine + game with javac.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

$Lib = 'lib'
$Out = 'target/surge'
$Lwjgl = '3.3.6'
$Joml = '1.10.8'
$Maven = 'https://repo1.maven.org/maven2'
$Natives = if ($env:PROCESSOR_ARCHITECTURE -eq 'ARM64') { 'natives-windows-arm64' } else { 'natives-windows' }

$Javac = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/javac.exe' } else { 'javac' }
$Java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/java.exe' } else { 'java' }

$version = (cmd /c "`"$Javac`" -version 2>&1") -join ' '
if ($version -notmatch 'javac (\d+)' -or [int]$Matches[1] -lt 21) {
    Write-Error "JDK 21 or newer is required (the engine uses Java 21 APIs), found: $version. Set JAVA_HOME."
}

New-Item -ItemType Directory -Force $Lib | Out-Null
function Get-Jar([string]$Path) {
    $target = Join-Path $Lib (Split-Path $Path -Leaf)
    if (-not (Test-Path $target)) { Invoke-WebRequest -UseBasicParsing "$Maven/$Path" -OutFile $target }
}
foreach ($module in 'lwjgl', 'lwjgl-glfw', 'lwjgl-opengl', 'lwjgl-stb') {
    Get-Jar "org/lwjgl/$module/$Lwjgl/$module-$Lwjgl.jar"
    Get-Jar "org/lwjgl/$module/$Lwjgl/$module-$Lwjgl-$Natives.jar"
}
Get-Jar "org/joml/joml/$Joml/joml-$Joml.jar"

$classpath = (Get-ChildItem $Lib -Filter *.jar | Sort-Object Name | ForEach-Object FullName) -join ';'
if (Test-Path $Out) { Remove-Item -Recurse -Force $Out }
New-Item -ItemType Directory -Force $Out | Out-Null

# javac reads backslashes in argument files as escapes, so paths are written with forward slashes.
$sources = Join-Path $Out 'sources.txt'
Get-ChildItem -Recurse -Filter *.java -Path 'src/main/java', 'src/test/java/Surge' |
    ForEach-Object { '"' + ($_.FullName -replace '\\', '/') + '"' } |
    Set-Content -Encoding ascii $sources

& $Javac -d $Out -cp $classpath "@$sources"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $Java --enable-native-access=ALL-UNNAMED -cp "$Out;$classpath" Surge.ElementalSurge @args
exit $LASTEXITCODE
