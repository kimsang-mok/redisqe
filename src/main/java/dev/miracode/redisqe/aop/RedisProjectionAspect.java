package dev.miracode.redisqe.aop;

import dev.miracode.redisqe.annotation.RedisProjection;
import dev.miracode.redisqe.common.ReturnField;
import dev.miracode.redisqe.common.util.ReturnFieldUtil;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.AnnotationUtils;

import java.lang.reflect.Method;

@Slf4j
@Aspect
public class RedisProjectionAspect {
  private final ReturnFieldUtil returnFieldUtil;

  // carry projection context across the nested repository call
  private static final ThreadLocal<Ctx> CTX = new ThreadLocal<>();

  private record Ctx(Class<?> dto, String[] fields) {
  }

  public RedisProjectionAspect(ReturnFieldUtil returnFieldUtil) {
    this.returnFieldUtil = returnFieldUtil;
  }

  /**
   * capture @RedisProjection on the entry method
   */
  @Around("@annotation(dev.miracode.redisqe.annotation.RedisProjection)")
  public Object captureProjectionMeta(ProceedingJoinPoint pjp) throws Throwable {
    Method method = ((MethodSignature) pjp.getSignature()).getMethod();
    RedisProjection ann = AnnotationUtils.findAnnotation(method, RedisProjection.class);
    if (ann == null) return pjp.proceed();

    CTX.set(new Ctx(ann.dto(), ann.fields()));
    try {
      return pjp.proceed();
    } finally {
      CTX.remove();
    }
  }

  /**
   * intercept the collaborator call and replace it
   */
  @Around("execution(* dev.miracode.redisqe.common.RedisJsonRepository.search(..))")
  public Object replace(ProceedingJoinPoint pjp) throws Throwable {
    Ctx ctx = CTX.get();
    Object target = pjp.getTarget();
    Object[] args = pjp.getArgs();
    if (args.length < 5) return pjp.proceed();

    String idx = (String) args[0];
    Object rQuery = args[1];
    int offset = (Integer) args[2];
    int limit = (Integer) args[3];
    Object sort = args[4];

    if (ctx == null) {
      // no projection → delegate to searchPlain(..) if present, else proceed
      Method plain = findMethod(target.getClass(), "searchPlain");
      if (plain != null) {
        log.debug("no projection...delegating to searchPlain(..)");
        return plain.invoke(target, idx, rQuery, offset, limit, sort);
      }
      return pjp.proceed();
    }

    Class<?> dto = ctx.dto();
    ReturnField[] returns = (ctx.fields() != null && ctx.fields().length > 0)
        ? returnFieldUtil.parseExplicitFields(ctx.fields())
        : returnFieldUtil.buildFromDto(dto);

    Method m = findMethod(target.getClass(), "searchProjected");
    if (m == null) {
      log.warn("searchProjected(..) not found on {}", target.getClass().getName());
      return pjp.proceed();
    }

    log.info("delegating to searchProjected; idx={}, dto={}, fields={}", idx, dto.getSimpleName(), returns.length);
    return m.invoke(target, idx, rQuery, offset, limit, sort, dto, returns);
  }

  private Method findMethod(Class<?> type, String name) {
    for (Method m : type.getMethods()) if (m.getName().equals(name)) return m;
    return null;
  }
}
