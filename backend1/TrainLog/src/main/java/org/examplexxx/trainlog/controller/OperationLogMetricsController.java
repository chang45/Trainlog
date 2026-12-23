package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.OperationLogService;
import org.examplexxx.trainlog.vo.OperationLogMetricsVO;
import org.springframework.web.bind.annotation.*;

@Tag(name = "管理员 · 操作日志监控")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/admin/operation-logs")
public class OperationLogMetricsController {
    private final OperationLogService logs;
    public OperationLogMetricsController(OperationLogService logs) { this.logs = logs; }
    @Operation(summary = "查询操作日志写入指标", description = "仅管理员可操作。查看日志队列和写入情况，排查线程池过载、任务拒绝及写入失败。")
    @GetMapping("/metrics")
    public Result<OperationLogMetricsVO> metrics() {
        if (!UserRoleConstant.ADMIN.equals(BaseContext.getRole())) throw new BizException(ErrorCode.FORBIDDEN);
        return Result.success(logs.metrics());
    }
}
