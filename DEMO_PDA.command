#!/bin/bash
# Instância MySQL exclusiva da demonstração. Nunca lê as credenciais da escola.
set -euo pipefail
export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
umask 077
cd "$(dirname "$0")"
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
base="$HOME/.pda-margem/demo"
mkdir -p "$base"
bin="$(brew --prefix mysql@8.4)/bin"
socket="$base/demo.sock"
cliente=("$bin/mysql" --no-defaults --protocol=SOCKET --socket="$socket" -uroot)
if [[ "${1:-}" == --parar ]]; then
    "$bin/mysqladmin" --defaults-file="$base/admin.cnf" --socket="$socket" -uroot shutdown
    exit
fi
if [[ ! -d "$base/mysql" ]]; then
    "$bin/mysqld" --no-defaults --initialize-insecure --datadir="$base/mysql" --log-error="$base/mysql.log"
fi
servidor=("$bin/mysqld" --no-defaults --datadir="$base/mysql" --socket="$socket" --mysqlx=OFF
    --log-error="$base/mysql.log" --pid-file="$base/demo.pid" --daemonize)
if [[ ! -f "$base/admin.cnf" ]]; then
    "${servidor[@]}" --skip-networking
    admin=$(openssl rand -hex 24)
    openssl rand -hex 24 > "$base/cliente"
    "${cliente[@]}" < database/gestao_financeira_sql.sql
    "${cliente[@]}" <<SQL
CREATE USER 'pda_demo'@'127.0.0.1' IDENTIFIED BY '$(cat "$base/cliente")';
GRANT SELECT, INSERT, UPDATE, DELETE ON gestao_financeira.* TO 'pda_demo'@'127.0.0.1';
ALTER USER 'root'@'localhost' IDENTIFIED BY '$admin';
SQL
    printf '[client]\npassword=%s\n' "$admin" > "$base/admin.cnf"
    "$bin/mysqladmin" --defaults-file="$base/admin.cnf" --socket="$socket" -uroot shutdown
fi
if ! "$bin/mysqladmin" --defaults-file="$base/admin.cnf" --socket="$socket" -uroot ping --silent >/dev/null 2>&1; then
    "${servidor[@]}" --bind-address=127.0.0.1 --port=33467 --skip-name-resolve
fi
export DB_PASSWORD="$(cat "$base/cliente")"
# Atualiza também as demonstrações locais criadas antes das notas e do histórico.
"$bin/mysql" --defaults-file="$base/admin.cnf" --protocol=SOCKET --socket="$socket" -uroot gestao_financeira < database/PDA_D08_D10.sql
export PDA_DEMO_LOCAL=1
if [[ ! -f "$base/pronto" ]]; then
    mvn -B -ntp test-compile org.codehaus.mojo:exec-maven-plugin:3.5.0:exec \
        -Dexec.classpathScope=test -Dexec.executable="$JAVA_HOME/bin/java" \
        '-Dexec.args=-classpath %classpath com.gestaofinanceira.demo.DadosDemo'
    touch "$base/pronto"
fi
echo "Contas locais em $base/contas.txt"
if [[ "${1:-}" != --preparar ]]; then exec ./TESTAR_PDA.command; fi
