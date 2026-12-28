package org.examplexxx.trainlog.controller;

import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.OperationLogService;
import org.examplexxx.trainlog.vo.OperationLogMetricsVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/operation-logs")
public class OperationLogMetricsController {
    private final OperationLogService logs;
    public OperationLogMetricsController(OperationLogService logs) { this.logs = logs; }
    @GetMapping("/metrics")
    public Result<OperationLogMetricsVO> metrics() {
        if (!UserRoleConstant.ADMIN.equals(BaseContext.getRole())) throw new BizException(ErrorCode.FORBIDDEN);
        return Result.success(logs.metrics());
    }
}
