@echo off
set JAVA_HOME=C:\PhilcoOS\.toolchain\jdk17\jdk-17.0.21+9
set GRADLE_USER_HOME=C:\PhilcoOS\.toolchain\gradle-home
set ANDROID_HOME=C:\PhilcoOS\.toolchain\android-sdk
cd /d C:\PhilcoOS\source\philco-home
call C:\PhilcoOS\.toolchain\gradle-8.9\bin\gradle.bat assembleRelease lintRelease --offline --no-daemon
