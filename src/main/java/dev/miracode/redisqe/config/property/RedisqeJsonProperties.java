package dev.miracode.redisqe.config.property;

import dev.miracode.redisqe.common.strategy.naming.RedisNaming;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "redisqe.json")
@Getter
@Setter
public class RedisqeJsonProperties {
  private RedisNaming naming = RedisNaming.DEFAULT;

  private String customClass;
}
