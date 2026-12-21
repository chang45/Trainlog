package org.examplexxx.trainlog.config;

import com.volcengine.ark.runtime.service.ArkService;
import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.properties.ArkProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * 火山引擎方舟（Ark）客户端配置。
 *
 * <p>会创建一个全局 {@link ArkService} Bean，容器关闭时自动调用 {@code shutdownExecutor()}
 * 释放内部线程池。
 *
 * <p>注意：ArkService 内部有自己的 OkHttp 连接池和线程池，不要每次请求都 new，
 * 统一注入这个 Bean 使用。
 */
@Configuration
@Slf4j
public class ArkConfig {

    @Bean(destroyMethod = "shutdownExecutor")
    public ArkService arkService(ArkProperties properties) {
        String apiKey = properties.getApiKey() == null ? "" : properties.getApiKey().trim();
        if (apiKey.isEmpty()) {
            // Ark SDK 的 build() 会校验 key，为空会抛 ArkException，这里用占位 key 保证应用能启动；
            // 业务层通过 ArkProperties.getApiKey() 判断是否为空，为空就走公式降级，不会真正调用大模型。
            log.warn("ark.api-key 未配置，ArkService 用占位 key 创建；AI 接口将自动降级为公式估算，"
                    + "需要大模型时请设置环境变量 ARK_API_KEY");
            apiKey = "placeholder-api-key-not-configured";
        }

        return ArkService.builder()
                .apiKey(apiKey)
                .baseUrl(properties.getBaseUrl())
                .connectTimeout(Duration.ofSeconds(properties.getConnectTimeoutSeconds()))
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .retryTimes(properties.getRetryTimes())
                .build();
    }
}
