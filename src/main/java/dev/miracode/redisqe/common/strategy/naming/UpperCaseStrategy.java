package dev.miracode.redisqe.common.strategy.naming;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;

public class UpperCaseStrategy extends PropertyNamingStrategies.NamingBase {
  @Override
  public String translate(String input) {
    return input == null ? null : input.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
  }
}