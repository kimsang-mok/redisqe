package dev.miracode.redisqe.common.introspector;

import com.fasterxml.jackson.databind.PropertyName;
import com.fasterxml.jackson.databind.introspect.Annotated;
import com.fasterxml.jackson.databind.introspect.JacksonAnnotationIntrospector;
import dev.miracode.redisqe.annotation.RedisField;

public class RedisFieldIntrospector extends JacksonAnnotationIntrospector {
  @Override
  public PropertyName findNameForSerialization(Annotated a) {
    RedisField rf = _findAnnotation(a, RedisField.class);
    if (rf != null && !rf.value().isEmpty()) {
      return PropertyName.construct(rf.value());
    }
    return super.findNameForSerialization(a);
  }

  @Override
  public PropertyName findNameForDeserialization(Annotated a) {
    RedisField rf = _findAnnotation(a, RedisField.class);
    if (rf != null && !rf.value().isEmpty()) {
      return PropertyName.construct(rf.value());
    }
    return super.findNameForDeserialization(a);
  }

}
