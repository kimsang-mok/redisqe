package dev.miracode.redisqe.common;

import java.util.Objects;

public class ReturnField {
  private final String path;
  private final String alias;

  private ReturnField(String path, String alias) {
    if (path == null || path.isBlank()) {
      throw new IllegalArgumentException("Path must not be blank");
    }
    this.path = path;
    this.alias = (alias != null && !alias.isBlank()) ? alias : null;
  }

  public static ReturnField of(String path) {
    return new ReturnField(path, null);
  }

  public ReturnField as(String alias) {
    return new ReturnField(path, alias);
  }

  public String path() {
    return path;
  }

  public String aliasOrTail() {
    if (alias != null) {
      return alias;
    }
    int dot = path.lastIndexOf('.');
    return (dot >= 0 && dot < path.length() - 1) ? path.substring(dot + 1) : path.replace("$.", "");
  }

  @Override
  public String toString() {
    return path + (alias != null ? (" AS " + alias) : "");
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof ReturnField)) return false;
    return path.equals(((ReturnField) o).path) && Objects.equals(alias, ((ReturnField) o).alias);
  }

  @Override
  public int hashCode() {
    return Objects.hash(path, alias);
  }
}
