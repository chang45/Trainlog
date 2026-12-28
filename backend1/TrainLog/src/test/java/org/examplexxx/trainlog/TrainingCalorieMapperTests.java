package org.examplexxx.trainlog;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.examplexxx.trainlog.entity.TrainingRecord;
import org.examplexxx.trainlog.mapper.TrainingCalorieMapper;
import org.examplexxx.trainlog.mapper.TrainingRecordMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.examplexxx.trainlog.constant.TrainingCalorieConstant.*;
import static org.junit.jupiter.api.Assertions.*;

/** 真实 MySQL 事务测试，测试账号与记录在结束时统一回滚。 */
@EnabledIfEnvironmentVariable(named = "TRAINLOG_CALORIE_SQL_TEST", matches = "true")
class TrainingCalorieMapperTests {
    @Test void claimExpiryManualOverrideAndFailureAreAtomic() throws Exception {
        var env = System.getenv();
        String url = "jdbc:mysql://" + env.get("TRAINLOG_DATASOURCE_HOST") + ":"
                + env.get("TRAINLOG_DATASOURCE_PORT") + "/" + env.get("TRAINLOG_DATASOURCE_DATABASE")
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        var source = new UnpooledDataSource("com.mysql.cj.jdbc.Driver", url,
                env.get("TRAINLOG_DATASOURCE_USERNAME"), env.get("TRAINLOG_DATASOURCE_PASSWORD"));
        var configuration = new Configuration(new Environment("calorie-sql-test", new JdbcTransactionFactory(), source));
        configuration.setMapUnderscoreToCamelCase(true);
        for (String name : new String[]{"TrainingRecordMapper", "TrainingCalorieMapper"}) {
            String path = "mapper/" + name + ".xml";
            try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
                new XMLMapperBuilder(stream, configuration, path, configuration.getSqlFragments()).parse();
            }
        }
        try (var session = new SqlSessionFactoryBuilder().build(configuration).openSession(false)) {
            try {
                long userId;
                try (var insert = session.getConnection().prepareStatement(
                        "INSERT INTO sys_user(username,password_hash,enabled,created_at) VALUES(?,?,0,NOW(6))",
                        Statement.RETURN_GENERATED_KEYS)) {
                    insert.setString(1, "calorie-test-" + UUID.randomUUID().toString().substring(0, 12));
                    insert.setString(2, "test-only-disabled-login");
                    assertEquals(1, insert.executeUpdate());
                    try (var keys = insert.getGeneratedKeys()) {
                        assertTrue(keys.next());
                        userId = keys.getLong(1);
                    }
                }
                var records = session.getMapper(TrainingRecordMapper.class);
                var jobs = session.getMapper(TrainingCalorieMapper.class);
                var record = new TrainingRecord();
                record.setUserId(userId);
                record.setTitle("SQL test");
                record.setCategory("STRENGTH");
                record.setType("CHEST");
                record.setTrainingDate(LocalDate.now());
                record.setDurationMinutes(30);
                record.setSets(4);
                record.setReps(8);
                record.setCreatedAt(LocalDateTime.now());
                record.setUpdatedAt(LocalDateTime.now());
                record.setCalorieStatus(PENDING);
                record.setCalorieJobId(UUID.randomUUID().toString());
                record.setCalorieAttempts(0);
                assertEquals(1, records.insert(record));
                Long id = record.getId();
                String token = record.getCalorieJobId();
                assertEquals(1, jobs.claim(id, token, 0, MAX_ATTEMPTS, LEASE_SECONDS));
                assertEquals(0, jobs.claim(id, token, 0, MAX_ATTEMPTS, LEASE_SECONDS));
                assertEquals(userId, jobs.claimed(id, token, 1).getUserId());
                try (var expire = session.getConnection().prepareStatement(
                        "UPDATE training_record SET calorie_available_at=DATE_SUB(NOW(6), INTERVAL 1 SECOND) WHERE id=?")) {
                    expire.setLong(1, id);
                    expire.executeUpdate();
                }
                session.clearCache();
                assertEquals(1, jobs.claim(id, token, 1, MAX_ATTEMPTS, LEASE_SECONDS));
                assertEquals(0, jobs.complete(id, token, 1, 99, "AI"));
                assertEquals(1, jobs.complete(id, token, 2, 160, "FORMULA"));
                assertEquals(160, records.findById(id, userId).getCalories());
                // 重新编辑产生新的任务版本，旧任务迟到不能覆盖手工填写的数值。
                String freshToken = UUID.randomUUID().toString();
                record.setCalories(null);
                record.setCalorieStatus(PENDING);
                record.setCalorieSource(null);
                record.setCalorieJobId(freshToken);
                record.setCalorieAttempts(0);
                assertEquals(1, records.update(record));
                assertEquals(1, jobs.claim(id, freshToken, 0, MAX_ATTEMPTS, LEASE_SECONDS));
                record.setCalories(123);
                record.setCalorieStatus(READY);
                record.setCalorieSource(MANUAL);
                record.setCalorieJobId(null);
                assertEquals(1, records.update(record));
                assertEquals(0, jobs.complete(id, freshToken, 1, 999, "AI"));
                assertEquals(123, records.findById(id, userId).getCalories());
                record.setCalories(null);
                record.setCalorieStatus(PENDING);
                record.setCalorieSource(null);
                record.setCalorieJobId(token = UUID.randomUUID().toString());
                record.setCalorieAttempts(MAX_ATTEMPTS - 1);
                records.update(record);
                assertEquals(1, jobs.claim(id, token, MAX_ATTEMPTS - 1, MAX_ATTEMPTS, LEASE_SECONDS));
                assertEquals(1, jobs.fail(id, token, MAX_ATTEMPTS, MAX_ATTEMPTS, RETRY_SECONDS));
                assertEquals(FAILED, records.findById(id, userId).getCalorieStatus());
            } finally {
                session.rollback(true);
            }
        }
    }
}
