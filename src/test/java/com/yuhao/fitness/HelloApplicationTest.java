package com.yuhao.fitness;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 上下文冒烟测试：仅验证 Spring 容器能否正常加载，不涉及业务逻辑。
 */
@SpringBootTest
class HelloApplicationTest {

    @Test
    void contextLoads() {
    }
}
// mvn spring-boot:run