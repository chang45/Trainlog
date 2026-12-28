package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.entity.OperationLog;

/**
 * 接口操作日志服务。
 */
public interface OperationLogService {

    /** 异步保存，失败不影响主流程 */
    void saveAsync(OperationLog log);
    org.examplexxx.trainlog.vo.OperationLogMetricsVO metrics();
}
