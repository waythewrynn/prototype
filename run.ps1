$env:JAVA_HOME = "C:\Users\m-alili\.jdks\ms-17.0.20"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$MVN = "C:\Program Files\JetBrains\IntelliJ IDEA 2025.1.1.1\plugins\maven\lib\maven3\bin\mvn.cmd"
Set-Location $PSScriptRoot
& $MVN spring-boot:run -o
