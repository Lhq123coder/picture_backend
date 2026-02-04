package com.lhq.picturebackend;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

@SpringBootTest
class PictureBackendApplicationTests {

        // 注入 StringRedisTemplate（项目中实际使用的Redis模板）
        @Autowired
        private StringRedisTemplate stringRedisTemplate;

        @Test
        void redisDemo() {
            System.out.println(123);
            // 1. 写入 Redis
            stringRedisTemplate.opsForValue().set("demo:key", "Hello Redis!");

            // 2. 读取 Redis
            String value = stringRedisTemplate.opsForValue().get("demo:key");
            System.out.println("从 Redis 读取到的值：" + value);

            // 3. 设置过期时间（10 秒）
            stringRedisTemplate.expire("demo:key", 10, TimeUnit.SECONDS);

            // 4. 验证 key 是否存在
            Boolean exists = stringRedisTemplate.hasKey("demo:key");
            System.out.println("key 是否存在：" + exists);

            // 5. 删除 key
            stringRedisTemplate.delete("demo:key");
            System.out.println("删除后 key 是否存在：" + stringRedisTemplate.hasKey("demo:key"));
        }
    

}
