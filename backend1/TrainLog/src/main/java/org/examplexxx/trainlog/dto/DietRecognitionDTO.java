package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

/**
 * 图片识别饮食入参。
 */
@Data
public class DietRecognitionDTO {

    /** 客户端每次提交生成的幂等编号，网络重试沿用同一编号。 */
    @Schema(description = "同一次识别请求的唯一编号，重试时沿用")
    private String requestId;

    /** BREAKFAST / LUNCH / DINNER，仅用于提示词 */
    @Schema(description = "餐次，如 BREAKFAST、LUNCH、DINNER")
    private String mealType;

    /** data:image/jpeg;base64,... */
    @Schema(description = "图片的 Base64 内容，与 imageUrl 二选一")
    private String imageBase64;

    /** OSS 图片地址（上传后的 URL，与 imageBase64 二选一） */
    @Schema(description = "已上传的图片地址，与 imageBase64 二选一")
    private String imageUrl;

    /** 记录到哪一天，不传默认今天 */
    @Schema(description = "用餐日期，格式 yyyy-MM-dd")
    private LocalDate eatenDate;
}
