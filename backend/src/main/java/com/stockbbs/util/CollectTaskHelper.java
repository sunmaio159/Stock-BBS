package com.stockbbs.util;

import com.stockbbs.mapper.CollectTaskMapper;
import com.stockbbs.model.CollectTask;
import com.stockbbs.model.CollectTaskRun;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * 采集任务生命周期公共工具类。
 * 被 MarketServiceImpl、FactorServiceImpl 等采集服务共用。
 */
public final class CollectTaskHelper {

  private CollectTaskHelper() {}

  /**
   * 规范化股票代码列表：去空、去重、限制最大数量（80）。
   * 若为空则使用 fallback 提供默认列表。
   */
  public static List<String> normalizeCodes(List<String> codes, Supplier<List<String>> fallbackSupplier) {
    if (codes == null) codes = List.of();
    List<String> targets = codes.stream()
        .filter(Objects::nonNull)
        .map(String::trim)
        .filter(code -> !code.isBlank())
        .distinct()
        .toList();
    if (!targets.isEmpty()) return targets;
    return fallbackSupplier.get().stream().limit(80).toList();
  }

  /**
   * 创建一个新的采集任务运行记录，状态为 RUNNING。
   */
  public static CollectTaskRun startRun(CollectTaskMapper mapper, Long taskId, String targetCode) {
    CollectTaskRun run = new CollectTaskRun();
    run.setTaskId(taskId == null ? 0L : taskId);
    run.setStatus("RUNNING");
    run.setTargetCode(targetCode);
    run.setStartTime(LocalDateTime.now());
    run.setSuccessCount(0);
    if (taskId != null) mapper.insertRun(run);
    return run;
  }

  /**
   * 结束采集任务运行，记录状态、耗时、成功数和错误信息。
   */
  public static void finishRun(CollectTaskRun run, CollectTaskMapper mapper,
      String status, int successCount, String errorMessage) {
    run.setStatus(status);
    run.setEndTime(LocalDateTime.now());
    run.setDurationMs(Duration.between(run.getStartTime(), run.getEndTime()).toMillis());
    run.setSuccessCount(successCount);
    run.setErrorMessage(errorMessage);
    if (run.getId() != null) mapper.updateRun(run);
  }

  /**
   * 截断异常消息到指定长度。
   */
  public static String trimMessage(Exception ex, int maxLength) {
    String message = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    return message.length() > maxLength ? message.substring(0, maxLength) : message;
  }

  public static String trimMessage(Exception ex) {
    return trimMessage(ex, 900);
  }
}
