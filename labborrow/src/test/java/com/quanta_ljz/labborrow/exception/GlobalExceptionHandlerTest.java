package com.quanta_ljz.labborrow.exception;

import com.quanta_ljz.labborrow.common.Result;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.MyBatisSystemException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 只验证异常处理器本身：数据库异常必须变成 503 + 通用提示，不能把内部细节回给前端。
 */
class GlobalExceptionHandlerTest {

    @RestController
    static class BoomController {

        @GetMapping("/boom/db")
        public Result<Void> db() {
            throw new CannotGetJdbcConnectionException("Access denied for user 'root'@'localhost'");
        }

        @GetMapping("/boom/unknown")
        public Result<Void> unknown() {
            throw new IllegalStateException("内部细节：表 t_equipment 不存在");
        }

        /** 线上真实的形态：MyBatis 把 JDBC 异常包成 MyBatisSystemException */
        @GetMapping("/boom/mybatis")
        public Result<Void> mybatis() {
            throw new MyBatisSystemException(
                    new CannotGetJdbcConnectionException("Access denied for user 'root'@'localhost'"));
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new BoomController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void 数据库异常返回503且不泄露内部信息() throws Exception {
        mvc.perform(get("/boom/db"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("数据库暂时不可用，请稍后重试"))
                .andExpect(jsonPath("$.message", not(containsString("root"))))
                .andExpect(jsonPath("$.message", not(containsString("Access denied"))))
                .andExpect(jsonPath("$.traceId").value(containsString("trace-")));
    }

    @Test
    void 未知异常返回500且不泄露堆栈信息() throws Exception {
        mvc.perform(get("/boom/unknown"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("服务器内部错误，请稍后重试"))
                .andExpect(jsonPath("$.message", not(containsString("t_equipment"))));
    }

    @Test
    void MyBatis包装后的数据库异常也返回503() throws Exception {
        mvc.perform(get("/boom/mybatis"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value("数据库暂时不可用，请稍后重试"));
    }
}
