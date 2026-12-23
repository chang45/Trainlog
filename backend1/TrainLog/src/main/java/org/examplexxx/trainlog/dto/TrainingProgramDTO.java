package org.examplexxx.trainlog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 新建 / 修改训练计划的入参。
 * items 只在新建时生效，可以一次带上默认计划项；修改计划只用 name/description。
 */
@Data
public class TrainingProgramDTO {

    /** 编辑时携带读取计划时的版本，防止覆盖其他终端的修改。 */
    @Schema(description = "修改前的计划版本号")
    private Integer version;

    /** 计划名 */
    @Schema(description = "训练计划名称")
    private String name;

    /** 描述 */
    @Schema(description = "计划说明")
    private String description;

    /** 计划目标：BULK 增肌 / CUT 减脂 / MAINTAIN 维持 */
    @Schema(description = "训练目标")
    private String goal;

    /** 初始计划项（选填） */
    @Schema(description = "训练计划的项目列表")
    private List<TrainingProgramItemDTO> items;
}
