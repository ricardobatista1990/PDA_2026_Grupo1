#!/bin/zsh
set -e

cd -- "${0:A:h}"
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"

if [[ "${1:-}" == "--memoria" ]]; then
    exec mvn javafx:run -Djavafx.args=--memoria
fi

exec mvn javafx:run
