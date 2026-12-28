package org.examplexxx.trainlog.websocket;

import jakarta.servlet.ServletContext;
import jakarta.websocket.DeploymentException;
import jakarta.websocket.server.ServerContainer;
import jakarta.websocket.server.ServerEndpointConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.context.ServletContextAware;

/**
 * 注册 WebSocket 端点。
 *
 * <p>Spring Boot 内嵌 Tomcat 不会自动扫描 @ServerEndpoint，需要手动注册到
 * {@link ServerContainer}。注册时机放在 ApplicationReadyEvent（Tomcat 已完全启动、
 * ServerContainer 已就绪），比 ServletContextInitializer 更可靠。
 *
 * <p>通过 Configurator 返回 Spring 管理的单例 Endpoint，保证 Endpoint 能拿到注入的依赖。
 */
@Component
@Slf4j
public class ChatWebSocketRegistrar implements ServletContextAware {

    private static final String PATH = "/ws/chat";

    private final ChatWebSocketEndpoint endpoint;

    private ServletContext servletContext;

    public ChatWebSocketRegistrar(ChatWebSocketEndpoint endpoint) {
        this.endpoint = endpoint;
    }

    @Override
    public void setServletContext(ServletContext servletContext) {
        this.servletContext = servletContext;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void registerEndpoint() {
        if (servletContext == null) {
            log.warn("ServletContext 为空，WebSocket 未启用");
            return;
        }
        Object attribute = servletContext.getAttribute(ServerContainer.class.getName());
        if (!(attribute instanceof ServerContainer container)) {
            log.warn("未找到 ServerContainer，WebSocket 未启用");
            return;
        }
        try {
            ServerEndpointConfig config = ServerEndpointConfig.Builder
                    .create(ChatWebSocketEndpoint.class, PATH)
                    .configurator(new ServerEndpointConfig.Configurator() {
                        @Override
                        public <T> T getEndpointInstance(Class<T> clazz) {
                            return clazz.cast(endpoint);
                        }
                    })
                    .build();
            container.addEndpoint(config);
            log.info("WebSocket 端点注册完成：{}", PATH);
        } catch (DeploymentException e) {
            throw new IllegalStateException("注册 WebSocket 端点失败", e);
        }
    }
}
