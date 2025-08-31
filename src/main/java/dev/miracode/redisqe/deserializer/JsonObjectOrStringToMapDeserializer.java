package dev.miracode.redisqe.deserializer;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

public class JsonObjectOrStringToMapDeserializer extends JsonDeserializer<Map<String, Boolean>> {

  @Override
  public Map<String, Boolean> deserialize(JsonParser p, DeserializationContext ctx) throws IOException {
    final ObjectMapper mapper = (ObjectMapper) p.getCodec();
    final JsonToken token = p.currentToken();

    JsonNode node;
    if (token == JsonToken.START_OBJECT) {
      // already an object
      node = mapper.readTree(p);
    } else {
      // string that contains JSON
      final String raw = p.getValueAsString();
      if (raw == null || raw.isBlank()) return Map.of();
      node = mapper.readTree(raw);
    }

    if (node == null || !node.isObject()) return Map.of();

    Map<String, Boolean> out = new LinkedHashMap<>();
    node.fields().forEachRemaining(e -> out.put(e.getKey(), e.getValue().asBoolean(false)));
    return out;
  }
}

