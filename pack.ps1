$dest = "d:\CKWApp_source.zip"
Compress-Archive -Path @(
    "d:\CKWApp\app\src",
    "d:\CKWApp\app\build.gradle.kts",
    "d:\CKWApp\gradle",
    "d:\CKWApp\build.gradle.kts",
    "d:\CKWApp\gradle.properties",
    "d:\CKWApp\gradlew",
    "d:\CKWApp\gradlew.bat",
    "d:\CKWApp\settings.gradle.kts"
) -DestinationPath $dest -Force
ls $dest | Select Name, @{N='Size(MB)';E={[math]::Round($_.Length/1MB,2)}}
