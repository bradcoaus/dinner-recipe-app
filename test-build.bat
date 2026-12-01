@echo off
set ANDROID_HOME=C:\Users\Brad\AppData\Local\Android\Sdk
cd C:\Users\Brad\agent-work\dinner-recipe-app
gradlew.bat clean assembleDebug -x lint --no-daemon