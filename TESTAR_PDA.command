#!/bin/zsh
set -e

cd -- "${0:A:h}"
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"

exec mvn javafx:run
