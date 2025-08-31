package dev.miracode.redisqe.config.property;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "redisqe.connection")
@Getter
@Setter
public class RedisqeConnectionProperties {
  private String host = "localhost";
  private int port = 6379;
  private String username;
  private String password;
  private boolean enabled = true;
  private boolean ssl = false;
}
