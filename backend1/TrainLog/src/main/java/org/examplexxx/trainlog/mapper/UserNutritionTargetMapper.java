package org.examplexxx.trainlog.mapper;

import org.examplexxx.trainlog.entity.UserNutritionTarget;

/**
 * 用户营养目标数据访问。SQL 在 resources/mapper/UserNutritionTargetMapper.xml。
 */
public interface UserNutritionTargetMapper {

    UserNutritionTarget findByUserId(Long userId);

    /** 一个用户一行：存在就更新，不存在就插入 */
    int upsert(UserNutritionTarget target);
}
