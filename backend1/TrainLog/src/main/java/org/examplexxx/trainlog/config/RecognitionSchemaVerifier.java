package org.examplexxx.trainlog.config;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;

/** 在 RabbitMQ 消费者启动前检查识别任务所依赖的旧库迁移。 */
@Component
public class RecognitionSchemaVerifier implements SmartInitializingSingleton {
    private final DataSource dataSource;

    public RecognitionSchemaVerifier(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void afterSingletonsInstantiated() {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            String catalog = connection.getCatalog();
            requireColumns(meta, catalog, "diet_recognition_task", "task_id", "eaten_date", "attempt_count",
                    "manual_retries", "delivery_id", "next_run_at", "dlq_received_at");
            requireColumns(meta, catalog, "diet_recognition_input", "task_id", "part_no", "source_part");
            requireColumns(meta, catalog, "diet_record", "recognition_task_id");
            requireUniqueColumn(meta, catalog, "diet_recognition_task", "delivery_id");
            requireUniqueColumn(meta, catalog, "diet_record", "recognition_task_id");
        } catch (SQLException ex) {
            throw new IllegalStateException("无法检查饮食识别数据库结构，请检查数据库连接", ex);
        }
    }

    private void requireColumns(DatabaseMetaData meta, String catalog, String table, String... required)
            throws SQLException {
        Set<String> found = new HashSet<>();
        try (ResultSet columns = meta.getColumns(catalog, null, table, "%")) {
            while (columns.next()) {
                found.add(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
            }
        }
        for (String column : required) {
            if (!found.contains(column)) {
                throw migrationRequired(table + "." + column);
            }
        }
    }

    private void requireUniqueColumn(DatabaseMetaData meta, String catalog, String table, String column)
            throws SQLException {
        Map<String, Set<String>> uniqueIndexes = new HashMap<>();
        try (ResultSet indexes = meta.getIndexInfo(catalog, null, table, true, false)) {
            while (indexes.next()) {
                String name = indexes.getString("INDEX_NAME");
                String indexedColumn = indexes.getString("COLUMN_NAME");
                if (name != null && indexedColumn != null && !indexes.getBoolean("NON_UNIQUE")) {
                    uniqueIndexes.computeIfAbsent(name, ignored -> new HashSet<>())
                            .add(indexedColumn.toLowerCase(Locale.ROOT));
                }
            }
        }
        if (uniqueIndexes.containsValue(Set.of(column))) {
            return;
        }
        throw migrationRequired(table + "." + column + " 唯一索引");
    }

    private IllegalStateException migrationRequired(String missing) {
        return new IllegalStateException("饮食识别数据库结构缺少 " + missing
                + "；请先执行 backend1/TrainLog/sql/diet_recognition_reliability.sql，再启动服务");
    }
}
