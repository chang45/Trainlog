package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.constant.TrainingExerciseVideoConstant;
import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.TrainingExerciseDTO;
import org.examplexxx.trainlog.entity.TrainingExercise;
import org.examplexxx.trainlog.utils.TrainingExerciseMediaUtil;
import org.examplexxx.trainlog.vo.TrainingExerciseVO;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.enums.ExerciseMuscleGroup;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.TrainingExerciseMapper;
import org.examplexxx.trainlog.service.TrainingExerciseService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * 动作库查询与管理员维护。
 */
@Service
public class TrainingExerciseServiceImpl implements TrainingExerciseService {

    private final TrainingExerciseMapper trainingExerciseMapper;

    private final TrainingExerciseMediaUtil media;

    public TrainingExerciseServiceImpl(TrainingExerciseMapper trainingExerciseMapper, TrainingExerciseMediaUtil media) {
        this.media = media;
        this.trainingExerciseMapper = trainingExerciseMapper;
    }

    @Override
    public List<TrainingExerciseVO> list(String muscleGroup, String category, String keyword) {
        return trainingExerciseMapper.findAll(muscleGroup, category, keyword).stream().map(media::present).toList();
    }

    @Override
    public TrainingExerciseVO detail(Long id) {
        if (id == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "动作 id");
        }
        TrainingExercise exercise = trainingExerciseMapper.findById(id);
        if (exercise == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        return media.present(exercise);
    }

    @Override
    public TrainingExerciseVO updateVideoUrl(Long id, String videoUrl) {
        if (id == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "动作 id");
        }
        String url = videoUrl == null ? "" : media.stableUrl(videoUrl.trim());
        validateUrl(url);
        trainingExerciseMapper.updateVideoUrl(id, url.isEmpty() ? null : url);
        return detail(id);
    }

    // ==================== 管理员 ====================

    @Override
    public List<TrainingExerciseVO> adminList() {
        requireAdmin();
        return list(null, null, null);
    }

    @Override
    public TrainingExerciseVO createExercise(TrainingExerciseDTO dto) {
        requireAdmin();
        TrainingExercise exercise = new TrainingExercise();
        apply(dto, exercise);
        exercise.setSortOrder(999);
        exercise.setCreatedAt(LocalDateTime.now());
        trainingExerciseMapper.insert(exercise);
        return detail(exercise.getId());
    }

    @Override
    public TrainingExerciseVO updateExercise(Long id, TrainingExerciseDTO dto) {
        requireAdmin();
        if (id == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "动作 id");
        }
        TrainingExercise exercise = new TrainingExercise();
        apply(dto, exercise);
        exercise.setId(id);
        trainingExerciseMapper.update(exercise);
        return detail(id);
    }

    @Override
    public void deleteExercise(Long id) {
        requireAdmin();
        if (id == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "动作 id");
        }
        trainingExerciseMapper.deleteById(id);
    }

    // ==================== 内部 ====================

    private void apply(TrainingExerciseDTO dto, TrainingExercise exercise) {
        if (dto == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "请求体");
        }
        if (!StringUtils.hasText(dto.getName())) {
            throw new BizException(ErrorCode.PARAM_MISSING, "动作名称");
        }
        if (!StringUtils.hasText(dto.getMuscleGroup())) {
            throw new BizException(ErrorCode.PARAM_MISSING, "目标肌群");
        }
        if (!StringUtils.hasText(dto.getCategory())) {
            throw new BizException(ErrorCode.PARAM_MISSING, "分类");
        }
        if (!StringUtils.hasText(dto.getDifficulty())) {
            throw new BizException(ErrorCode.PARAM_MISSING, "难度");
        }
        String url = dto.getVideoUrl() == null ? "" : media.stableUrl(dto.getVideoUrl().trim());
        validateUrl(url);

        ExerciseMuscleGroup group;
        try {
            group = ExerciseMuscleGroup.valueOf(dto.getMuscleGroup().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.FIELD_INVALID, "目标肌群");
        }
        if (!group.getCategory().equalsIgnoreCase(dto.getCategory().trim())) {
            throw new BizException(ErrorCode.FIELD_INVALID, "动作分类");
        }

        exercise.setName(dto.getName().trim());
        exercise.setMuscleGroup(group.name());
        exercise.setCategory(group.getCategory());
        exercise.setDifficulty(dto.getDifficulty().trim().toUpperCase());
        exercise.setEquipment(dto.getEquipment() == null ? null : dto.getEquipment().trim());
        exercise.setDescription(dto.getDescription());
        exercise.setTips(dto.getTips());
        exercise.setVideoUrl(url.isEmpty() ? null : url);
        exercise.setCoverUrl(media.stableUrl(dto.getCoverUrl()));
    }

    private void validateUrl(String url) {
        if (url == null || url.isEmpty()) {
            return;
        }
        if (url.length() > TrainingExerciseVideoConstant.MAX_URL_LENGTH) {
            throw new BizException(ErrorCode.VIDEO_URL_INVALID);
        }
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.VIDEO_URL_INVALID);
        }
        if (uri.getScheme() == null
                || !TrainingExerciseVideoConstant.WEB_SCHEMES.contains(uri.getScheme().toLowerCase(Locale.ROOT))
                || uri.getHost() == null
                || TrainingExerciseVideoConstant.BILIBILI_HOST.matcher(uri.getHost()).find()) {
            throw new BizException(ErrorCode.VIDEO_URL_INVALID);
        }
    }

    private void requireAdmin() {
        if (!UserRoleConstant.ADMIN.equalsIgnoreCase(BaseContext.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
