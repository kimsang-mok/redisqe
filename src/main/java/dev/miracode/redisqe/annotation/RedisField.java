package dev.miracode.redisqe.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a DTO field as corresponding to a Redis JSON property.
 * <p>
 * • {@code value()} specifies the leaf name of the Redis JSON property.
 * • {@code path()} specifies an explicit JSONPath (including the "$." prefix) for nested properties.
 * <p>
 * if both are empty, name will be derived from the Java property name using the configured
 * {@link com.fasterxml.jackson.databind.PropertyNamingStrategy}.
 */
@Target({ElementType.FIELD, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RedisField {
  /** name of the Redis JSON field. leave blank to derive from Java name. */
  String value() default "";

  /** full JSONPath (e.g. "$.REQUEST_INFO.headers.X-Request-Id") for nested fields. */
  String path() default "";
}
