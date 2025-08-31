package dev.miracode.redisqe.common;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

public final class RQuery {
  private final List<String> must = new ArrayList<>();
  private final List<String> mustNot = new ArrayList<>();

  private RQuery() {
  }

  public static RQuery builder() {
    return new RQuery();
  }

  public RQuery must(String clause) {
    if (!clause.isBlank()) {
      must.add(groupIfNeeded(clause));
    }
    return this;
  }

  public RQuery mustNot(String clause) {
    if (!clause.isBlank()) {
      mustNot.add(groupIfNeeded(clause));
    }
    return this;
  }

  public RQuery mustAny(Collection<String> clauses) {
    if (!clauses.isEmpty()) {
      must.add("(" + String.join(" | ", clauses) + ")");
    }
    return this;
  }

  /**
   * render the final rediSearch query string
   */
  public String build() {
    List<String> parts = new ArrayList<>(must);
    parts.addAll(mustNot.stream().map(s -> "-" + s).toList());
    return parts.isEmpty() ? "*" : String.join(" ", parts);
  }


  private static String groupIfNeeded(String s) {
    String t = s.trim();
    if (t.startsWith("(") && t.endsWith(")")) return t;
    if (t.contains(" ") || t.contains("|")) return "(" + t + ")";
    return t;
  }

  public static String text(String field, String phrase) {
    if (phrase == null || phrase.isBlank()) {
      return "";
    }
    return "@" + field + ":\"" + escapeQuotes(phrase) + "\"";

  }

  public static String tagEq(String field, String value) {
    if (value == null || value.isBlank()) {
      return "";
    }
    return "@" + field + ":{" + escapeTag(value) + "}";
  }

  public static String tagIn(String field, Collection<String> values) {
    return "@" + field + ":{" + values.stream().map(RQuery::escapeTag).collect(Collectors.joining("|")) + "}";
  }

  public static String numRange(String field, Number minInclusive, Number maxInclusive) {
    return "@" + field + ":[ " + minInclusive + " " + maxInclusive + " ]";
  }

  public static String any(String... parts) {
    return String.join(" ", parts);
  }

  public static String numRangeMinEx() throws Exception {
    throw new Exception("Not implemented");
  }

  public static String numRangeMaxEx() throws Exception {
    throw new Exception("Not implemented");
  }

  public static String numRangeMinMaxEx() throws Exception {
    throw new Exception("Not implemented");
  }

  private static String escapeTag(String v) {
    // Escape Redis TAG special characters: , . < > { } [ ] " ' : ; | = ( ) @ - whitespace
    return v.replaceAll("([,\\.<>\\{\\}\\[\\]\"':;|=()@\\\\\\-\\s])", "\\\\$1");
  }

  private static String escapeQuotes(String s) {
    return s.replace("\"", "\\\"");
  }
}
