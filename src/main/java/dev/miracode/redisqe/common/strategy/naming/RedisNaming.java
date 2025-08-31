package dev.miracode.redisqe.common.strategy.naming;

public enum RedisNaming {
  DEFAULT,           // no change
  SNAKE_CASE,        // e.g., first_name
  KEBAB_CASE,        // e.g., first-name
  UPPER_SNAKE,       // e.g., FIRST_NAME
  LOWER_CASE,        // e.g., firstname
  UPPER_CASE,        // e.g., FIRSTNAME
  CUSTOM
}
