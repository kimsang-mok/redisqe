package dev.miracode.redisqe.config;

import dev.miracode.redisqe.aop.RedisProjectionAspect;
import dev.miracode.redisqe.common.util.ReturnFieldUtil;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

@AutoConfiguration(
    after = RedisqeAutoConfiguration.class
)
@EnableAspectJAutoProxy(exposeProxy = true)
public class AopConfig {
  @Bean
  public RedisProjectionAspect redisProjectionAspect(ReturnFieldUtil returnFieldUtil) {
    return new RedisProjectionAspect((returnFieldUtil));
  }
}
