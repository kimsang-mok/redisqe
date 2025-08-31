# RedisQE

***Table of contents:***

- Auto Configuration
- JSON Mapping
- Base Repository
- Projection with Spring AOP (DTO-driven search)

## Auto Configuration

### What it does

Auto-configures the following (and backs off if we provide our own beans):

- Redis client stack (`RedisModulesClient`, `StatefulRedisModulesConnection`, `RedisModulesCommands`)
- `ResdisJsonUtil` with two ObjectMappers for Redis JSON + projections.
- `redisNamingStrategy` bean for field naming

All are conditional. If we provide our own beans, RedisQE backs off

### Key Config Classes

***RedisqeModulesCommandsConfig***

- Provides Redis client, connection, and sync commands.
- Controlled by `redisqe.connection.enabled=true` (default).
- Skipped if we define our own `RedisModulesCommands`.
- Shuts down connection and client on app close.

```java
// default
@EnableConfigurationProperties(RedisqeConnectionProperties.class)
@ConditionalOnProperty(prefix = "redisqe.connection", name = "enabled", havingValue = "true", matchIfMissing = true)
@ConditionalOnMissingBean(RedisModulesCommands.class)
public class RedisqeModulesCommandsConfig implements DisposableBean {
  private RedisModulesClient client;
  private StatefulRedisModulesConnection<String, String> connection;

  @Bean
  @ConditionalOnMissingBean
  public RedisModulesClient redisModulesClient(RedisqeConnectionProperties props) {
    ...
  }

  @Bean
  @ConditionalOnMissingBean
  public StatefulRedisModulesConnection<String, String> redisModulesConnection(RedisModulesClient client) {
    ...
  }

  @Bean
  public RedisModulesCommands<String, String> redisModulesCommands(
      StatefulRedisModulesConnection<String, String> conn
  ) {
    log.info("Getting RedisModuleCommands (DEFAULT)");
    return conn.sync();
  }

  @Override
  public void destroy() throws Exception {
		...
  }
}
```

***RedisqeAutoConfiguration***

- Provides `RedisJsonUtil` using our default `ObjectMapper` as template
- Registers `RedisFieldIntrospector` for dynamic field mapping
- Applies naming strategy

***RedisNamingConfig***

- Provides `redisNamingStrategy` bean.
- Supports: default, snake case, kebab case, upper snake, lower case, upper case, or custom (via class name).

***Properties***

```java
// connection
redisqe:
	connection:
		enabled: true
		host: localhost
		port: 6379
		username: user
		password: pass
```

```java
// naming
redisqe:
	json:
		naming: custom // can be snake_case, upper_snake
		custom-class: dev.miracode.redis.CustomNamingStrategy
```

## JSON Mapping

After we declare a DTO, RedisQE decides which Redis JSON property name to use based on the configured naming strategy (unless we override it on a field).

***What the naming strategy does***

```java
// example data object
public class UsageDoc {
  private String id;
  private String apiKeyId;
  private String path;
  private String method;
  private int status;
  private long durationMs;
  private OffsetDateTime timestamp;
  private String nonExistingField;

  @RedisField(value = "APP_ID")
  private String appId;

  @RedisField(value = "REQUEST_INFO")
  private RequestInfo request;

  @RedisField(value = "TS_EPOCH")
  private Long tsEpoch;
}

public class RequestInfo {
  private Map<String, Object> headers;

  @RedisField("ACCESS_TOKEN")
  private String token;
}
```

```json
// sample data for reference
{
  "id": "e91e1ba0-2b70-405d-9fb8-38a5d6c22f89",
  "apiKeyId": "key-app-1",
  "path": "/api/mail/send",
  "method": "POST",
  "status": 200,
  "durationMs": 50,
  "timestamp": "2025-08-22T07:57:45.201316+07:00",
  "nonExistingField": null,
  "APP_ID": "app-1",
  "REQUEST_INFO": {
    "headers": {
      "X-Request-Id": "request-id-4",
      "X-Trace-Id": "trace-id-444"
    },
    "ACCESS_TOKEN": "XEscsa!£$"
  },
  "TS_EPOCH": 1755824265201
}
```

- **DEFAULT** naming → Redis JSON property = `accessToken`
- **SNAKE_CASE** naming → Redis JSON property = `access_token`
- **UPPER_CASE** naming → Redis JSON property = `ACCESSTOKEN`

