package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.CaloriesDTO;
import org.examplexxx.trainlog.vo.CaloriesVO;

/**
 * 训练热量估算。
 */
public interface CaloriesService {

    CaloriesVO estimate(CaloriesDTO request);

    /** 内部后台任务使用已持久化的用户编号，不依赖 HTTP 请求线程上下文。 */
    CaloriesVO estimateForUser(Long userId, CaloriesDTO request);
}
