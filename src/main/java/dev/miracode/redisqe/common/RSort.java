package dev.miracode.redisqe.common;

public record RSort(
    String field,
    boolean ascending
) {
  public static RSort asc(String f) {
    return new RSort(f, true);
  }

  public static RSort desc(String f) {
    return new RSort(f, false);
  }
}
