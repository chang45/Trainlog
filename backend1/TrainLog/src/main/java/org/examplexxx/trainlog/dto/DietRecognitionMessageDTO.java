package org.examplexxx.trainlog.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 新消息仅传 taskId 和 deliveryId，其余字段仅用于接收升级前的消息。
 */
@com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DietRecognitionMessageDTO {

    private String taskId;

    /** 每次重新投递都生成新编号，旧版消息没有此字段。 */
    private String deliveryId;

    private Long userId;

    private String mealType;

    /** data:image/jpeg;base64,... */
    private String imageBase64;

    /** OSS 图片地址（上传后的 URL，与 imageBase64 二选一） */
    private String imageUrl;

    /** ISO 日期，例如 2026-11-28；消息里不用 LocalDate，避免序列化依赖 */
    private String eatenDate;
}
