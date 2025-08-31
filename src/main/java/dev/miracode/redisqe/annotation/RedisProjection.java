package dev.miracode.redisqe.annotation;

import java.lang.annotation.*;

/**
 * Should be applied to repository methods to indicate that the returned search results should be
 * projected into a DTO.
 *
 * <p>Use {@code dto()} to specify the target class. optionally, we can override field paths via
 * {@code fields()} in the form "$.json.path:alias".  if left empty, the aspect infers the paths
 * from the DTO’s {@link RedisField} annotations and naming strategy.</p>
 */
@Target({ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RedisProjection {
  /**
   * target DTO class to map rows into.
   */
  Class<?> dto();

  /**
   * optional explicit projections in the form of "$.json.path:alias".
   * if supplied, these take precedence over {@link RedisField#path()}.
   */
  String[] fields() default {};
}
