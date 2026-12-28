package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.enums.ErrorCode;

import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.DietRecordDTO;
import org.examplexxx.trainlog.entity.DietRecord;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.DietRecordMapper;
import org.examplexxx.trainlog.service.DietService;
import org.examplexxx.trainlog.vo.DietRecordVO;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class DietServiceImpl implements DietService {

    private static final Set<String> MEAL_TYPES = org.examplexxx.trainlog.constant.MealTypeConstant.ALL;

    private final DietRecordMapper dietRecordMapper;

    public DietServiceImpl(DietRecordMapper dietRecordMapper) {
        this.dietRecordMapper = dietRecordMapper;
    }

    @Override
    public List<DietRecordVO> list(LocalDate date) {
        Long userId = currentUserId();
        LocalDate day = date == null ? LocalDate.now() : date;
        return dietRecordMapper.findByUserAndDate(userId, day)
                .stream()
                .map(DietRecordVO::from)
                .toList();
    }

    @Override
    public DietRecordVO create(DietRecordDTO dto) {
        return createForUser(currentUserId(), dto, null);
    }

    @Override
    public DietRecordVO createForUser(Long userId, DietRecordDTO dto, String recognitionTaskId) {
        if (userId == null) {
            throw new BizException(ErrorCode.USER_NOT_FOUND);
        }
        DietRecord record = buildRecord(userId, dto);
        record.setRecognitionTaskId(recognitionTaskId);
        record.setCreatedAt(LocalDateTime.now());
        dietRecordMapper.insert(record);
        return DietRecordVO.from(record);
    }

    @Override
    public DietRecordVO update(Long id, DietRecordDTO dto) {
        Long userId = currentUserId();
        DietRecord existing = dietRecordMapper.findById(id, userId);
        if (existing == null) {
            throw new BizException(ErrorCode.DIET_NOT_FOUND);
        }
        DietRecord record = buildRecord(userId, dto);
        record.setId(id);
        if (dto.getEatenDate() == null) {
            record.setEatenDate(existing.getEatenDate());
        }
        dietRecordMapper.update(record);
        return DietRecordVO.from(record);
    }

    @Override
    public void delete(Long id) {
        Long userId = currentUserId();
        if (id == null || dietRecordMapper.delete(id, userId) == 0) {
            throw new BizException(ErrorCode.DIET_NOT_FOUND);
        }
    }

    private DietRecord buildRecord(Long userId, DietRecordDTO dto) {
        if (dto == null) {
            throw new BizException(ErrorCode.BODY_REQUIRED);
        }
        String mealType = normalizeMealType(dto.getMealType());
        if (!StringUtils.hasText(dto.getFoodName())) {
            throw new BizException(ErrorCode.FOOD_NAME_REQUIRED);
        }
        String foodName = dto.getFoodName().trim();
        if (foodName.length() > 100) {
            throw new BizException(ErrorCode.FOOD_NAME_TOO_LONG);
        }
        if (dto.getCalories() != null && (dto.getCalories() < 0 || dto.getCalories() > 5000)) {
            throw new BizException(ErrorCode.CALORIES_RANGE);
        }
        BigDecimal protein = checkMacro(dto.getProtein(), "蛋白质");
        BigDecimal carbs = checkMacro(dto.getCarbs(), "碳水");
        BigDecimal fat = checkMacro(dto.getFat(), "脂肪");

        DietRecord record = new DietRecord();
        record.setUserId(userId);
        record.setMealType(mealType);
        record.setFoodName(foodName);
        record.setCalories(dto.getCalories());
        record.setProtein(protein);
        record.setCarbs(carbs);
        record.setFat(fat);
        record.setEatenDate(dto.getEatenDate() == null ? LocalDate.now() : dto.getEatenDate());
        return record;
    }

    private String normalizeMealType(String mealType) {
        if (!StringUtils.hasText(mealType)) {
            throw new BizException(ErrorCode.MEAL_TYPE_REQUIRED);
        }
        String code = mealType.trim().toUpperCase(Locale.ROOT);
        if (!MEAL_TYPES.contains(code)) {
            throw new BizException(ErrorCode.MEAL_TYPE_INVALID);
        }
        return code;
    }

    private BigDecimal checkMacro(BigDecimal value, String label) {
        if (value == null) {
            return null;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.valueOf(500)) > 0) {
            throw new BizException(ErrorCode.FIELD_RANGE, label);
        }
        return value;
    }

    private Long currentUserId() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        return userId;
    }
}
