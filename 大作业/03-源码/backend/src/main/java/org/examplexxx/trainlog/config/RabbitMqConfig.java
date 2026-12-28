package org.examplexxx.trainlog.config;

import lombok.extern.slf4j.Slf4j;
import org.examplexxx.trainlog.constant.MqConstant;
import org.examplexxx.trainlog.dto.DietRecognitionMessageDTO;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 基础配置。
 *
 * <p>启动后会自动声明：
 * <ul>
 *   <li>topic 交换机 trainlog.topic</li>
 *   <li>队列 trainlog.default.queue</li>
 *   <li>绑定关系 trainlog.default.#</li>
 * </ul>
 *
 * <p>业务代码里发消息：
 * <pre>{@code
 * rabbitTemplate.convertAndSend(
 *         RabbitMqConfig.EXCHANGE,
 *         "trainlog.default.diet",
 *         payload);
 * }</pre>
 *
 * <p>消费消息：
 * <pre>{@code
 * @RabbitListener(queues = RabbitMqConfig.QUEUE)
 * public void onMessage(DietMessage message) {
 *     ...
 * }
 * }</pre>
 */
@Configuration
@EnableRabbit
@Slf4j
public class RabbitMqConfig {

    /** 统一 topic 交换机 */
    public static final String EXCHANGE = org.examplexxx.trainlog.constant.MqConstant.EXCHANGE;

    /** 默认队列，业务多了可以按模块再拆队列 */
    public static final String QUEUE = org.examplexxx.trainlog.constant.MqConstant.QUEUE;

    /** 默认路由键，主要用来演示/兜底 */
    public static final String ROUTING_KEY = org.examplexxx.trainlog.constant.MqConstant.ROUTING_KEY;

    /** 饮食图片异步识别队列 */
    public static final String DIET_RECOGNITION_QUEUE = org.examplexxx.trainlog.constant.MqConstant.DIET_RECOGNITION_QUEUE;

    /** 饮食图片异步识别路由键 */
    public static final String DIET_RECOGNITION_ROUTING_KEY = org.examplexxx.trainlog.constant.MqConstant.DIET_RECOGNITION_ROUTING_KEY;

    /** 死信交换机：消费重试耗尽后消息转到这里，保证不丢 */
    public static final String DEAD_LETTER_EXCHANGE = org.examplexxx.trainlog.constant.MqConstant.DEAD_LETTER_EXCHANGE;

    /** 死信队列 */
    public static final String DEAD_LETTER_QUEUE = org.examplexxx.trainlog.constant.MqConstant.DEAD_LETTER_QUEUE;

    /** 死信路由键 */
    public static final String DEAD_LETTER_ROUTING_KEY = org.examplexxx.trainlog.constant.MqConstant.DEAD_LETTER_ROUTING_KEY;

    @Bean
    public TopicExchange trainlogExchange() {
        return ExchangeBuilder.topicExchange(EXCHANGE)
                .durable(true)
                .build();
    }

    @Bean
    public Queue trainlogQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    @Bean
    public Binding trainlogBinding(@Qualifier("trainlogQueue") Queue trainlogQueue,
                                   @Qualifier("trainlogExchange") TopicExchange trainlogExchange) {
        return BindingBuilder.bind(trainlogQueue)
                .to(trainlogExchange)
                .with(ROUTING_KEY);
    }

    @Bean
    public Queue dietRecognitionQueue() {
        // 消费重试耗尽 / 被 reject 时，消息转投死信交换机，而不是直接丢弃
        return QueueBuilder.durable(DIET_RECOGNITION_QUEUE)
                .withArgument("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", DEAD_LETTER_ROUTING_KEY)
                .build();
    }

    @Bean
    public Declarables recognitionQueues(TopicExchange trainlogExchange, DirectExchange trainlogDeadLetterExchange) {
        Queue work = QueueBuilder.durable(MqConstant.RECOGNITION_WORK_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(MqConstant.RECOGNITION_DEAD_KEY)
                .build();
        Queue dead = QueueBuilder.durable(MqConstant.RECOGNITION_DEAD_QUEUE).build();
        return new Declarables(work, dead,
                BindingBuilder.bind(work).to(trainlogExchange).with(MqConstant.RECOGNITION_WORK_KEY),
                BindingBuilder.bind(dead).to(trainlogDeadLetterExchange).with(MqConstant.RECOGNITION_DEAD_KEY));
    }

    @Bean
    public DirectExchange trainlogDeadLetterExchange() {
        return ExchangeBuilder.directExchange(DEAD_LETTER_EXCHANGE)
                .durable(true)
                .build();
    }

    @Bean
    public Queue trainlogDeadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public Binding trainlogDeadLetterBinding(
            @Qualifier("trainlogDeadLetterQueue") Queue trainlogDeadLetterQueue,
            @Qualifier("trainlogDeadLetterExchange") DirectExchange trainlogDeadLetterExchange) {
        return BindingBuilder.bind(trainlogDeadLetterQueue)
                .to(trainlogDeadLetterExchange)
                .with(DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public Binding dietRecognitionBinding(@Qualifier("dietRecognitionQueue") Queue dietRecognitionQueue,
                                          @Qualifier("trainlogExchange") TopicExchange trainlogExchange) {
        return BindingBuilder.bind(dietRecognitionQueue)
                .to(trainlogExchange)
                .with(DIET_RECOGNITION_ROUTING_KEY);
    }

    /**
     * 消息体按 JSON 序列化，发 Map/POJO 都能直接用。
     * Spring Boot 会把这个 MessageConverter 同时应用到 RabbitTemplate 和监听容器。
     *
     * 使用 Spring AMQP 4 的 Jackson 3 转换器，并限制可反序列化的消息包。
     */
    @Bean
    public MessageConverter rabbitMessageConverter() {
        return new JacksonJsonMessageConverter(DietRecognitionMessageDTO.class.getPackageName());
    }

    /**
     * 启动后主动声明一次交换机/队列，避免必须先发一条消息才能在 RabbitMQ 控制台看到。
     * RabbitMQ 没启动时只记警告，不影响项目启动。
     */
    @Bean
    public RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        RabbitAdmin admin = new RabbitAdmin(connectionFactory);
        admin.setAutoStartup(true);
        return admin;
    }

    @Bean
    public ApplicationRunner rabbitAdminInitializer(RabbitAdmin rabbitAdmin) {
        return args -> {
            try {
                rabbitAdmin.initialize();
                log.info("RabbitMQ 交换机/队列声明完成：exchange={}, queue={}", EXCHANGE, QUEUE);
            } catch (Exception e) {
                log.warn("RabbitMQ 初始化失败（不影响项目启动）：{}", e.getMessage());
            }
        };
    }
}
