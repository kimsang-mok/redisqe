package dev.miracode.redisqe.common;

import com.redis.lettucemod.api.sync.RedisModulesCommands;
import com.redis.lettucemod.search.Document;
import com.redis.lettucemod.search.SearchOptions;
import com.redis.lettucemod.search.SearchResults;
import dev.miracode.redisqe.annotation.RedisPrefix;
import dev.miracode.redisqe.common.util.RedisJsonUtil;
import dev.miracode.redisqe.common.util.ReturnFieldUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.framework.AopContext;
import org.springframework.beans.factory.annotation.Autowired;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;


@Slf4j
public abstract class RedisJsonRepository<T> {
  @Autowired
  protected RedisModulesCommands<String, String> commands;

  @Autowired
  protected RedisJsonUtil jsonUtil;

  @Autowired
  protected ReturnFieldUtil returnFieldUtil;

  protected final String prefix;
  protected final Class<T> type;

  @SuppressWarnings("unchecked")
  protected RedisJsonRepository() {
    this.type = (Class<T>) resolveGenericTypeArgument();
    this.prefix = resolvePrefix();
  }

  @SuppressWarnings("unchecked")
  protected RedisJsonRepository<T> proxy() {
    return (RedisJsonRepository<T>) AopContext.currentProxy();
  }

  protected String key(String id) {
    return prefix + id;
  }

  // ------------------Basic------------------
  public void save(String id, T doc) {
    commands.jsonSet(key(id), "$", jsonUtil.toJsonValue(doc));
  }

  public T findById(String id) {
    String raw = commands.jsonGet(key(id), "$"); // no path
    log.info("Result: {}", raw);
    return jsonUtil.fromJsonPossiblyWrappedArray(raw, type);
  }

  public List<T> mapResults(SearchResults<String, String> results) {
    List<Document<String, String>> docs = results.stream().toList();
    log.info("Redis Search result: {}", docs);
    return jsonUtil.fromDocuments(docs, type);
  }

  // ------------------Query------------------
  public RSearchPage<T> searchPlain(String idx, RQuery rQuery, int offset, int limit, RSort sort) {
    SearchOptions.Builder<String, String> opt = SearchOptions.<String, String>builder()
        .limit(offset, limit)
        .returnFields("$")
        .dialect(2);

    if (sort != null) {
      SearchOptions.SortBy<String, String> by = sort.ascending()
          ? SearchOptions.SortBy.asc(sort.field())
          : SearchOptions.SortBy.desc(sort.field());

      opt.sortBy(by);
    }

    String queryStr = rQuery.build();
    log.info("Query String: {}", queryStr);

    SearchOptions<String, String> optionStr = opt.build();
    log.info("Option Limit: {}", optionStr.getLimit());

    SearchResults<String, String> results = commands.ftSearch(idx, queryStr, optionStr);
    List<T> items = mapResults(results);
    return new RSearchPage<>(items, results.getCount());
  }

  public <P> RSearchPage<P> search(
      String index,
      RQuery rQuery,
      int offset,
      int limit,
      RSort sort
  ) {
    return new RSearchPage<>(Collections.emptyList(), 0);
  }

  public <P> RSearchPage<P> searchProjected(
      String idx,
      RQuery rQuery,
      int offset,
      int limit,
      RSort sort,
      Class<P> projectionType,
      ReturnField... returns
  ) {
    SearchOptions.Builder<String, String> opt = SearchOptions.<String, String>builder()
        .limit(offset, limit)
        .dialect(2);

    if (returns != null && returns.length > 0) {
      String[] paths = Arrays.stream(returns).map(ReturnField::path).toArray(String[]::new);
      opt.returnFields(paths);
    } else {
      // whole doc
      opt.returnFields("$");
    }

    if (sort != null) {
      SearchOptions.SortBy<String, String> by = sort.ascending()
          ? SearchOptions.SortBy.asc(sort.field())
          : SearchOptions.SortBy.desc(sort.field());

      opt.sortBy(by);
    }

    String queryStr = rQuery.build();

    SearchOptions<String, String> optionStr = opt.build();

    log.info("Return fields: {}", optionStr.getReturnFields());

    SearchResults<String, String> results = commands.ftSearch(idx, queryStr, optionStr);

    log.info("Projected results: {}", results);

    Map<String, List<String>> aliasMap = returnFieldUtil.getAliasMap(returns);

    log.info("Alias map: {}", aliasMap);

    List<P> items = results.stream()
        .map(d -> jsonUtil.projectDocument(d, projectionType, aliasMap))
        .toList();

    return new RSearchPage<>(items, results.getCount());
  }


  // ------------------Others------------------
  private Type resolveGenericTypeArgument() {
    // walk the hierarchy to find the first parameterized superclass
    Class<?> c = getClass();
    while (c != null) {
      Type generic = c.getGenericSuperclass();
      if (generic instanceof ParameterizedType pt) {
        return pt.getActualTypeArguments()[0];
      }
      c = c.getSuperclass();
    }
    throw new IllegalStateException("Cannot resolve generic type argument");
  }

  private String resolvePrefix() {
    RedisPrefix ann = getClass().getAnnotation(RedisPrefix.class);
    // if @RedisPrefix present on subclass, use it
    if (ann != null && !ann.value().isBlank()) {
      return ann.value().endsWith(":") ? ann.value() : ann.value() + ":";
    }
    // derive from entity type simple name (e.g. UsageDoc -> "usage:"
    String derived = type.getSimpleName()
        .replaceAll("([a-z])([A-Z])", "$1-$2")
        .toLowerCase()
        .replace("-doc", "");
    return derived + ":";
  }
}
