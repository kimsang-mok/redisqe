package dev.miracode.redisqe.deserializer.annotation;

import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import dev.miracode.redisqe.deserializer.JsonObjectOrStringToMapDeserializer;

import java.lang.annotation.*;

@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotationsInside
@JsonDeserialize(using = JsonObjectOrStringToMapDeserializer.class)
public @interface JsonStringToMap {
}
