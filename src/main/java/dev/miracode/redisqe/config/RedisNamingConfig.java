package dev.miracode.redisqe.config;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.PropertyNamingStrategy;
import dev.miracode.redisqe.common.strategy.naming.LowerCaseStrategy;
import dev.miracode.redisqe.common.strategy.naming.UpperCaseStrategy;
import dev.miracode.redisqe.common.strategy.naming.UpperSnakeCaseStrategy;
import dev.miracode.redisqe.config.property.RedisqeJsonProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(RedisqeJsonProperties.class)
public class RedisNamingConfig {
  @Bean("redisNamingStrategy")
  @ConditionalOnMissingBean(name = "redisNamingStrategy")
  public PropertyNamingStrategy redisNamingStrategy(RedisqeJsonProperties props) {
    log.info("Naming: {}", props.getNaming());

    switch (props.getNaming()) {
      case SNAKE_CASE:
        return PropertyNamingStrategies.SNAKE_CASE;
      case KEBAB_CASE:
        return PropertyNamingStrategies.KEBAB_CASE;
      case UPPER_SNAKE:
        return new UpperSnakeCaseStrategy();
      case LOWER_CASE:
        return new LowerCaseStrategy();
      case UPPER_CASE:
        return new UpperCaseStrategy();
      case CUSTOM:
        String fqcn = props.getCustomClass();
        if (fqcn == null || fqcn.isBlank()) {
          throw new IllegalStateException(
              "redisqe.json.naming=CUSTOM requires redisqe.json.custom-class"
          );
        }
        try {
          Class<?> clz = Class.forName(fqcn);
          return (PropertyNamingStrategy) clz.getDeclaredConstructor().newInstance();
        } catch (Exception e) {
          throw new IllegalStateException("Failed to instantiate custom strategy: " + fqcn, e);
        }
      case DEFAULT:
      default:
        return null;
    }
  }
}
