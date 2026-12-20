@echo off
cd /d "%~dp0"
python generate_assets.py || exit /b 1
call gradlew.bat build || exit /b 1
java -ea -cp build/libs/skyportal-1.0.0.jar Check.java
