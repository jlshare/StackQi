package com.jlshare.auth.session.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.lettuce.core.cluster.api.async.RedisClusterAsyncCommands;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 用登录会话练习 Redis Hash。一个 Redis key 对应一张 Map，里面有多个字段和值。
 * 例如 testKey 是整条会话的 key，sid 是其中一个字段，session-001 是它的值。
 */
@SpringBootTest(classes = RedisAutoConfiguration.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class SessionManageRedisUtilTest {

    private final String keyPrefix = "jlpro:redis-practice:session:" + UUID.randomUUID();
    private final String testKey = keyPrefix + ":hash";
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private StringRedisTemplate redis;

    // 三个类型参数分别是 Redis key、Hash 字段名、Hash 字段值。
    private HashOperations<String, String, String> hash;

    @BeforeEach
    void setUp() {
        hash = redis.opsForHash();
    }

    @AfterEach
    void deletePracticeKey() {
        redis.delete(testKey);
    }

    @Test
    void putAndGetField() {
        // HSET key field value 写字段。给同一个字段再次赋值会覆盖原值。
        hash.put(testKey, "sid", "session-001");
        hash.put(testKey, "deviceType", "WEB");

        // HGET key field 只读取指定字段，字段不存在时返回 null。
        assertEquals("session-001", hash.get(testKey, "sid"));
        assertNull(hash.get(testKey, "deviceId"));

        hash.put(testKey, "deviceType", "MOBILE");
        assertEquals("MOBILE", hash.get(testKey, "deviceType"));
        assertEquals("session-001", hash.get(testKey, "sid"));
    }

    @Test
    void writeAndReadMultipleFields() {
        Map<String, String> session = Map.of(
                "sid", "session-001",
                "deviceId", "browser-A",
                "deviceType", "WEB"
        );

        hash.putAll(testKey, session);

        // HGETALL 读取整张 Hash，得到一个 Map。
        assertEquals(session, hash.entries(testKey));

        // HMGET 按请求顺序返回字段值，缺失字段的位置保留 null。
        List<String> values = hash.multiGet(testKey, List.of("deviceType", "version", "sid"));
        assertEquals(Arrays.asList("WEB", null, "session-001"), values);
    }

    @Test
    void initializeAndIncrementVersion() {
        // HSETNX 只在字段不存在时写入，适合初始化示例版本号。
        assertEquals(Boolean.TRUE, hash.putIfAbsent(testKey, "version", "1"));
        assertEquals(Boolean.FALSE, hash.putIfAbsent(testKey, "version", "100"));
        assertEquals("1", hash.get(testKey, "version"));

        // HINCRBY 在 Redis 中原子增加字段值，返回增加后的数值。
        assertEquals(2L, hash.increment(testKey, "version", 1L));
        assertEquals("2", hash.get(testKey, "version"));
    }

    @Test
    void deleteFieldAndDeleteWholeHash() {
        hash.putAll(testKey, Map.of("sid", "session-001", "deviceId", "browser-A"));

        // HEXISTS 检查字段，HDEL 删除字段并返回实际删除的字段数量。
        assertEquals(Boolean.TRUE, hash.hasKey(testKey, "deviceId"));
        assertEquals(1L, hash.delete(testKey, "deviceId", "missingField"));
        assertEquals(Boolean.FALSE, hash.hasKey(testKey, "deviceId"));
        assertEquals("session-001", hash.get(testKey, "sid"));

        // DEL 删除整个 Redis key，里面剩下的字段也会一起消失。
        assertEquals(Boolean.TRUE, redis.delete(testKey));
        assertTrue(hash.entries(testKey).isEmpty());
    }

    @Test
    void expireWholeHash() {
        hash.putAll(testKey, Map.of("sid", "session-001", "deviceType", "WEB"));
        assertEquals(-1L, redis.getExpire(testKey)); // -1 表示 key 存在且没有过期时间。

        // TTL 设置在整个 Redis key 上。会话到期后，所有字段一起消失。
        Duration ttl = Duration.ofSeconds(3);
        assertEquals(Boolean.TRUE, redis.expire(testKey, ttl));

        // HSET 更新字段时，已经设置在整个 Hash 上的 TTL 会继续倒计时。
        hash.put(testKey, "deviceType", "MOBILE");
        Long remainingMillis = redis.getExpire(testKey, TimeUnit.MILLISECONDS);
        assertNotNull(remainingMillis);
        assertTrue(remainingMillis > 0 && remainingMillis <= ttl.toMillis());

        await().atMost(Duration.ofSeconds(6))
                .until(() -> Boolean.FALSE.equals(redis.hasKey(testKey)));
        assertEquals(-2L, redis.getExpire(testKey)); // -2 表示 key 已不存在。
        assertTrue(hash.entries(testKey).isEmpty());
    }

    @Test
    void storeNestedDeviceAsJsonString() throws JsonProcessingException {
        hash.put(testKey, "sid", "session-001");

        // Redis Hash 的每个字段值都是字符串。用 JSON 字符串保存设备对象。
        Map<String, String> device = Map.of("id", "browser-A", "type", "WEB");
        String deviceJson = objectMapper.writeValueAsString(device);
        hash.put(testKey, "device", deviceJson);

        // HGET 读出整个 device 字段，再在 Java 中读取 JSON 内部的属性。
        String storedDevice = hash.get(testKey, "device");
        assertEquals(deviceJson, storedDevice);
        JsonNode deviceDetails = objectMapper.readTree(storedDevice);
        assertEquals("browser-A", deviceDetails.get("id").asText());
        assertEquals("WEB", deviceDetails.get("type").asText());
    }

    @Test
    void compareHashAndJsonStringMemory() throws JsonProcessingException {
        // 使用等长的 key，并给两种表示写入相同的数据。
        String jsonKey = keyPrefix + ":json";
        Map<String, String> session = new HashMap<>(Map.of(
                "sid", "session-001",
                "deviceId", "browser-A",
                "deviceType", "WEB",
                "userAgent", "PracticeBrowser/1.0"
        ));

        try {
            writeAndMeasureSession("Short fields", session, jsonKey);

            // 单个值变长时，观察 Redis 是否为 Hash 切换内部编码。
            session.put("userAgent", "PracticeBrowser/1.0 " + "x".repeat(100));
            writeAndMeasureSession("Long field", session, jsonKey);
        } finally {
            redis.delete(jsonKey);
        }
    }

    private void writeAndMeasureSession(String label, Map<String, String> session, String jsonKey)
            throws JsonProcessingException {
        hash.putAll(testKey, session);
        redis.opsForValue().set(jsonKey, objectMapper.writeValueAsString(session));

        // MEMORY USAGE 结果受 Redis 版本、编码和分配器影响，只验证能读到测量值。
        printMemoryUsage(label + " Hash", testKey);
        printMemoryUsage(label + " JSON String", jsonKey);
    }

    private void printMemoryUsage(String label, String key) {
        // 通过项目配置的 Lettuce 连接执行 MEMORY USAGE 和 OBJECT ENCODING。
        redis.execute((RedisCallback<Void>) connection -> {
            byte[] rawKey = redis.getStringSerializer().serialize(key);
            @SuppressWarnings("unchecked")
            var commands = (RedisClusterAsyncCommands<byte[], byte[]>) connection.getNativeConnection();
            Long bytes = commands.memoryUsage(rawKey).toCompletableFuture()
                    .orTimeout(2, TimeUnit.SECONDS).join();
            String encoding = commands.objectEncoding(rawKey).toCompletableFuture()
                    .orTimeout(2, TimeUnit.SECONDS).join();
            assertNotNull(bytes);
            assertTrue(bytes > 0);
            System.out.printf("%s %d bytes (%s)%n", label, bytes, encoding);
            return null;
        });
    }
}
