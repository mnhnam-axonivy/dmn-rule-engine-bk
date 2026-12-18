package com.axonivy.utils.dmn.rule.engine.engine;

import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.apache.commons.lang3.StringUtils;

import com.axonivy.utils.dmn.rule.engine.Constants;
import com.axonivy.utils.dmn.rule.engine.engine.entity.DmnMessage;
import com.axonivy.utils.dmn.rule.engine.engine.entity.ValidationResult;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineException;
import com.axonivy.utils.dmn.rule.engine.engine.exception.RuleEngineTimeoutException;

public class RuleEngineClient {

  private interface Errors {
    String TIMEOUT = "The DMN engine did not answer within %d ms.";
    String ABORTED = "The call to the DMN engine was aborted.";
    String FAILED = "The DMN engine failed: %s";
    String BUSY = "The DMN engine is busy: too many calls are waiting.";
    String NO_ENGINE = "A client needs a DMN engine.";
  }

  private static final ExecutorService CALLS = calls();

  private final DmnEngine engine;
  private final long timeoutMillis;

  private RuleEngineClient(Builder builder) {
    if (builder.engine == null) {
      throw new IllegalStateException(Errors.NO_ENGINE);
    }
    this.engine = builder.engine;
    this.timeoutMillis = builder.timeoutMillis;
  }

  private static ExecutorService calls() {
    var threads = Thread.ofPlatform().name("rule-engine-dmn-", 1).daemon().inheritInheritableThreadLocals(false)
        .factory();
    var pool = new ThreadPoolExecutor(Constants.MAX_RUNNING_CALLS, Constants.MAX_RUNNING_CALLS, 1, TimeUnit.MINUTES,
        new ArrayBlockingQueue<>(Constants.MAX_WAITING_CALLS), threads);
    pool.allowCoreThreadTimeOut(true);
    return pool;
  }

  public static Builder builder() {
    return new Builder();
  }

  public ValidationResult validate(String dmn) {
    var messages = call(() -> engine.validate(dmn == null ? "" : dmn));
    return new ValidationResult(messages.stream().noneMatch(DmnMessage::isError), messages);
  }

  public DmnResult evaluate(String dmn, Map<String, Object> input) {
    return call(() -> engine.evaluate(dmn, input == null ? Map.of() : input));
  }

  private <T> T call(Callable<T> call) {
    Future<T> future;
    try {
      future = CALLS.submit(call);
    } catch (RejectedExecutionException ex) {
      throw new RuleEngineException(Errors.BUSY, ex);
    }
    try {
      return future.get(timeoutMillis, TimeUnit.MILLISECONDS);
    } catch (TimeoutException ex) {
      // KIE ignores the interrupt: a runaway call keeps its worker until it ends.
      future.cancel(true);
      throw new RuleEngineTimeoutException(Errors.TIMEOUT.formatted(timeoutMillis), ex);
    } catch (InterruptedException ex) {
      future.cancel(true);
      Thread.currentThread().interrupt();
      throw new RuleEngineException(Errors.ABORTED, ex);
    } catch (ExecutionException ex) {
      if (ex.getCause() instanceof RuleEngineException known) {
        throw known;
      }
      Throwable cause = ex.getCause();
      throw new RuleEngineException(Errors.FAILED.formatted(StringUtils.defaultIfBlank(cause.getMessage(), cause.toString())),
          cause);
    }
  }

  public static final class Builder {

    private DmnEngine engine;
    private long timeoutMillis = Constants.TIMEOUT_MILLIS;

    private Builder() {}

    public Builder engine(DmnEngine engine) {
      this.engine = engine;
      return this;
    }

    public Builder timeoutMillis(long timeoutMillis) {
      this.timeoutMillis = timeoutMillis;
      return this;
    }

    public RuleEngineClient build() {
      return new RuleEngineClient(this);
    }
  }
}
