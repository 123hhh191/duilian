#!/usr/bin/env bash
# From PowerShell at the project root: wsl -d Ubuntu -- bash scripts/init-db.sh init
set -euo pipefail
umask 077

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
container=${MYSQL_CONTAINER:-mysql8}
snapshot="$root/scripts/database.local/current.sql.gz"
action=${1:-init}
database=${2:-intelligent_couplet}

if [[ $action == restore && $# == 3 ]]; then
  snapshot=$3
  set -- "$1" "$2"
fi

if (( $# > 2 )) || [[ ! $database =~ ^[a-zA-Z0-9_]{1,64}$ ]]; then
  echo "Usage: bash scripts/init-db.sh {init|snapshot|restore} [database_name]" >&2
  exit 2
fi

# Use the MySQL container's own credentials without putting the password in command arguments.
dbtool() {
  docker exec -i "$container" sh -ec 'export MYSQL_PWD="${MYSQL_ROOT_PASSWORD:?Missing container MySQL root password}"; exec "$@"' sh "$@"
}
sql() { dbtool mysql --user=root --default-character-set=utf8mb4 --batch --skip-column-names "$@"; }

case "$action" in
  snapshot)
    # Legacy model_config also has a credential column. Never export a populated legacy secret.
    if [[ $(sql "$database" -e 'SELECT COUNT(*) FROM model_config WHERE credential_ciphertext IS NOT NULL') != 0 ]]; then
      echo "Legacy model_config credentials found. Snapshot cancelled." >&2
      exit 1
    fi
    mkdir -p -- "$(dirname -- "$snapshot")"
    temp=$(mktemp "${snapshot}.XXXXXX")
    trap 'rm -f -- "$temp"' EXIT
    dump=(mysqldump --user=root --default-character-set=utf8mb4 --single-transaction --quick
          --hex-blob --no-tablespaces --set-gtid-purged=OFF --skip-add-drop-table)
    {
      dbtool "${dump[@]}" --ignore-table="$database.deepseek_credential" "$database" || exit 1
      dbtool "${dump[@]}" --no-data "$database" deepseek_credential || exit 1
      echo 'INSERT INTO deepseek_credential (id, ciphertext) VALUES (1, NULL);'
    } | gzip -c > "$temp"
    gzip -t "$temp"
    mv -- "$temp" "$snapshot"
    echo "Snapshot saved: $snapshot"
    ;;
  init|restore)
    if [[ $action == init ]]; then
      # Validate the tracked artwork before creating the database.
      (cd "$root" && sha256sum --check --status scripts/demo-templates.sha256)
      asset_dir=${COUPLET_TEMPLATE_ASSET_DIR:-"$root/backend/couplet-assets.local"}
      mkdir -p -- "$asset_dir"
      while read -r digest relative; do
        target="$asset_dir/$digest.png"
        if [[ ! -e $target ]]; then
          tmp_asset=$(mktemp "$asset_dir/.demo-XXXXXX")
          trap 'rm -f -- "$tmp_asset"' EXIT
          cp -- "$root/$relative" "$tmp_asset"
          mv -n -- "$tmp_asset" "$target"
          rm -f -- "$tmp_asset"
          trap - EXIT
        fi
        actual=$(sha256sum -- "$target")
        [[ ${actual%% *} == "$digest" ]] || { echo "Incorrect template asset: $target" >&2; exit 1; }
      done < "$root/scripts/demo-templates.sha256"
    else
      [[ -r $snapshot ]] || { echo "Missing private snapshot: $snapshot" >&2; exit 1; }
      gzip -t "$snapshot"
    fi
    # Refuse an existing database, including the developer's live database.
    sql -e "CREATE DATABASE \`$database\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
    if [[ $action == init ]]; then
      sql "$database" < "$root/scripts/demo-v11.sql"
    else
      gzip -dc "$snapshot" | sql "$database"
    fi
    [[ $(sql "$database" -e 'SELECT COUNT(*) FROM deepseek_credential WHERE id=1 AND ciphertext IS NULL') == 1 ]]
    echo "Initialized $database. DeepSeek API Key is unconfigured."
    ;;
  *) echo "Usage: bash scripts/init-db.sh {init|snapshot|restore} [database_name]" >&2; exit 2 ;;
esac
