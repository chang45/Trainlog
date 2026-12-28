package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.constant.CoachConstant;
import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.CoachProgramDTO;
import org.examplexxx.trainlog.dto.CoachTaskDTO;
import org.examplexxx.trainlog.entity.CoachInvitation;
import org.examplexxx.trainlog.entity.CoachRelation;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.entity.TrainingProgram;
import org.examplexxx.trainlog.entity.TrainingProgramItem;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.enums.TrainingType;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.CoachMapper;
import org.examplexxx.trainlog.mapper.TrainingRecordMapper;
import org.examplexxx.trainlog.mapper.TrainingProgramMapper;
import org.examplexxx.trainlog.mapper.TrainingProgramItemMapper;
import org.examplexxx.trainlog.service.CoachService;
import org.examplexxx.trainlog.vo.CoachStudentVO;
import org.examplexxx.trainlog.vo.WeeklyTaskVO;
import org.examplexxx.trainlog.vo.TrainingRecordVO;
import org.examplexxx.trainlog.vo.TrainingProgramVO;
import org.examplexxx.trainlog.vo.TrainingProgramItemVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.examplexxx.trainlog.utils.UserWriteLockUtil;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CoachServiceImpl implements CoachService {
    private final CoachMapper mapper;
    private final AuthMapper authMapper;
    private final TrainingRecordMapper recordMapper;
    private final TrainingProgramMapper programMapper;
    private final TrainingProgramItemMapper itemMapper;

    public CoachServiceImpl(CoachMapper mapper, AuthMapper authMapper, TrainingRecordMapper recordMapper,
                            TrainingProgramMapper programMapper, TrainingProgramItemMapper itemMapper) {
        this.mapper = mapper;
        this.authMapper = authMapper;
        this.recordMapper = recordMapper;
        this.programMapper = programMapper;
        this.itemMapper = itemMapper;
    }

    private Long actor() {
        Long id = BaseContext.getCurrentId();
        if (id == null) throw new BizException(ErrorCode.PLEASE_LOGIN);
        return id;
    }

    private void requireCoach() {
        if (!UserRoleConstant.COACH.equals(BaseContext.getRole())) throw new BizException(ErrorCode.FORBIDDEN);
    }

    private CoachRelation requireRelation(Long studentId) {
        requireCoach();
        CoachRelation relation = mapper.activeRelation(actor(), studentId);
        SysUser student = studentId == null ? null : authMapper.findById(studentId);
        if (relation == null || student == null || student.getEnabled() == null || student.getEnabled() == 0)
            throw new BizException(ErrorCode.COACH_RELATION_REQUIRED);
        return relation;
    }

    /** 教练关系和计划写入统一先按主键锁定两端用户，再读取当前关系。 */
    private CoachRelation requireRelationForWrite(Long studentId) {
        requireCoach();
        UserWriteLockUtil.lockPair(authMapper, actor(), studentId);
        SysUser coach = authMapper.findById(actor());
        if (coach == null || !UserRoleConstant.COACH.equals(coach.getRole()) || !Integer.valueOf(1).equals(coach.getEnabled()))
            throw new BizException(ErrorCode.FORBIDDEN);
        return requireRelation(studentId);
    }

    private void requireMonday(LocalDate date) {
        if (date == null || date.getDayOfWeek() != DayOfWeek.MONDAY)
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CoachInvitation invite(String username) {
        requireCoach();
        if (username == null || username.isBlank()) throw new BizException(ErrorCode.USERNAME_REQUIRED);
        SysUser student = authMapper.findByUsername(username.trim());
        if (student == null || student.getEnabled() == null || student.getEnabled() == 0)
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        if (student.getId().equals(actor())) throw new BizException(ErrorCode.CANNOT_ADD_SELF);
        UserWriteLockUtil.lockPair(authMapper, actor(), student.getId());
        SysUser coach = authMapper.findById(actor());
        student = authMapper.findById(student.getId());
        if (coach == null || !UserRoleConstant.COACH.equals(coach.getRole()) || !Integer.valueOf(1).equals(coach.getEnabled()))
            throw new BizException(ErrorCode.FORBIDDEN);
        if (student == null || !Integer.valueOf(1).equals(student.getEnabled()))
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        if (mapper.activeStudentRelation(student.getId()) != null) throw new BizException(ErrorCode.COACH_ALREADY_BOUND);
        if (mapper.pendingInvitation(actor(), student.getId()) > 0) throw new BizException(ErrorCode.DATA_EXISTS);
        CoachInvitation invitation = new CoachInvitation();
        invitation.setCoachId(actor());
        invitation.setStudentId(student.getId());
        invitation.setStatus(CoachConstant.PENDING);
        invitation.setCreatedAt(LocalDateTime.now());
        invitation.setExpiresAt(invitation.getCreatedAt().plusDays(7));
        mapper.invite(invitation);
        return mapper.invitation(invitation.getId());
    }

    @Override
    public List<CoachInvitation> invitations() {
        return UserRoleConstant.COACH.equals(BaseContext.getRole())
                ? mapper.invitationsForCoach(actor()) : mapper.invitationsForStudent(actor());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CoachRelation accept(Long id) {
        CoachInvitation invitation = mapper.invitation(id);
        if (invitation == null || !actor().equals(invitation.getStudentId()))
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        UserWriteLockUtil.lockPair(authMapper, invitation.getCoachId(), actor());
        invitation = mapper.lockInvitation(id);
        if (invitation == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        SysUser coach = authMapper.findById(invitation.getCoachId());
        if (!CoachConstant.PENDING.equals(invitation.getStatus()) || !invitation.getExpiresAt().isAfter(LocalDateTime.now())
                || coach == null || coach.getEnabled() == 0 || !UserRoleConstant.COACH.equals(coach.getRole()))
            throw new BizException(ErrorCode.COACH_INVITATION_INVALID);
        if (mapper.activeStudentRelation(actor()) != null) throw new BizException(ErrorCode.COACH_ALREADY_BOUND);
        CoachRelation relation = new CoachRelation();
        relation.setCoachId(invitation.getCoachId());
        relation.setStudentId(actor());
        relation.setStatus(CoachConstant.ACTIVE);
        relation.setDietAccess(false);
        relation.setBodyMetricsAccess(false);
        mapper.insertRelation(relation);
        if (mapper.changeInvitation(id, CoachConstant.ACCEPTED) != 1)
            throw new BizException(ErrorCode.COACH_INVITATION_INVALID);
        return mapper.relationById(relation.getId());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reject(Long id) {
        CoachInvitation invitation = mapper.invitation(id);
        if (invitation == null || !actor().equals(invitation.getStudentId()))
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        UserWriteLockUtil.lockPair(authMapper, invitation.getCoachId(), actor());
        if (mapper.changeInvitation(id, CoachConstant.REJECTED) == 0)
            throw new BizException(ErrorCode.COACH_INVITATION_INVALID);
    }

    @Override
    public CoachRelation myRelation() { return mapper.activeStudentRelation(actor()); }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void end(Long id) {
        CoachRelation relation = mapper.relationById(id);
        if (relation == null || (!actor().equals(relation.getCoachId()) && !actor().equals(relation.getStudentId())))
            throw new BizException(ErrorCode.COACH_RELATION_REQUIRED);
        UserWriteLockUtil.lockPair(authMapper, relation.getCoachId(), relation.getStudentId());
        if (mapper.endRelation(id, relation.getStudentId()) == 0)
            throw new BizException(ErrorCode.COACH_RELATION_REQUIRED);
        mapper.deletePendingByRelation(id);
    }

    @Override
    public CoachRelation permissions(Long id, boolean diet, boolean body) {
        if (mapper.updatePermissions(id, actor(), diet, body) == 0)
            throw new BizException(ErrorCode.COACH_RELATION_REQUIRED);
        return mapper.relationById(id);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Long createProgram(Long studentId, CoachProgramDTO dto) {
        CoachRelation relation = requireRelationForWrite(studentId);
        TrainingProgram program = new TrainingProgram();
        applyProgramFields(program, dto);
        LocalDate weekStart = dto.getWeekStart() == null ? currentWeek() : dto.getWeekStart();
        requireMonday(weekStart);
        List<CoachTaskDTO> tasks = requireTaskRows(dto, 0);
        tasks.forEach(task -> validateTask(weekStart, task));
        program.setUserId(studentId);
        program.setCreatedBy(actor());
        program.setSource(CoachConstant.COACH);
        program.setCoachRelationId(relation.getId());
        program.setCreatedAt(LocalDateTime.now());
        program.setUpdatedAt(program.getCreatedAt());
        mapper.insertProgram(program);
        for (CoachTaskDTO task : tasks) {
            insertTask(studentId, relation.getId(), program.getId(), weekStart, task);
        }
        return program.getId();
    }

    private LocalDate currentWeek() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private void applyProgramFields(TrainingProgram program, CoachProgramDTO dto) {
        if (dto == null || dto.getName() == null || dto.getName().isBlank())
            throw new BizException(ErrorCode.PROGRAM_NAME_REQUIRED);
        String name = dto.getName().trim();
        if (name.length() > 50) throw new BizException(ErrorCode.PROGRAM_NAME_TOO_LONG);
        if (dto.getDescription() != null && dto.getDescription().length() > 200)
            throw new BizException(ErrorCode.DESCRIPTION_TOO_LONG);
        String goal = dto.getGoal() == null ? CoachConstant.MAINTAIN : dto.getGoal().trim().toUpperCase();
        if (!List.of(CoachConstant.BULK, CoachConstant.CUT, CoachConstant.MAINTAIN).contains(goal))
            throw new BizException(ErrorCode.PROGRAM_GOAL_INVALID);
        program.setName(name);
        program.setDescription(dto.getDescription());
        program.setGoal(goal);
        program.setUpdatedAt(LocalDateTime.now());
    }

    private List<CoachTaskDTO> requireTaskRows(CoachProgramDTO dto, int lockedCount) {
        List<CoachTaskDTO> tasks = dto.getTasks();
        if (tasks == null || (tasks.isEmpty() && lockedCount == 0))
            throw new BizException(ErrorCode.COACH_PROGRAM_TASK_REQUIRED);
        if (tasks.size() + lockedCount > CoachConstant.MAX_WEEKLY_PLAN_TASKS)
            throw new BizException(ErrorCode.COACH_PROGRAM_TASK_LIMIT, CoachConstant.MAX_WEEKLY_PLAN_TASKS);
        return tasks;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateProgram(Long studentId, Long programId, CoachProgramDTO dto) {
        CoachRelation relation = requireRelationForWrite(studentId);
        TrainingProgram program = mapper.editableProgramForUpdate(programId, studentId, actor(), relation.getId());
        if (program == null) throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        if (dto != null && dto.getVersion() != null && !Objects.equals(dto.getVersion(), program.getVersion()))
            throw new BizException(ErrorCode.COACH_PROGRAM_CHANGED);
        applyProgramFields(program, dto);
        LocalDate weekStart = dto.getWeekStart() == null ? currentWeek() : dto.getWeekStart();
        requireMonday(weekStart);
        if (weekStart.isBefore(currentWeek())) throw new BizException(ErrorCode.COACH_PROGRAM_PAST_WEEK);
        if (CoachConstant.SELF.equals(program.getSource())) {
            if (!weekStart.equals(currentWeek())) throw new BizException(ErrorCode.COACH_PROGRAM_SELF_WEEK);
            updatePersonalProgram(program, dto, weekStart);
        } else {
            updateWeeklyProgram(program, dto, relation.getId(), weekStart);
        }
        if (mapper.updateProgram(program) != 1) throw new BizException(ErrorCode.COACH_PROGRAM_CHANGED);
        if (CoachConstant.SELF.equals(program.getSource()) && Boolean.TRUE.equals(program.getActive())) {
            mapper.materializePersonalWeek(studentId, weekStart, LocalDateTime.now());
        }
    }

    private Set<Long> validateEditRows(List<CoachTaskDTO> rows, Set<Long> editableIds, LocalDate weekStart) {
        Set<Long> submitted = new HashSet<>();
        for (CoachTaskDTO row : rows) {
            validateTask(weekStart, row);
            if (row.getId() != null && (!editableIds.contains(row.getId()) || !submitted.add(row.getId())))
                throw new BizException(ErrorCode.COACH_PROGRAM_CHANGED);
        }
        return submitted;
    }

    private void updateWeeklyProgram(TrainingProgram program, CoachProgramDTO dto, Long relationId, LocalDate weekStart) {
        List<WeeklyTaskVO> existing = mapper.programWeekForUpdate(program.getUserId(), program.getId(), weekStart);
        if (existing.isEmpty()) throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
        var editable = existing.stream().filter(row -> row.getRecordId() == null && Objects.equals(row.getCoachRelationId(), relationId))
                .collect(Collectors.toMap(WeeklyTaskVO::getId, Function.identity()));
        List<CoachTaskDTO> rows = requireTaskRows(dto, existing.size() - editable.size());
        Set<Long> submitted = validateEditRows(rows, editable.keySet(), weekStart);
        for (WeeklyTaskVO existingRow : editable.values()) {
            if (!submitted.contains(existingRow.getId()) && mapper.deleteTask(existingRow.getId(), relationId) == 0)
                throw new BizException(ErrorCode.COACH_PROGRAM_CHANGED);
        }
        for (CoachTaskDTO row : rows) {
            if (row.getId() == null) {
                insertTask(program.getUserId(), relationId, program.getId(), weekStart, row);
            } else {
                WeeklyTaskVO task = editable.get(row.getId());
                fillTask(task, row);
                if (mapper.updatePendingTask(task) == 0) throw new BizException(ErrorCode.COACH_PROGRAM_CHANGED);
            }
        }
    }

    private void updatePersonalProgram(TrainingProgram program, CoachProgramDTO dto, LocalDate weekStart) {
        // 已经完成的周任务保留原快照，只有未完成的当前及未来任务随模板更新。
        if (Boolean.TRUE.equals(program.getActive())) mapper.materializePersonalWeek(program.getUserId(), weekStart, LocalDateTime.now());
        List<TrainingProgramItem> items = itemMapper.findByProgramForUpdate(program.getId());
        Set<Long> locked = mapper.programWeekForUpdate(program.getUserId(), program.getId(), weekStart).stream()
                .filter(row -> row.getRecordId() != null && row.getProgramItemId() != null)
                .map(WeeklyTaskVO::getProgramItemId).collect(Collectors.toSet());
        var editable = items.stream().filter(item -> !locked.contains(item.getId()))
                .collect(Collectors.toMap(TrainingProgramItem::getId, Function.identity()));
        List<CoachTaskDTO> rows = requireTaskRows(dto, items.size() - editable.size());
        Set<Long> submitted = validateEditRows(rows, editable.keySet(), weekStart);
        for (CoachTaskDTO row : rows) {
            if (row.getNote() != null && row.getNote().length() > CoachConstant.MAX_PERSONAL_ITEM_NOTE)
                throw new BizException(ErrorCode.ITEM_NOTE_TOO_LONG);
            if (row.getGoal() != null && !List.of(CoachConstant.BULK, CoachConstant.CUT).contains(row.getGoal()))
                throw new BizException(ErrorCode.STAGE_GOAL_INVALID);
            if (row.getScheduledDate() != null || row.getTargetDuration() != null || row.getTargetDistance() != null)
                throw new BizException(ErrorCode.COACH_PROGRAM_SELF_WEEK);
        }
        for (TrainingProgramItem item : editable.values()) {
            if (!submitted.contains(item.getId())) {
                mapper.deletePendingByItemFrom(item.getId(), weekStart);
                itemMapper.delete(item.getId(), program.getId());
            }
        }
        int sort = items.stream().map(TrainingProgramItem::getSort).filter(Objects::nonNull).max(Integer::compareTo).orElse(0);
        for (CoachTaskDTO row : rows) {
            TrainingProgramItem item = row.getId() == null ? new TrainingProgramItem() : editable.get(row.getId());
            item.setProgramId(program.getId());
            item.setCategory(row.getCategory());
            item.setType(normalizeType(row.getType()));
            item.setGoal(row.getGoal());
            item.setNote(row.getNote());
            if (item.getId() == null) {
                item.setSort(++sort);
                itemMapper.insert(item);
            } else {
                itemMapper.replaceForCoach(item);
                mapper.syncPendingPersonalTasks(item, weekStart);
            }
        }
    }

    @Override
    public List<TrainingProgramVO> studentPrograms(Long studentId) {
        CoachRelation relation = requireRelation(studentId);
        return programMapper.findByUser(studentId).stream()
                .filter(program -> CoachConstant.SELF.equals(program.getSource())
                        || Objects.equals(relation.getId(), program.getCoachRelationId()))
                .map(program -> {
                    TrainingProgramVO value = TrainingProgramVO.from(program);
                    if (CoachConstant.SELF.equals(program.getSource()))
                        value.setItems(itemMapper.findByProgram(program.getId()).stream().map(TrainingProgramItemVO::from).toList());
                    return value;
                }).toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public WeeklyTaskVO addTask(Long studentId, LocalDate weekStart, CoachTaskDTO dto) {
        CoachRelation relation = requireRelationForWrite(studentId);
        requireMonday(weekStart);
        validateTask(weekStart, dto);
        if (dto.getProgramId() != null) {
            TrainingProgram owned = mapper.coachProgram(dto.getProgramId(), studentId, actor());
            if (owned == null || !Objects.equals(owned.getCoachRelationId(), relation.getId()))
                throw new BizException(ErrorCode.PROGRAM_NOT_FOUND);
            if (mapper.weekTasks(studentId, weekStart).stream().filter(task -> Objects.equals(task.getProgramId(), owned.getId())).count()
                    >= CoachConstant.MAX_WEEKLY_PLAN_TASKS)
                throw new BizException(ErrorCode.COACH_PROGRAM_TASK_LIMIT, CoachConstant.MAX_WEEKLY_PLAN_TASKS);
        }
        WeeklyTaskVO task = insertTask(studentId, relation.getId(), dto.getProgramId(), weekStart, dto);
        if (dto.getProgramId() != null) programMapper.bumpVersion(dto.getProgramId(), studentId);
        return mapper.taskById(task.getId());
    }

    private void validateTask(LocalDate weekStart, CoachTaskDTO dto) {
        if (dto == null || dto.getCategory() == null) throw new BizException(ErrorCode.CATEGORY_REQUIRED);
        if (dto.getScheduledDate() != null && (dto.getScheduledDate().isBefore(weekStart)
                || dto.getScheduledDate().isAfter(weekStart.plusDays(6))))
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
        if (!List.of("STRENGTH", "CARDIO").contains(dto.getCategory()))
            throw new BizException(ErrorCode.UNKNOWN_CATEGORY);
        if (dto.getType() != null && !dto.getType().isBlank()) {
            TrainingType type = TrainingType.find(dto.getType())
                    .orElseThrow(() -> new BizException(ErrorCode.UNKNOWN_TRAINING_TYPE));
            if (!type.getCategory().equals(dto.getCategory()))
                throw new BizException(ErrorCode.CATEGORY_TYPE_MISMATCH);
        }
        if (dto.getTargetDuration() != null && (dto.getTargetDuration() < 1 || dto.getTargetDuration() > 1440))
            throw new BizException(ErrorCode.DURATION_TOO_SHORT);
        if (dto.getTargetDistance() != null && dto.getTargetDistance().signum() < 0)
            throw new BizException(ErrorCode.DISTANCE_NEGATIVE);
        if (dto.getNote() != null && dto.getNote().length() > 200)
            throw new BizException(ErrorCode.DESCRIPTION_TOO_LONG);
    }

    private WeeklyTaskVO insertTask(Long studentId, Long relationId, Long programId,
                                    LocalDate weekStart, CoachTaskDTO dto) {
        WeeklyTaskVO task = new WeeklyTaskVO();
        task.setStudentId(studentId);
        task.setProgramId(programId);
        task.setCoachRelationId(relationId);
        task.setCreatedBy(actor());
        task.setWeekStart(weekStart);
        fillTask(task, dto);
        mapper.insertTask(task);
        return task;
    }

    private String normalizeType(String type) {
        return type == null || type.isBlank() ? null : type.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private void fillTask(WeeklyTaskVO task, CoachTaskDTO dto) {
        task.setScheduledDate(dto.getScheduledDate());
        task.setCategory(dto.getCategory());
        task.setType(normalizeType(dto.getType()));
        task.setTargetDuration(dto.getTargetDuration());
        task.setTargetDistance(dto.getTargetDistance());
        task.setNote(dto.getNote());
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteTask(Long studentId, Long id) {
        CoachRelation relation = requireRelationForWrite(studentId);
        WeeklyTaskVO task = mapper.taskById(id);
        if (task == null || !Objects.equals(task.getStudentId(), studentId)
                || !Objects.equals(task.getCoachRelationId(), relation.getId()))
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        if (task.getRecordId() != null || mapper.deleteTask(id, relation.getId()) == 0)
            throw new BizException(ErrorCode.WEEK_TASK_COMPLETED);
        if (task.getProgramId() != null) programMapper.bumpVersion(task.getProgramId(), studentId);
    }

    @Override
    @Transactional
    public List<WeeklyTaskVO> myWeek(LocalDate weekStart) {
        requireMonday(weekStart);
        UserWriteLockUtil.lock(authMapper, actor());
        mapper.materializePersonalWeek(actor(), weekStart, LocalDateTime.now());
        return week(actor(), weekStart);
    }

    @Override
    @Transactional
    public List<WeeklyTaskVO> myYear(int year) {
        if (year < 2000 || year > LocalDate.now().getYear())
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
        LocalDate from = LocalDate.of(year, 1, 1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate lastWeek = LocalDate.of(year, 12, 31)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate currentWeek = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Long studentId = actor();
        UserWriteLockUtil.lock(authMapper, studentId);
        for (LocalDate week = from; !week.isAfter(lastWeek) && !week.isAfter(currentWeek);
             week = week.plusWeeks(1)) {
            mapper.materializePersonalWeek(studentId, week, LocalDateTime.now());
        }
        List<WeeklyTaskVO> tasks = mapper.rangeTasks(studentId, from, LocalDate.of(year, 12, 31));
        tasks.forEach(this::setTaskStatus);
        return tasks;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<WeeklyTaskVO> studentWeek(Long studentId, LocalDate weekStart) {
        requireRelationForWrite(studentId);
        requireMonday(weekStart);
        mapper.materializePersonalWeek(studentId, weekStart, LocalDateTime.now());
        return week(studentId, weekStart);
    }

    private List<WeeklyTaskVO> week(Long studentId, LocalDate weekStart) {
        List<WeeklyTaskVO> tasks = mapper.weekTasks(studentId, weekStart);
        tasks.forEach(this::setTaskStatus);
        return tasks;
    }

    private void setTaskStatus(WeeklyTaskVO task) {
        LocalDate due = task.getScheduledDate() == null
                ? task.getWeekStart().plusDays(6) : task.getScheduledDate();
        task.setStatus(task.getRecordId() != null ? CoachConstant.DONE
                : due.isBefore(LocalDate.now()) ? CoachConstant.MISSED : CoachConstant.UPCOMING);
    }

    @Override
    public List<CoachStudentVO> students(String filter) {
        requireCoach();
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<CoachStudentVO> list = mapper.students(actor(), monday);
        if (filter == null || filter.isBlank()) return list;
        return list.stream().filter(s -> switch (filter) {
            case "UNPLANNED" -> s.getPlanned() == 0;
            case "INACTIVE" -> s.getLastTrainingDate() == null
                    || s.getLastTrainingDate().isBefore(LocalDate.now().minusDays(7));
            default -> throw new BizException(ErrorCode.FIELD_INVALID, "filter");
        }).toList();
    }

    @Override
    public List<TrainingRecordVO> studentRecords(Long studentId, LocalDate from, LocalDate to) {
        requireRelation(studentId);
        if (from == null || to == null || to.isBefore(from) || to.isAfter(from.plusDays(31)))
            throw new BizException(ErrorCode.DATE_FORMAT_INVALID);
        return recordMapper.findAll(studentId, from, to).stream().map(record -> {
            return TrainingRecordVO.from(record);
        }).toList();
    }

    @Override
    public Long linkRecord(Long recordId, Long studentId, Long taskId, LocalDate date, String category, String type) {
        // 训练记录事务已持有学员写锁：同一天、同种训练只分配一个任务，记录仍可独立保存。
        if (taskId == null && mapper.dailyCompletion(studentId, date, type) != null) return null;
        if (taskId == null && date != null) {
            LocalDate weekStart = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            LocalDate currentWeek = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            mapper.materializePersonalWeek(studentId, weekStart, LocalDateTime.now());
            taskId = mapper.nextMatchingTask(studentId, weekStart, date, currentWeek, category, type);
        }
        if (taskId == null) return null;
        WeeklyTaskVO task = mapper.taskForUpdate(taskId);
        if (!matchesRecord(task, studentId, date, category, type))
            throw new BizException(ErrorCode.WEEK_TASK_INVALID);
        if (task.getRecordId() != null) throw new BizException(ErrorCode.WEEK_TASK_COMPLETED);
        // 显式指定任务也不能绕过同日同类限制。
        if (mapper.dailyCompletion(studentId, date, type) != null) return null;
        mapper.insertCompletion(taskId, recordId);
        return taskId;
    }

    private boolean matchesRecord(WeeklyTaskVO task, Long studentId, LocalDate date, String category, String type) {
        return task != null && Objects.equals(task.getStudentId(), studentId)
                && date != null && !date.isBefore(task.getWeekStart()) && !date.isAfter(task.getWeekStart().plusDays(6))
                && Objects.equals(task.getCategory(), category)
                && (task.getType() == null || Objects.equals(task.getType(), type));
    }

    @Override
    public Long reconcileRecord(Long recordId, Long studentId, Long taskId,
                                LocalDate date, String category, String type) {
        WeeklyTaskVO current = mapper.taskByRecord(recordId);
        if (current != null && (taskId == null || Objects.equals(current.getId(), taskId))) {
            if (matchesRecord(current, studentId, date, category, type)) return current.getId();
            if (taskId != null) throw new BizException(ErrorCode.WEEK_TASK_INVALID);
        }
        mapper.deleteCompletionByRecord(recordId);
        return linkRecord(recordId, studentId, taskId, date, category, type);
    }

    @Override
    public void releaseRecord(Long recordId, Long studentId, LocalDate date, String type) {
        WeeklyTaskVO current = mapper.taskByRecord(recordId);
        if (current == null) return;
        mapper.deleteCompletionByRecord(recordId);
        // 只修改完成凭据，不删除其他训练。还有同日同类记录，就延续原完成状态。
        if (mapper.dailyCompletion(studentId, date, type) != null) return;
        Long replacement = mapper.replacementRecord(studentId, date, type, recordId);
        if (replacement != null) mapper.insertCompletion(current.getId(), replacement);
    }
}
