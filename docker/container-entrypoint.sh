#!/bin/sh
set -eu

DB_HOST="${DB_HOST:-mysql}"
DB_NAME="${DB_NAME:-on_demand_delivery_db}"
DB_USER="${SPRING_DATASOURCE_USERNAME:-delivery_user}"
DB_PASSWORD="${SPRING_DATASOURCE_PASSWORD:?SPRING_DATASOURCE_PASSWORD is required}"

db_query() {
    mariadb --host="$DB_HOST" --user="$DB_USER" --password="$DB_PASSWORD" --database="$DB_NAME" "$@"
}

attempt=0
until mariadb-admin ping --host="$DB_HOST" --user="$DB_USER" --password="$DB_PASSWORD" --silent >/dev/null 2>&1; do
    attempt=$((attempt + 1))
    if [ "$attempt" -ge 60 ]; then
        echo "[startup] database did not become available" >&2
        exit 1
    fi
    sleep 2
done

initialized="$(db_query --batch --skip-column-names --execute "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'delivery_bundle_init'")"
if [ "$initialized" = "1" ]; then
    echo "[startup] database is already initialized"
else
    app_tables="$(db_query --batch --skip-column-names --execute "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name IN ('users', 'sessions', 'stripe_payment_methods', 'user_payment_methods', 'products', 'shopping_carts', 'cart_items', 'orders', 'order_items', 'delivery_tasks', 'delivery_task_orders', 'inventory_updates')")"
    if [ "$app_tables" = "0" ]; then
        echo "[startup] initializing database from the bundled schema and seed"
        db_query < /app/db/schema.sql
        db_query < /app/db/seed.sql
    elif [ "$app_tables" != "12" ]; then
        echo "[startup] database has a partial application schema; refusing to continue" >&2
        exit 1
    fi

    db_query --execute "CREATE TABLE IF NOT EXISTS delivery_bundle_init (id TINYINT NOT NULL PRIMARY KEY); INSERT IGNORE INTO delivery_bundle_init (id) VALUES (1)"
fi

exec /usr/bin/supervisord -n -c /etc/supervisor/supervisord.conf
