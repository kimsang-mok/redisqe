package dev.miracode.redisqe.config;

import com.redis.lettucemod.RedisModulesClient;
import com.redis.lettucemod.api.StatefulRedisModulesConnection;
import com.redis.lettucemod.api.sync.RedisModulesCommands;
import dev.miracode.redisqe.config.property.RedisqeConnectionProperties;
import io.lettuce.core.RedisURI;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.time.Duration;

@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(RedisqeConnectionProperties.class)
@ConditionalOnProperty(prefix = "redisqe.connection", name = "enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnMissingBean(RedisModulesCommands.class)
public class RedisqeModulesCommandsConfig implements DisposableBean {
  private RedisModulesClient client;
  private StatefulRedisModulesConnection<String, String> connection;

  @Bean
  @ConditionalOnMissingBean
  public RedisModulesClient redisModulesClient(RedisqeConnectionProperties props) {
    RedisURI.Builder b = RedisURI.builder()
        .withHost(props.getHost())
        .withPort(props.getPort());
    if (props.getUsername() != null) b.withAuthentication(props.getUsername(), props.getPassword());
    else if (props.getPassword() != null) b.withPassword(props.getPassword().toCharArray());
    b.withTimeout(Duration.ofSeconds(10));
    RedisURI uri = b.build();

    this.client = RedisModulesClient.create(uri);
    log.info("Creating to redis client (DEFAULT)");
    return this.client;
  }

  @Bean
  @ConditionalOnMissingBean
  public StatefulRedisModulesConnection<String, String> redisModulesConnection(RedisModulesClient client) {
    log.info("Connecting to redis (DEFAULT)");
    this.connection = client.connect();
    return this.connection;
  }

  @Bean
  public RedisModulesCommands<String, String> redisModulesCommands(
      StatefulRedisModulesConnection<String, String> conn
  ) {
    log.info("Getting RedisModuleCommands (DEFAULT)");
    return conn.sync();
  }

  @Override
  public void destroy() throws Exception {
    if (connection != null) connection.close();
    if (client != null) client.shutdown();
  }
}
