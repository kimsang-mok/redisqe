package dev.miracode.redisqe.common.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.redis.lettucemod.search.Document;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Getter
public class RedisJsonUtil {
  private final ObjectMapper fieldMapper;
  private final ObjectMapper projectionMapper;

  public RedisJsonUtil(ObjectMapper fieldMapper, ObjectMapper projectionMapper) {
    this.fieldMapper = fieldMapper;
    this.projectionMapper = projectionMapper;
  }

  // serialize any object to redis JsonValue (for JSON.SET)
  public String toJsonValue(Object obj) {
    try {
      return fieldMapper.writeValueAsString(obj);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  // deserialize a JSON string to a POJO
  public <T> T fromJson(String json, Class<T> type) {
    try {
      return fieldMapper.readValue(json, type);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  // deserialize a JSON string to a generic type (e.g. Map<String, Object>)
  public <T> T fromJson(String json, TypeReference<T> type) {
    try {
      return fieldMapper.readValue(json, type);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  public <T> T fromDocument(Document<String, String> doc, Class<T> type) {
    String payload = doc.get("$");
    return fromJson(payload, type);
  }

  public <T> List<T> fromDocuments(
      List<Document<String, String>> docs, Class<T> type
  ) {
    return docs.stream().map(d -> fromDocument(d, type)).collect(Collectors.toList());
  }

  public <T> List<T> fromJsonValuesList(List<String> values, Class<T> type) {
    return values.stream()
        .map(d -> fromJson(d, type))
        .collect(Collectors.toList());
  }

  public <T> T fromJsonPossiblyWrappedArray(String json, Class<T> type) {
    try {
      if (json == null) return null;
      String trimmed = json.stripLeading();
      if (trimmed.startsWith("[")) {
        // unwrap [ {...} ] produced by JSON.GET with "$"
        var listType = fieldMapper.getTypeFactory().constructCollectionType(List.class, type);
        List<T> list = fieldMapper.readValue(trimmed, listType);
        return list.isEmpty() ? null : list.getFirst();
      }
      return fieldMapper.readValue(trimmed, type);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  /**
   * Build a DTO from projected fields, using aliasMap to translate Redis paths to dotted aliases
   * aliasMap example:
   * "$.REQUEST_INFO.ACCESS_TOKEN" -> "parentField.accessToken"
   */
  public <P> P projectDocument(
      Document<String, String> doc,
      Class<P> type,
      Map<String, List<String>> aliasMap
  ) {
    ObjectNode root = projectionMapper.createObjectNode();
    Map<String, String> props = toPropertyMap(doc);

    props.forEach((k, v) -> {
      if (v == null) return;

      // fan out: all aliases for this Redis path
      List<String> targets =
          (aliasMap != null && aliasMap.containsKey(k))
              ? aliasMap.get(k)
              : List.of(k.startsWith("$.") || "$".equals(k) ? tailOfPath(k) : k);

      JsonNode value = tryBestEffortParse(v);
      if (value == null) value = projectionMapper.getNodeFactory().textNode(v);

      for (String alias : targets) {
        if ("$".equals(alias)) {
          if (value.isObject()) {
            value.fields().forEachRemaining(e -> root.set(e.getKey(), e.getValue()));
          }
        } else if (alias.indexOf('.') >= 0) {
          putAtPath(root, alias, value);     // builds nested objects
        } else {
          root.set(alias, value);
        }
      }
    });

    try {
      return projectionMapper.treeToValue(root, type);
    } catch (Exception e) {
      throw new RuntimeException("Failed to map projection to " + type.getSimpleName(), e);
    }
  }

  /**
   * version-agnostic way to read properties from LettuceMod Document.
   */
  private Map<String, String> toPropertyMap(Document<String, String> doc) {
    if (doc == null) throw new IllegalArgumentException("Document must not be null");

    try {
      return (Map<String, String>) doc;
    } catch (ClassCastException ignore) {
    }

    try {
      Method m = doc.getClass().getMethod("getProperties");
      Object o = m.invoke(doc);
      if (o instanceof Map) return (Map<String, String>) o;
    } catch (Exception ignore) {
    }

    try {
      Method m = doc.getClass().getMethod("getFields");
      Object o = m.invoke(doc);
      if (o instanceof Map) return (Map<String, String>) o;
    } catch (Exception ignore) {
    }

    try {
      Method m = doc.getClass().getMethod("get", Object.class);
      Object val = m.invoke(doc, "$");
      if (val != null) return Collections.singletonMap("$", String.valueOf(val));
    } catch (Exception ignore) {
    }

    throw new IllegalStateException("Unsupported LettuceMod Document API for this version");
  }

  /**
   * "$.REQUEST_INFO.ACCESS_TOKEN" -> "ACCESS_TOKEN"
   */
  private String tailOfPath(String path) {
    if ("$".equals(path)) return "$";
    int dot = path.lastIndexOf('.');
    return (dot >= 0 && dot < path.length() - 1) ? path.substring(dot + 1) : path.replace("$.", "");
  }

  /**
   * minimal parser that upgrades values to JSON (objects, arrays, numbers, booleans) when possible.
   */
  private JsonNode tryBestEffortParse(String v) {
    if (v == null) return null;
    try {
      return projectionMapper.readTree(v);
    } catch (Exception ignore) {
      return null;
    }
  }

  /**
   * create/interpolate nested object nodes for a dotted alias and set the value at the leaf.
   */
  private void putAtPath(ObjectNode root, String dotted, JsonNode value) {
    String[] parts = dotted.split("\\.");
    ObjectNode curr = root;
    for (int i = 0; i < parts.length - 1; i++) {
      String p = parts[i];
      JsonNode child = curr.get(p);
      if (!(child instanceof ObjectNode)) {
        ObjectNode created = projectionMapper.createObjectNode();
        curr.set(p, created);
        curr = created;
      } else {
        curr = (ObjectNode) child;
      }
    }
    curr.set(parts[parts.length - 1], value);
  }
}