***Available Strategies***

From `redisqe.json.naming`:

- default → leaves field names as-is (Java property name).
- snake case `accessToken` → `access_token`.
- kebab case `accessToken` → `access-token`.
- upper snake `accessToken` → `ACCESS_TOKEN`.
- lower case `accessToken` → `accesstoken`.
- upper case `accessToken` → `ACCESSTOKEN`.
- custom → we provide a fully qualified class implementing `PropertyNamingStrategy`.

`@RedisField` ***Annotation***

Maps a DTO field to a Redis JSON property.

- `value` → the *leaf name* (property name in JSON).
- `path` → the *full JSONPath* (starting with `$.`) for explicit targeting (only used with Projection)

If both are empty, RedisQE will:

- Look at the Java field name.
- Apply the configured naming strategy

## Base Repository

The abstract base class from which most of our repositories extend. It centralizes key‑building, JSON (de)serialization, and RediSearch queries.

***Responsibilities***

- Holds injected beans: `RedisModulesCommands` (`commands`) and `RedisJsonUtil` (`jsonUtil`).
- Resolve a key prefix automatically from `@RedisPrefix` or from the entity name
- Provide basic JSON operations (`save`, `findById`) and search helpers.

### Search Helpers

***What each method does***

- `searchPlain(index, rQuery, offset, limit, sort)`
    - Builds search options with `.returnFields("$")` (the full JSON as one field).
    - Applies optional sorting
    - Executes search query and maps result to java object
    - Use when we want to return all fields
- `searchProjected(index, rQuery, offset, limit, sort, projectionType, RField... returns)`
    - If `returns` present, it builds a RETURN clause; else returns the whole doc.
    - Runs search command, then projects the result into a proper type
    - Use when we only need a subset or a shaped DTO (faster & cheaper than fetching whole docs).

> `search(index, ...)` is a placeholder hook for custom polymorphic behavior. Most code can call searchPlain or searchProjected directly.
>

***Building queries***

`RQuery` is a tiny builder that produces a safe RediSearch query string

Structure:

- `must(...)` → AND fragments
- `mustNot(...)` → negated fragments
- `mustAny(Collection)` → OR group
- `build()` → returns  if empty; otherwise joins parts with spaces

Helpers:

- `text(field, phrase)` → `@field:"phrase"`
- `tagEq(field, value)` → `@field:{value}`
- `tagIn(field, values)` → `@field:{v1|v2|...}`
- `numRange(field, min, max)` → `@field:[ min max ]`

```java
@Repository
@RedisPrefix("usage:")
public class UsageRepository extends RedisJsonRepository<UsageDoc> {

    public RSearchPage<UsageSummary> searchUsages() {
        RQuery q = RQuery.builder();

        // exact match
        q.must(RQuery.tagEq("appId", "APP-1"));

        // (for example: we want to search for (POST or PATCH) requests) 
        q.mustAny(req.getMethods().stream().map(m -> RQuery.tagEq("method", m)).toList());

        // full text search
        q.must(RQuery.text("path", req.getPathContains()));

        return this.proxy().search("idx:usage", q, /*offset*/ 0, /*limit*/ 10, /*sort object*/ null);
    }
}
```

## Projection with Spring AOP (DTO-driven search)

We can project query results directly into a DTO instead of always pulling full documents.

***How it works:***

- Annotate repository methods with `@RedisProjection(dto = UsageSummary.class)`
- The aspect (`RedisProjectionAspect`) intercepts such calls.
- It inspects the target DTO for `@RedisField` annotations.
- It builds the `RField[]` set (`path`) dynamically.
- It then delegates to `searchProjected(...)` with those fields.

***Why use it***

- To return only the fields we ask for (instead of full JSON docs). Less I/O, less deserialization.
- Smaller payloads can result in faster queries and lower memory use.
- For type safety, use DTO as a contract: the compiler enforces which fields are expected.
- No need to manually write `RETURN` clauses or repetitive mapping code; the aspect derives it automatically.

```java
public class UsageSummary {
  @RedisField(path = "$.REQUEST_INFO.headers.X-Request-Id")
  private String requestId;
}

@RedisProjection(dto = UsageSummary.class)
public RSearchPage<UsageSummary> searchSummaries() {
  RQuery q = RQuery.builder();

  // this search query will only return `requestId` field
  return this.proxy().search("idx:usage", q, 0, 10, null);
}
```