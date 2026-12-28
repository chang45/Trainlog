package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.enums.ErrorCode;

import org.examplexxx.trainlog.enums.TrainingType;
import org.examplexxx.trainlog.constant.CoachConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.TrainingProgramDTO;
import org.examplexxx.trainlog.dto.TrainingProgramItemDTO;
import org.examplexxx.trainlog.entity.TrainingProgram;
import org.examplexxx.trainlog.entity.TrainingProgramItem;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.TrainingProgramItemMapper;
import org.examplexxx.trainlog.mapper.TrainingProgramMapper;
import org.examplexxx.trainlog.mapper.CoachMapper;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;
import org.examplexxx.trainlog.service.TrainingProgramService;
import org.examplexxx.trainlog.vo.TrainingProgramItemVO;
import org.examplexxx.trainlog.vo.TrainingProgramVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class TrainingProgramServiceImpl implements TrainingProgramService {

    private static final int MAX_PROGRAMS = 10;

    private final TrainingProgramMapper trainingProgramMapper;
    private final TrainingProgramItemMapper trainingProgramItemMapper;
    private final CoachMapper coachMapper;
    private final AuthMapper authMapper;

    public TrainingProgramServiceImpl(TrainingProgramMapper trainingProgramMapper,
                                      TrainingProgramItemMapper trainingProgramItemMapper, CoachMapper coachMapper,
                                      AuthMapper authMapper) {
        this.trainingProgramMapper = trainingProgramMapper;
        this.trainingProgramItemMapper = trainingProgramItemMapper;
        this.coachMapper = coachMapper;
        this.authMapper = authMapper;
    }

    @Override
    public List<TrainingProgramVO> list() {
        Long userId = currentUserId();
        List<TrainingProgramVO> result = new ArrayList<>();
        for (TrainingProgram program : trainingProgramMapper.findByUser(userId)) {
            result.add(toVO(program));
        }
        return result;
    }

    @Override
    @Transactional
    public TrainingProgramVO create(TrainingProgramDTO dto) {
        Long userId = currentUserId();
        String name = requireName(dto);
        UserWriteLockUtil.lock(authMapper, userId);
        int count = trainingProgramMapper.countByUser(userId);
        if (count >= MAX_PROGRAMS) {
            throw new BizException(ErrorCode.PROGRAM_LIMIT, MAX_PROGRAMS);
        }

        LocalDateTime now = LocalDateTime.now();
        TrainingProgram program = new TrainingProgram();
        program.setUserId(userId);
        program.setCreatedBy(userId);
        program.setSource(CoachConstant.SELF);
        program.setName(name);
        program.setDescription(trimToNull(dto.getDescription(), 200, ErrorCode.DESCRIPTION_TOO_LONG));
        program.setGoal(normalizeProgramGoal(dto.getGoal()));
        // 第一个计划默认设为当前计划
        program.setActive(count == 0);
        program.setVersion(0);
        program.setCreatedAt(now);
        program.setUpdatedAt(now);
        trainingProgramMapper.insert(program);

        if (dto.getItems() != null) {
            for (TrainingProgramItemDTO itemDTO : dto.getItems()) {
                insertItem(program.getId(), itemDTO);
            }
        }
        return toVO(program);
    }

    @Override
    @Transactional
    public TrainingProgramVO update(Long id, TrainingProgramDTO dto) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        TrainingProgram program = requireOwned(id, userId);
        if (dto != null && dto.getVersion() != null && !Objects.equals(dto.getVersion(), program.getVersion()))
            throw new BizException(ErrorCode.COACH_PROGRAM_CHANGED);
        program.setName(requireName(dto));
        program.setDescription(trimToNull(dto.getDescription(), 200, ErrorCode.DESCRIPTION_TOO_LONG));
        program.setGoal(normalizeProgramGoal(dto.getGoal()));
        program.setUpdatedAt(LocalDateTime.now());
        if (trainingProgramMapper.update(program) != 1) throw new BizException(ErrorCode.COACH_PROGRAM_CHANGED);
        program.setVersion(program.getVersion() + 1);
        return toVO(program);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        requireOwned(id, userId);
        coachMapper.deletePendingByProgram(id);
        if (id == null || trainingProgramMapper.delete(id, userId) == 0) {
            throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        }
    }

    @Override
    @Transactional
    public TrainingProgramVO setActive(Long id) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        TrainingProgram program = requireOwned(id, userId);
        if (Boolean.TRUE.equals(program.getActive())) return toVO(program);
        trainingProgramMapper.clearActive(userId);
        if (trainingProgramMapper.updateActive(id, userId, true, LocalDateTime.now()) != 1)
            throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        program.setActive(true);
        program.setVersion(program.getVersion() + 1);
        return toVO(program);
    }

    @Override
    @Transactional
    public TrainingProgramItemVO addItem(Long programId, TrainingProgramItemDTO dto) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        requireOwned(programId, userId);
        TrainingProgramItemVO result = TrainingProgramItemVO.from(insertItem(programId, dto));
        trainingProgramMapper.bumpVersion(programId, userId);
        return result;
    }

    @Override
    @Transactional
    public TrainingProgramItemVO updateItem(Long programId, Long itemId, TrainingProgramItemDTO dto) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        requireOwned(programId, userId);
        TrainingProgramItem item = trainingProgramItemMapper.findById(itemId, programId);
        if (item == null) {
            throw new BizException(ErrorCode.PROGRAM_ITEM_NOT_FOUND);
        }
        applyItem(dto, item);
        item.setProgramId(programId);
        trainingProgramItemMapper.update(item);
        trainingProgramMapper.bumpVersion(programId, userId);
        return TrainingProgramItemVO.from(item);
    }

    @Override
    @Transactional
    public void deleteItem(Long programId, Long itemId) {
        Long userId = currentUserId();
        UserWriteLockUtil.lock(authMapper, userId);
        requireOwned(programId, userId);
        if (itemId == null || trainingProgramItemMapper.findById(itemId, programId) == null) {
            throw new BizException(ErrorCode.PROGRAM_ITEM_NOT_FOUND);
        }
        coachMapper.deletePendingByItem(itemId);
        if (itemId == null || trainingProgramItemMapper.delete(itemId, programId) == 0) {
            throw new BizException(ErrorCode.PROGRAM_ITEM_NOT_FOUND);
        }
        trainingProgramMapper.bumpVersion(programId, userId);
    }

    private TrainingProgramItem insertItem(Long programId, TrainingProgramItemDTO dto) {
        TrainingProgramItem item = new TrainingProgramItem();
        applyItem(dto, item);
        item.setProgramId(programId);
        trainingProgramItemMapper.insert(item);
        return item;
    }

    private void applyItem(TrainingProgramItemDTO dto, TrainingProgramItem item) {
        if (dto == null) {
            throw new BizException(ErrorCode.BODY_REQUIRED);
        }
        if (dto.getNote() != null && dto.getNote().length() > 60) {
            throw new BizException(ErrorCode.ITEM_NOTE_TOO_LONG);
        }

        TrainingType type = TrainingType.find(dto.getType()).orElse(null);
        String category;
        String typeCode = null;
        if (type != null) {
            category = type.getCategory();
            typeCode = type.name();
            if (dto.getCategory() != null && !dto.getCategory().isBlank()
                    && !category.equalsIgnoreCase(dto.getCategory().trim())) {
                throw new BizException(ErrorCode.CATEGORY_TYPE_MISMATCH);
            }
        } else if (dto.getType() != null && !dto.getType().isBlank()) {
            throw new BizException(ErrorCode.UNKNOWN_TRAINING_TYPE);
        } else {
            category = normalizeCategory(dto.getCategory());
        }

        item.setCategory(category);
        item.setType(typeCode);
        item.setGoal(normalizeGoal(dto.getGoal()));
        item.setNote(dto.getNote() == null ? null : dto.getNote().trim());
        item.setSort(dto.getSort() == null ? 0 : Math.max(dto.getSort(), 0));
    }

    private String normalizeGoal(String goal) {
        if (goal == null || goal.isBlank()) {
            return null;
        }
        String code = goal.trim().toUpperCase(Locale.ROOT);
        if (!"BULK".equals(code) && !"CUT".equals(code)) {
            throw new BizException(ErrorCode.STAGE_GOAL_INVALID);
        }
        return code;
    }

    private String normalizeProgramGoal(String goal) {
        if (goal == null || goal.isBlank()) {
            return "MAINTAIN";
        }
        String code = goal.trim().toUpperCase(Locale.ROOT);
        if (!"BULK".equals(code) && !"CUT".equals(code) && !"MAINTAIN".equals(code)) {
            throw new BizException(ErrorCode.PROGRAM_GOAL_INVALID);
        }
        return code;
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new BizException(ErrorCode.CATEGORY_REQUIRED);
        }
        String value = category.trim().toUpperCase();
        if (!"STRENGTH".equals(value) && !"CARDIO".equals(value)) {
            throw new BizException(ErrorCode.UNKNOWN_CATEGORY);
        }
        return value;
    }

    private TrainingProgramVO toVO(TrainingProgram program) {
        TrainingProgramVO vo = TrainingProgramVO.from(program);
        List<TrainingProgramItemVO> items = new ArrayList<>();
        for (TrainingProgramItem item : trainingProgramItemMapper.findByProgram(program.getId())) {
            items.add(TrainingProgramItemVO.from(item));
        }
        vo.setItems(items);
        return vo;
    }

    private TrainingProgram requireOwned(Long id, Long userId) {
        if (id == null) {
            throw new BizException(ErrorCode.PROGRAM_ID_REQUIRED);
        }
        TrainingProgram program = trainingProgramMapper.findById(id, userId);
        if (program == null) {
            throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        }
        return program;
    }

    private String requireName(TrainingProgramDTO dto) {
        if (dto == null) {
            throw new BizException(ErrorCode.BODY_REQUIRED);
        }
        String name = dto.getName() == null ? "" : dto.getName().trim();
        if (name.isEmpty()) {
            throw new BizException(ErrorCode.PROGRAM_NAME_REQUIRED);
        }
        if (name.length() > 50) {
            throw new BizException(ErrorCode.PROGRAM_NAME_TOO_LONG);
        }
        return name;
    }

    private String trimToNull(String value, int max, ErrorCode tooLongError) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > max) {
            throw new BizException(tooLongError);
        }
        return trimmed;
    }

    private Long currentUserId() {
        Long userId = BaseContext.getCurrentId();
        if (userId == null) {
            throw new BizException(ErrorCode.PLEASE_LOGIN);
        }
        return userId;
    }
}
