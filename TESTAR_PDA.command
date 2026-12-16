#!/bin/zsh
set -e

cd -- "${0:A:h}"
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"

if [[ "${1:-}" == "--verificar-bd" ]]; then
    exec mvn -B -ntp compile org.codehaus.mojo:exec-maven-plugin:3.5.0:exec \
        -Dexec.executable="$JAVA_HOME/bin/java" \
        '-Dexec.args=-classpath %classpath com.gestaofinanceira.diagnostico.VerificarBaseDados'
fi

if [[ "${1:-}" == "--memoria" ]]; then
    exec mvn javafx:run -Djavafx.args=--memoria
fi

exec mvn javafx:run
