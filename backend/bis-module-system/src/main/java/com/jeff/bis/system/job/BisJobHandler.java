package com.jeff.bis.system.job;

/**
 * 定时任务处理器 SPI：`SYS_JOB.HANDLER` 存的是实现类的编码（{@link #code()}）。
 *
 * <p>实现类注册为 Spring Bean 后由调度器按编码查找；新增任务只需实现本接口并在 `SYS_JOB` 里加一行。
 */
public interface BisJobHandler {

    /**
     * 处理器编码，与 `SYS_JOB.HANDLER` 一致。
     */
    String code();

    /**
     * 执行任务。
     *
     * @return 结果说明（记入任务日志）
     */
    String execute();
}
