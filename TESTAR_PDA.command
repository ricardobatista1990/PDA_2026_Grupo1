#!/bin/zsh
set -e
# O Finder pode iniciar a aplicação sem o Homebrew no PATH.
export PATH="$PATH:/opt/homebrew/bin:/usr/local/bin"

modo="${1:-}"
uso='Uso: ./TESTAR_PDA.command [--memoria | --preview | --check | --verificar-bd | --criar-admin | --ajuda]'
if (( $# > 1 )); then
    print -u2 -- "$uso"
    exit 2
fi

case "$modo" in
    --ajuda|--help|-h)
        print -- "$uso"
        exit 0
        ;;
    ""|--memoria|--preview|--check|--verificar-bd|--criar-admin) ;;
    *)
        print -u2 -- "$uso"
        exit 2
        ;;
esac

cd -- "${0:A:h}"
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"

# A configuração da equipa tem prioridade sobre a chave local deste Mac.
chave_local="$HOME/Library/Application Support/PDA/recuperacao.key"
if [[ -z "$RECUPERACAO_OTP_HMAC_SECRET" && -r "$chave_local" ]]; then
    export RECUPERACAO_OTP_HMAC_SECRET="$(< "$chave_local")"
fi

case "$modo" in
    --criar-admin)
        exec mvn -B -ntp compile org.codehaus.mojo:exec-maven-plugin:3.5.0:exec \
            -Dexec.inheritIo=true -Dexec.executable="$JAVA_HOME/bin/java" \
            '-Dexec.args=-classpath %classpath com.gestaofinanceira.view.CriarAdministrador'
        ;;
    --verificar-bd)
        exec mvn -B -ntp compile org.codehaus.mojo:exec-maven-plugin:3.5.0:exec \
            -Dexec.executable="$JAVA_HOME/bin/java" \
            '-Dexec.args=-classpath %classpath com.gestaofinanceira.diagnostico.VerificarBaseDados'
        ;;
    "")
        exec mvn javafx:run
        ;;
    *)
        exec mvn javafx:run "-Djavafx.args=$modo"
        ;;
esac
