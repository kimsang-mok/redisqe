package dev.miracode.redisqe.common.strategy.naming;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;

public class UpperSnakeCaseStrategy extends PropertyNamingStrategies.SnakeCaseStrategy {
  @Override
  public String translate(String input) {
    String snake = super.translate(input);
    return snake != null ? snake.toUpperCase() : null;
  }
}
