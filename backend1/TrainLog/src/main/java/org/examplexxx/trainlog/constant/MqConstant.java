package org.examplexxx.trainlog.constant;

/**
 * RabbitMQ 交换机 / 队列 / 路由键常量。
 * 统一放在 constant 包，配置类和生产者/消费者都引用这里。
 */
public final class MqConstant {

    private MqConstant() {
    }

    /** 主题交换机 */
    public static final String EXCHANGE = "trainlog.topic";

    /** 默认队列 */
    public static final String QUEUE = "trainlog.default.queue";

    /** 默认路由键 */
    public static final String ROUTING_KEY = "trainlog.default.#";

    /** 饮食识别队列 */
    public static final String DIET_RECOGNITION_QUEUE = "trainlog.diet.recognition.queue";

    /** 饮食识别路由键 */
    public static final String DIET_RECOGNITION_ROUTING_KEY = "trainlog.diet.recognition";

    /** 新投递只携带标识，使用独立路由，避免被旧版本当作全量图片消息处理。 */
    public static final String RECOGNITION_WORK_QUEUE = "trainlog.diet.recognition.v2.queue";
    public static final String RECOGNITION_WORK_KEY = "trainlog.diet.recognition.v2";
    public static final String RECOGNITION_DEAD_QUEUE = "trainlog.diet.recognition.v2.dlq";
    public static final String RECOGNITION_DEAD_KEY = "trainlog.diet.recognition.v2.dead";

    /** 死信交换机 */
    public static final String DEAD_LETTER_EXCHANGE = "trainlog.dlx";

    /** 死信队列 */
    public static final String DEAD_LETTER_QUEUE = "trainlog.dlq";

    /** 死信路由键 */
    public static final String DEAD_LETTER_ROUTING_KEY = "trainlog.dlq";
}
