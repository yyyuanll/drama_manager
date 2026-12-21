package com.dmstore.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.dmstore.entity.DmSkill;
import com.dmstore.mapper.DmSkillMapper;
import com.dmstore.service.support.DmSkillMatcher;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 依赖真实 MySQL 8.0.16+ 的隔离测试库（勿连真实业务库）。
 * 通过环境变量启用：TEST_DB_URL / TEST_DB_USER / TEST_DB_PASSWORD。
 * 执行方式：TEST_DB_URL=jdbc:mysql://... ./mvnw -Dtest=RoleSchedulingMySqlTest test
 *
 * 覆盖开发计划 7.5 中 D05（技能唯一键）、D08（员工乐观锁并发）、M07（跨日半开区间冲突）、
 * M13（相邻时段可同时成功）。并发用例使用两个独立连接、两个线程同步起跑。
 */
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class RoleSchedulingMySqlTest {

    private static final long STORE = 900000L;
    private static final long SCRIPT = 900001L;
    private static final long CHAR_LEAD = 900002L;
    private static final long CHAR_SUPPORT = 900003L;
    private static final long DM = 900004L;

    private String url;
    private String user;
    private String password;

    @BeforeEach
    void setUp() {
        url = System.getenv("TEST_DB_URL");
        user = System.getenv().getOrDefault("TEST_DB_USER", "root");
        password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        purge();
        seed();
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    private void exec(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }

    private long insertId(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private void purge() {
        try (Connection c = open()) {
            c.setAutoCommit(true);
            for (String sql : List.of(
                    "DELETE FROM schedule_character_assignment WHERE store_id=" + STORE,
                    "DELETE FROM `schedule` WHERE store_id=" + STORE,
                    "DELETE FROM script_night_override WHERE store_id=" + STORE,
                    "DELETE FROM script_night_tier WHERE store_id=" + STORE,
                    "DELETE FROM dm_skill WHERE dm_id=" + DM,
                    "DELETE FROM dm_staff WHERE store_id=" + STORE,
                    "DELETE FROM script_character WHERE store_id=" + STORE,
                    "DELETE FROM `script` WHERE store_id=" + STORE)) {
                try (Statement st = c.createStatement()) {
                    st.executeUpdate(sql);
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("无法清理测试数据，请确认连接的是隔离测试库", e);
        }
    }

    private void seed() {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            exec(c, "INSERT INTO dm_staff(dm_id,store_id,name,status,joined_at,row_version,deleted) VALUES(?,?,?,?,?,?,?)",
                    DM, STORE, "并发甲", 1, LocalDate.of(2026, 1, 1), 0, 0);
            exec(c, "INSERT INTO `script`(script_id,store_id,name,type,difficulty,duration_hours,player_min,player_max,status,row_version,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                    SCRIPT, STORE, "并发本", 1, 3, 3.0, 1, 6, 1, 0, 0);
            exec(c, "INSERT INTO script_character(character_id,store_id,script_id,name,role_type,sort_order,role_pay_cents,night_eligible,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?,?)",
                    CHAR_LEAD, STORE, SCRIPT, "主角", 1, 0, 10000, 1, 0);
            exec(c, "INSERT INTO script_character(character_id,store_id,script_id,name,role_type,sort_order,role_pay_cents,night_eligible,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?,?)",
                    CHAR_SUPPORT, STORE, SCRIPT, "配角", 2, 1, 6000, 1, 0);
            c.commit();
        } catch (SQLException e) {
            throw new IllegalStateException("无法准备测试夹具", e);
        }
    }

    // D05：删除后再加同一技能两次不撞唯一键；类型 1/2 保留
    @Test
    void D05_deleteAndReAddSameSkillNoUniqueKeyCollision() throws SQLException {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            insertId(c, "INSERT INTO dm_skill(skill_id,dm_id,skill_type,ref_id,ref_name,proficiency,character_id,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?)",
                    900101L, DM, 3, SCRIPT, "主角", 2, CHAR_LEAD, 0);
            // 逻辑删除：active_target_id 变为 NULL，释放唯一键
            exec(c, "UPDATE dm_skill SET deleted=1 WHERE skill_id=?", 900101L);
            // 再次新增同一目标：不应抛唯一键冲突
            exec(c, "INSERT INTO dm_skill(skill_id,dm_id,skill_type,ref_id,ref_name,proficiency,character_id,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?)",
                    900102L, DM, 3, SCRIPT, "主角", 2, CHAR_LEAD, 0);
            c.commit();

            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM dm_skill WHERE dm_id=? AND skill_type=3 AND character_id=? AND deleted=0")) {
                ps.setLong(1, DM);
                ps.setLong(2, CHAR_LEAD);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    assertThat(rs.getInt(1)).isEqualTo(1);
                }
            }
        }
    }

    // D08：两个管理员用同版本修改，只有一个版本成功
    @Test
    void D08_concurrentVersionBumpOnlyOneSucceeds() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            futures.add(pool.submit(() -> {
                try (Connection c = open()) {
                    c.setAutoCommit(true);
                    ready.countDown();
                    go.await();
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE dm_staff SET row_version=row_version+1 WHERE dm_id=? AND store_id=? AND row_version=0 AND deleted=0")) {
                        ps.setLong(1, DM);
                        ps.setLong(2, STORE);
                        if (ps.executeUpdate() == 1) {
                            success.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }));
        }
        ready.await();
        go.countDown();
        for (Future<?> f : futures) {
            f.get();
        }
        pool.shutdown();
        assertThat(success.get()).isEqualTo(1);
    }

    // M07：跨日冲突按半开区间判断；相邻接场不冲突
    @Test
    void M07_crossDayHalfOpenInterval() throws SQLException {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            insertSchedule(c, 900201L, "2026-12-31", "21:00:00", "2027-01-01", "02:00:00");
            c.commit();

            // 请求 2027-01-01 00:30 ~ 02:00：与既有场次重叠 → 有冲突
            assertThat(countOverlap(c, "2027-01-01 00:30:00", "2027-01-01 02:00:00")).isEqualTo(1);
            // 请求 2027-01-01 02:00 ~ 03:00：紧邻 → 无冲突
            assertThat(countOverlap(c, "2027-01-01 02:00:00", "2027-01-01 03:00:00")).isZero();
            // 前一天 00:30 无冲突
            assertThat(countOverlap(c, "2026-12-30 00:30:00", "2026-12-30 02:00:00")).isZero();
        }
    }

    // M13：相邻时段两条创建可同时成功（无唯一键阻挡）
    @Test
    void M13_adjacentSchedulesBothInsert() throws SQLException {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            insertSchedule(c, 900301L, "2026-12-31", "14:00:00", "2026-12-31", "17:00:00");
            insertSchedule(c, 900302L, "2026-12-31", "17:00:00", "2026-12-31", "20:00:00");
            c.commit();
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM `schedule` WHERE store_id=? AND deleted=0")) {
                ps.setLong(1, STORE);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    assertThat(rs.getInt(1)).isEqualTo(2);
                }
            }
        }
    }

    private void insertSchedule(Connection c, long id, String date, String start, String endDate, String end)
            throws SQLException {
        exec(c, "INSERT INTO `schedule`(schedule_id,store_id,script_id,schedule_date,start_time,end_date,end_time," +
                        "player_count,script_name_snapshot,night_rule_snapshot,status,row_version,created_by,deleted) " +
                        "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                id, STORE, SCRIPT, LocalDate.parse(date), java.sql.Time.valueOf(start),
                LocalDate.parse(endDate), java.sql.Time.valueOf(end), 6, "并发本", "{}", 1, 0, 1L, 0);
    }

    // E01：真实 MyBatis-Plus Mapper + LambdaQueryWrapper 验证整本 character_id=NULL、
    // 具体角色覆盖整本、类型 1 不参与、软删技能不产生资格、不生成派生技能
    @Test
    void E01_dmSkillMapperWholeBookSpecificSoftDeleteIntegration() throws Exception {
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("DELETE FROM dm_skill WHERE dm_id=" + DM);
            }
            // 整本（character_id=NULL）2 星
            exec(c, "INSERT INTO dm_skill(skill_id,dm_id,skill_type,ref_id,ref_name,proficiency,character_id,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?)",
                    900401L, DM, 2, SCRIPT, "并发本", 2, null, 0);
            // 具体角色船长 4 星（覆盖整本的 2 星）
            exec(c, "INSERT INTO dm_skill(skill_id,dm_id,skill_type,ref_id,ref_name,proficiency,character_id,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?)",
                    900402L, DM, 3, SCRIPT, "主角", 4, CHAR_LEAD, 0);
            // 类型 1 即使 ref_id 恰好等于剧本 ID 也不参与
            exec(c, "INSERT INTO dm_skill(skill_id,dm_id,skill_type,ref_id,ref_name,proficiency,character_id,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?)",
                    900403L, DM, 1, SCRIPT, "推理", 3, null, 0);
            // 软删除的具体角色技能不产生资格
            exec(c, "INSERT INTO dm_skill(skill_id,dm_id,skill_type,ref_id,ref_name,proficiency,character_id,deleted) " +
                            "VALUES(?,?,?,?,?,?,?,?)",
                    900404L, DM, 3, SCRIPT, "配角", 3, CHAR_SUPPORT, 1);
            c.commit();
        }

        DriverManagerDataSource ds = new DriverManagerDataSource(url, user, password);
        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(ds);
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        configuration.addMapper(DmSkillMapper.class);
        factoryBean.setConfiguration(configuration);
        SqlSessionFactory factory = factoryBean.getObject();
        try (SqlSession session = factory.openSession(true)) {
            DmSkillMapper mapper = session.getMapper(DmSkillMapper.class);
            DmSkillMatcher matcher = new DmSkillMatcher(mapper);
            List<DmSkill> skills = matcher.loadEffectiveSkills(
                    STORE, SCRIPT, List.of(DM), List.of(CHAR_LEAD, CHAR_SUPPORT));
            assertThat(skills).hasSize(2);
            assertThat(skills).extracting(DmSkill::getSkillType)
                    .containsExactlyInAnyOrder(2, 3);

            Map<Long, Map<Long, Integer>> matrix = matcher.buildMatrix(skills, List.of(CHAR_LEAD, CHAR_SUPPORT));
            assertThat(matrix.get(CHAR_LEAD).get(DM)).isEqualTo(4);   // 具体角色覆盖整本
            assertThat(matrix.get(CHAR_SUPPORT).get(DM)).isEqualTo(2); // 整本动态覆盖，软删角色技能不生效

            try (PreparedStatement ps = session.getConnection().prepareStatement(
                    "SELECT COUNT(*) FROM dm_skill WHERE dm_id=? AND deleted=0")) {
                ps.setLong(1, DM);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    // 查询不生成派生行：仍只有主动写入的 3 条有效记录
                    assertThat(rs.getInt(1)).isEqualTo(3);
                }
            }
        }
    }

    /** 半开区间 [start, end) 时间窗口冲突计数（仅按排班时间窗，不含角色分配） */
    private int countOverlap(Connection c, String requestStart, String requestEnd) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM `schedule` s WHERE s.store_id=? AND s.deleted=0 AND s.status IN (1,2,3,4) " +
                        "AND s.starts_at < ? AND s.ends_at > ?")) {
            ps.setLong(1, STORE);
            ps.setString(2, requestEnd);
            ps.setString(3, requestStart);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }
}
