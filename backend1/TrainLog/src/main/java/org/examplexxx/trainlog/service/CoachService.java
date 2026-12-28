package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.CoachProgramDTO;
import org.examplexxx.trainlog.dto.CoachTaskDTO;
import org.examplexxx.trainlog.entity.CoachInvitation;
import org.examplexxx.trainlog.entity.CoachRelation;
import org.examplexxx.trainlog.vo.CoachStudentVO;
import org.examplexxx.trainlog.vo.WeeklyTaskVO;
import org.examplexxx.trainlog.vo.TrainingRecordVO;
import org.examplexxx.trainlog.vo.TrainingProgramVO;
import java.time.LocalDate;
import java.util.List;

/** 教练和学员的训练协作。 */
public interface CoachService {
    CoachInvitation invite(String username);
    List<CoachInvitation> invitations();
    CoachRelation accept(Long invitationId);
    void reject(Long invitationId);
    CoachRelation myRelation();
    void end(Long relationId);
    CoachRelation permissions(Long relationId, boolean diet, boolean body);
    Long createProgram(Long studentId, CoachProgramDTO dto);
    void updateProgram(Long studentId, Long programId, CoachProgramDTO dto);
    List<TrainingProgramVO> studentPrograms(Long studentId);
    WeeklyTaskVO addTask(Long studentId, LocalDate weekStart, CoachTaskDTO dto);
    void deleteTask(Long studentId, Long taskId);
    List<WeeklyTaskVO> myWeek(LocalDate weekStart);
    List<WeeklyTaskVO> myYear(int year);
    List<WeeklyTaskVO> studentWeek(Long studentId, LocalDate weekStart);
    List<CoachStudentVO> students(String filter);
    List<TrainingRecordVO> studentRecords(Long studentId, LocalDate from, LocalDate to);
    Long linkRecord(Long recordId, Long studentId, Long taskId, LocalDate date, String category, String type);
    Long reconcileRecord(Long recordId, Long studentId, Long taskId, LocalDate date, String category, String type);
    void releaseRecord(Long recordId, Long studentId, LocalDate date, String type);
}
