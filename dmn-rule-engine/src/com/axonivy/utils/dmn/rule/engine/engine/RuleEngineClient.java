package com.axonivy.utils.dmn.rule.engine.engine;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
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
    String NO_TIMEOUT = "The timeout must be more than 0 ms, not %d ms.";
  }

  private static final ThreadPoolExecutor CALLS = calls();

  private final DmnEngine engine;
  private final long timeoutMillis;

  private RuleEngineClient(Builder builder) {
    if (builder.engine == null) {
      throw new IllegalStateException(Errors.NO_ENGINE);
    }
    this.engine = builder.engine;
    this.timeoutMillis = builder.timeoutMillis;
  }

  private static ThreadPoolExecutor calls() {
    var threads = Thread.ofPlatform()
        .name("rule-engine-dmn-", 1)
        .daemon()
        .inheritInheritableThreadLocals(false)
        .factory();
    int workers = Constants.MAX_RUNNING_CALLS;
    var waitingCalls = new ArrayBlockingQueue<Runnable>(Constants.MAX_WAITING_CALLS);
    var pool = new ThreadPoolExecutor(workers, workers, 1, TimeUnit.MINUTES, waitingCalls, threads);
    // a worker without a call for a minute ends
    pool.allowCoreThreadTimeOut(true);
    return pool;
  }

  public static Builder builder() {
    return new Builder();
  }

  public ValidationResult validate(String dmn) {
    List<DmnMessage> messages = call(() -> engine.validate(dmn == null ? "" : dmn));
    boolean valid = messages.stream().noneMatch(DmnMessage::isError);
    return new ValidationResult(valid, messages);
  }

  public DmnResult evaluate(String dmn, Map<String, Object> input) {
    return call(() -> engine.evaluate(dmn, input == null ? Map.of() : input));
  }

  private <T> T call(Callable<T> call) {
    var task = new FutureTask<>(call);
    try {
      CALLS.execute(task);
    } catch (RejectedExecutionException ex) {
      throw new RuleEngineException(Errors.BUSY, ex);
    }
    try {
      return task.get(timeoutMillis, TimeUnit.MILLISECONDS);
    } catch (TimeoutException ex) {
      // KIE ignores the interrupt: a runaway call keeps its worker until it ends.
      cancel(task);
      throw new RuleEngineTimeoutException(Errors.TIMEOUT.formatted(timeoutMillis), ex);
    } catch (InterruptedException ex) {
      cancel(task);
      Thread.currentThread().interrupt();
      throw new RuleEngineException(Errors.ABORTED, ex);
    } catch (ExecutionException ex) {
      Throwable cause = ex.getCause();
      if (cause instanceof RuleEngineException known) {
        throw known;
      }
      var reason = StringUtils.defaultIfBlank(cause.getMessage(), cause.toString());
      throw new RuleEngineException(Errors.FAILED.formatted(reason), cause);
    }
  }

  /** A cancelled call would keep its place in the queue until a worker takes it. */
  private static void cancel(FutureTask<?> task) {
    task.cancel(true);
    CALLS.remove(task);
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
      if (timeoutMillis <= 0) {
        throw new IllegalArgumentException(Errors.NO_TIMEOUT.formatted(timeoutMillis));
      }
      this.timeoutMillis = timeoutMillis;
      return this;
    }

    public RuleEngineClient build() {
      return new RuleEngineClient(this);
    }
  }
}
