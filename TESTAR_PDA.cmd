@echo off
setlocal
cd /d "%~dp0"
if not "%~2"=="" goto ajuda
if "%~1"=="--testes" goto testes
if "%~1"=="--verificar-bd" goto diagnostico
if "%~1"=="--criar-admin" goto admin
if "%~1"=="--check" goto telas
if not "%~1"=="" goto ajuda
call mvn javafx:run
exit /b %errorlevel%
:testes
call mvn -B -ntp package
if errorlevel 1 exit /b 1
call mvn -B -ntp -Pjdbc-isolado test
if errorlevel 1 exit /b 1
:telas
call mvn -B -ntp javafx:run "-Djavafx.args=--check"
exit /b %errorlevel%
:diagnostico
mvn.cmd -B -ntp compile org.codehaus.mojo:exec-maven-plugin:3.5.0:exec -Dexec.executable=java "-Dexec.args=-classpath %%classpath com.gestaofinanceira.diagnostico.VerificarBaseDados"
exit /b %errorlevel%
:admin
mvn.cmd -B -ntp compile org.codehaus.mojo:exec-maven-plugin:3.5.0:exec -Dexec.inheritIo=true -Dexec.executable=java "-Dexec.args=-classpath %%classpath com.gestaofinanceira.view.CriarAdministrador"
exit /b %errorlevel%
:ajuda
echo Uso: TESTAR_PDA.cmd [--testes ^| --check ^| --verificar-bd ^| --criar-admin]
exit /b 2
