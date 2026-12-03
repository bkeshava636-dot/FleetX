@echo off
set NODE_PATH=.\functions\node_modules;%NODE_PATH%

echo Running Database Security Rules Emulator Test...
node test_rules_emulator.js
if %ERRORLEVEL% NEQ 0 (
  echo Database rules emulator tests failed!
  exit /b %ERRORLEVEL%
)

echo.
echo Running Cloud Functions and Firestore Emulator Test...
node test_functions_emulator.js
if %ERRORLEVEL% NEQ 0 (
  echo Cloud Functions emulator tests failed!
  exit /b %ERRORLEVEL%
)
