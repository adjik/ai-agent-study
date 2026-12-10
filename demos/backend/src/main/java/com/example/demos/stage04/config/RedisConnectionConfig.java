package com.example.demos.stage04.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.UnifiedJedis;

/**
 * 阶段 4 的 Redis 连接装配，路线 A / B 共用这一个 {@link UnifiedJedis}。
 * <p>
 * <b>为什么连接要单独一个类：</b>第 5 天的向量库（路线 A）和第 12 天的会话记忆仓库
 * 都要连同一个 Redis。连接是典型的「写入方 + 读取方共用」，所以放在 {@code stage04/config}，
 * 功能子包只 {@code @Autowired} 类型。
 * <p>
 * <b>{@code destroyMethod = "close"} 必须写。</b>{@code UnifiedJedis} 内部持有连接池，
 * 容器关闭时不关会留下悬空连接；内网 Redis 常常有连接数上限，反复重启后端就把它占满。
 * <p>
 * <b>为什么启动就 ping：</b>内网 Redis 最常见的故障是「端口通但密码错 / ACL 没权限 / 模块缺失」。
 * 等到第一次检索才抛异常，日志里只剩一句 500，排查成本高得多。这里启动时一次性说清 host、port
 * 和原始错误。写法照 {@code DeepSeekConfig} 的 {@code ApplicationRunner}。
 * <p>
 * S4-T2 · docs/stage-4.md 第 5 天 · notes/rag.md K10 K11
 */
@Configuration
public class RedisConnectionConfig implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RedisConnectionConfig.class);

    @Value("${stage04.redis.host}")
    private String host;

    @Value("${stage04.redis.port}")
    private int port;

    @Value("${stage04.redis.password}")
    private String password;

    @Value("${stage04.redis.database}")
    private int database;

    /**
     * 本阶段唯一的 Redis 客户端。
     * <p>
     * 不显式设 {@code protocol(RESP3)}：Jedis 7 在该项为 {@code null} 时不发 {@code HELLO}，
     * 走 RESP2，Redis 5.x 也能连。很多内网 Redis 版本低，强开 RESP3 会直接握手失败。
     */
    @Bean(destroyMethod = "close")
    UnifiedJedis unifiedJedis() {
        DefaultJedisClientConfig config = DefaultJedisClientConfig.builder()
                .password(StringUtils.hasText(password) ? password : null)
                .database(database)
                // 内网也要设超时，别用默认的无限等：Redis 挂了应该尽快失败而不是挂住 Tomcat 线程
                .connectionTimeoutMillis(3000)
                .socketTimeoutMillis(5000)
                .build();
        return new UnifiedJedis(new HostAndPort(host, port), config);
    }

    /**
     * 启动探活。失败直接让应用起不来——起来但检索全 500 更难排查。
     * <p>
     * <b>不要 try-with-resources 包住这个 Bean。</b>{@code unifiedJedis()} 是 CGLIB 代理，
     * 拿到的是容器单例；在这里 close 会把共享连接池关掉，后续所有操作都报
     * "connection pool is closed"。单例的关闭交给 {@code destroyMethod}。
     */
    @Override
    public void run(ApplicationArguments args) {
        try {
            unifiedJedis().ping();
        } catch (Exception e) {
            throw new IllegalStateException(
                    """
                            连不上 Redis（%s:%d，database=%d）。检查 REDIS_HOST / REDIS_PORT / REDIS_PASSWORD，
                            以及是否需要 VPN 或 IP 白名单。原始错误：%s
                            """
                            .formatted(host, port, database, e.getMessage()),
                    e);
        }
        log.info("redis connected: {}:{} db={}", host, port, database);
    }
}
