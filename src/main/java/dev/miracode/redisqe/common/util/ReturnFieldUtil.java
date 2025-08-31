package dev.miracode.redisqe.common.util;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.PropertyNamingStrategy;
import dev.miracode.redisqe.annotation.RedisField;
import dev.miracode.redisqe.common.ReturnField;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

public class ReturnFieldUtil {
  private final RedisJsonUtil jsonUtil;

  public ReturnFieldUtil(RedisJsonUtil jsonUtil) {
    this.jsonUtil = jsonUtil;
  }

  /**
   * support "path:alias" override lines in @RedisProjection(fields=...)
   */
  public ReturnField[] parseExplicitFields(String[] fields) {
    return Arrays.stream(fields).map(s -> {
      String[] parts = s.split(":", 2);
      String path = parts[0].trim();
      String alias = parts.length > 1 ? parts[1].trim() : inferAliasFromPath(path);
      return ReturnField.of(path).as(alias);
    }).toArray(ReturnField[]::new);
  }

  /**
   * Build RField[] from DTO fields recursively; emit dotted aliases for nested members.
   * - Default path: $.<parentSegments>.<leaf>   (segments passed through naming strategy)
   * - @RedisField(path="$.ABSOLUTE.PATH") overrides the full path for that field.
   * - @RedisField(value="LEAF_NAME") overrides only the leaf segment name.
   */
  public ReturnField[] buildFromDto(Class<?> dto) {
    // start with aliasPrefix=null and jsonPathPrefix="$"
    return flattenMembers(dto, /*aliasPrefix*/ null, /*jsonPathPrefix*/ "$")
        .toArray(ReturnField[]::new);
  }

  private Stream<ReturnField> flattenMembers(Class<?> type, String aliasPrefix, String jsonPathPrefix) {
    PropertyNamingStrategy s = jsonUtil.getFieldMapper().getPropertyNamingStrategy();
    PropertyNamingStrategies.NamingBase nb =
        (s instanceof PropertyNamingStrategies.NamingBase) ? (PropertyNamingStrategies.NamingBase) s : null;

    return Arrays.stream(type.getDeclaredFields()).flatMap(f -> {
      String aliasHere = (aliasPrefix == null) ? f.getName() : aliasPrefix + "." + f.getName();
      RedisField rf = f.getAnnotation(RedisField.class);

      // absolute path override wins immediately (works for leaf or as base for a nested POJO)
      if (rf != null && !rf.path().isEmpty()) {
        String abs = rf.path().trim(); // e.g. "$.REQUEST_INFO" or "$.REQUEST_INFO.ACCESS_TOKEN"
        if (isPojoLike(f)) {
          // treat absolute path as the new base for children
          return flattenMembers(f.getType(), aliasHere, abs);
        } else {
          return Stream.of(ReturnField.of(abs).as(aliasHere));
        }
      }

      String seg = (rf != null && !rf.value().isEmpty())
          ? rf.value()
          : resolveJsonName(f.getName(), nb);

      String nextJsonPath = joinJsonPath(jsonPathPrefix, seg);

      // if the field is a nested POJO, then recurse it with updated jsonPathPrefix
      if (isPojoLike(f)) {
        return flattenMembers(f.getType(), aliasHere, nextJsonPath);
      }

      return Stream.of(ReturnField.of(nextJsonPath).as(aliasHere));
    });
  }

  public Map<String, List<String>> getAliasMap(ReturnField[] returns) {
    return Arrays.stream(returns)
        .collect(groupingBy(ReturnField::path, mapping(ReturnField::aliasOrTail, toList())));
  }

  /**
   * apply naming strategy if present, else return the same name.
   */
  private String resolveJsonName(String javaName, PropertyNamingStrategies.NamingBase nb) {
    String translated = (nb != null ? nb.translate(javaName) : javaName);
    return (translated != null ? translated : javaName);
  }

  /**
   * join "$" or "$.parent" with "leaf" → "$.parent.leaf"
   */
  private String joinJsonPath(String prefix, String leaf) {
    if (prefix == null || prefix.isEmpty()) return "$." + leaf;
    if ("$".equals(prefix)) return "$." + leaf;
    return prefix + "." + leaf;
  }

  private boolean isPojoLike(Field f) {
    Class<?> t = f.getType();
    if (t.isPrimitive() || t.isEnum() || t.isArray()) return false;
    if (Number.class.isAssignableFrom(t)) return false;
    if (CharSequence.class.isAssignableFrom(t)) return false;
    if (Boolean.class.isAssignableFrom(t) || Character.class.isAssignableFrom(t)) return false;
    if (Map.class.isAssignableFrom(t) || Collection.class.isAssignableFrom(t)) return false;
    if (java.util.Date.class.isAssignableFrom(t)) return false;
    if (java.time.temporal.Temporal.class.isAssignableFrom(t)) return false;
    if (java.util.UUID.class.isAssignableFrom(t)) return false;
    if (java.math.BigDecimal.class.isAssignableFrom(t) || java.math.BigInteger.class.isAssignableFrom(t)) return false;

    return true;
  }

  private String inferAliasFromPath(String path) {
    int dot = path.lastIndexOf('.');
    return (dot >= 0 && dot < path.length() - 1) ? path.substring(dot + 1) : path.replace("$.", "");
  }
}
