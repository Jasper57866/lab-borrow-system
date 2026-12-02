package com.quanta_ljz.labborrow;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置项改成了 ${ENV:默认值} 的形式，这里确认占位符能正确解析成可用的连接串（尤其是 URL 里的 & 不会被截断）。
 */
@SpringBootTest
class DataSourceConfigTest {

    @Autowired
    private DataSource dataSource;

    @Test
    void 数据源配置能正确解析() {
        HikariDataSource hikari = (HikariDataSource) dataSource;

        assertTrue(hikari.getJdbcUrl().startsWith("jdbc:mysql://"), hikari.getJdbcUrl());
        assertTrue(hikari.getJdbcUrl().contains("/lab_borrow?useUnicode=true&characterEncoding=utf-8&serverTimezone=Asia/Shanghai"),
                hikari.getJdbcUrl());

        assertFalse(hikari.getUsername().isBlank());
        assertEquals("com.mysql.cj.jdbc.Driver", hikari.getDriverClassName());
    }
}
