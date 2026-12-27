@echo off
REM Backwards-compatible branded entry point. optimize.cmd remains supported.
call "%~dp0optimize.cmd" %*
exit /b %ERRORLEVEL%
