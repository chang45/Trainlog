package org.examplexxx.trainlog.dto;

import lombok.Data;

import java.time.LocalDate;

/**
 * 图片识别饮食入参。
 */
@Data
public class DietRecognitionDTO {

    /** 客户端每次提交生成的幂等编号，网络重试沿用同一编号。 */
    private String requestId;

    /** BREAKFAST / LUNCH / DINNER，仅用于提示词 */
    private String mealType;

    /** data:image/jpeg;base64,... */
    private String imageBase64;

    /** OSS 图片地址（上传后的 URL，与 imageBase64 二选一） */
    private String imageUrl;

    /** 记录到哪一天，不传默认今天 */
    private LocalDate eatenDate;
}
