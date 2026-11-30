# Ejecuta Maven sin tenerlo instalado: lo descarga la primera vez en backend\.maven
# Uso (desde la carpeta backend):  .\maven.bat spring-boot:run   |   .\maven.bat verify
$ErrorActionPreference = 'Stop'
$version = '3.9.11'
$carpeta = Join-Path $PSScriptRoot '.maven'
$mavenHome = Join-Path $carpeta "apache-maven-$version"

if (-not $env:JAVA_HOME) {
    $jdk = Get-ChildItem 'C:\Program Files\Eclipse Adoptium', 'C:\Program Files\Java' -Directory -Filter 'jdk*' -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | Select-Object -First 1
    if ($jdk) {
        $env:JAVA_HOME = $jdk.FullName
    } elseif (-not (Get-Command java -ErrorAction SilentlyContinue)) {
        Write-Error 'No encuentro Java. Instala un JDK 21 o superior (https://adoptium.net) y vuelve a probar.'
    }
}

if (-not (Test-Path (Join-Path $mavenHome 'bin\mvn.cmd'))) {
    Write-Host "Descargando Maven $version (solo la primera vez)..."
    New-Item -ItemType Directory -Force $carpeta | Out-Null
    $zip = Join-Path $carpeta 'maven.zip'
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest "https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/$version/apache-maven-$version-bin.zip" -OutFile $zip -UseBasicParsing
    Expand-Archive $zip -DestinationPath $carpeta -Force
    Remove-Item $zip
}

& (Join-Path $mavenHome 'bin\mvn.cmd') @args
exit $LASTEXITCODE
