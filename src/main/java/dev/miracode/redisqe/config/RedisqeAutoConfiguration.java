package dev.miracode.redisqe.config;

import com.fasterxml.jackson.databind.*;
import com.redis.lettucemod.api.sync.RedisModulesCommands;
import dev.miracode.redisqe.common.introspector.RedisFieldIntrospector;
import dev.miracode.redisqe.common.util.RedisJsonUtil;
import dev.miracode.redisqe.common.util.ReturnFieldUtil;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = RedisqeModulesCommandsConfig.class)
@ConditionalOnBean(RedisModulesCommands.class)
public class RedisqeAutoConfiguration {

  @Bean
  public RedisJsonUtil redisJsonUtil(
      ObjectMapper defaultMapper,
      @Qualifier("redisNamingStrategy") ObjectProvider<PropertyNamingStrategy> namingBean
  ) {
    ObjectMapper redisOm = defaultMapper.copy();
    ObjectMapper projectionOm = defaultMapper.copy();

    redisOm.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    redisOm.setAnnotationIntrospector(AnnotationIntrospector.pair(
        new RedisFieldIntrospector(),
        redisOm.getSerializationConfig().getAnnotationIntrospector()
    ));
    redisOm.findAndRegisterModules();
    redisOm.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    PropertyNamingStrategy strategy = namingBean.getIfAvailable();
    if (strategy != null) {
      redisOm.setPropertyNamingStrategy(strategy);
    }

    return new RedisJsonUtil(redisOm, projectionOm);
  }

  @Bean
  public ReturnFieldUtil returnFieldUtil(RedisJsonUtil redisJsonUtil) {
    return new ReturnFieldUtil(redisJsonUtil);
  }
}
