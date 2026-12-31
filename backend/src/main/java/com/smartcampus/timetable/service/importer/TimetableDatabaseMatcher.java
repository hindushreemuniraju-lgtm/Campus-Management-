package com.smartcampus.timetable.service.importer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import com.smartcampus.teacher.persistence.entity.TeacherEntity;
import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.PeriodType;
import com.smartcampus.timetable.domain.TimetableAliasType;
import com.smartcampus.timetable.dto.IntelligentImportDtos.MatchedTeacherCandidateDto;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableActivityPolicyEntity;
import com.smartcampus.timetable.persistence.entity.TimetableAliasEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.repository.TimetableAliasJpaRepository;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Maps extracted raw timetable slots against configured PostgreSQL academic records
 * (subjects, individual or "+"-separated co-faculty assignments, classrooms, periods,
 * institutional activity policies, and aliases). Never fabricates or silently guesses matches.
 */
@Service
public class TimetableDatabaseMatcher {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final TimetableAliasJpaRepository aliasRepository;

    public TimetableDatabaseMatcher(TimetableAliasJpaRepository aliasRepository) {
        this.aliasRepository = aliasRepository;
    }

    public void matchEntry(
            TimetableImportEntryEntity entry,
            UUID departmentId,
            List<SubjectEntity> subjects,
            List<FacultyAssignmentEntity> assignments,
            List<ClassroomEntity> classrooms,
            List<PeriodConfigurationEntity> periods,
            Instant now
    ) {
        matchEntry(entry, departmentId, subjects, assignments, classrooms, periods, Map.of(), now);
    }

    public void matchEntry(
            TimetableImportEntryEntity entry,
            UUID departmentId,
            List<SubjectEntity> subjects,
            List<FacultyAssignmentEntity> assignments,
            List<ClassroomEntity> classrooms,
            List<PeriodConfigurationEntity> periods,
            Map<ClassType, TimetableActivityPolicyEntity> activityPolicies,
            Instant now
    ) {
        if (entry.isBreakSlot()) {
            entry.setMatchStatus(ImportMatchStatus.BREAK_IGNORED);
            entry.setConfidenceNote("Break slot detected; excluded from teaching schedule.");
            entry.setUpdatedAt(now);
            return;
        }

        boolean exact = true;
        boolean suggested = false;
        boolean timingMismatch = false;
        StringBuilder notes = new StringBuilder();

        // Infer or preserve activity / class type
        if (entry.getClassType() == null) {
            entry.setClassType(parseClassType(entry.getRawClassTypeText(), entry.getRawSubjectText(), entry.getSpanPeriods()));
        } else if (entry.getClassType() == ClassType.LECTURE || entry.getClassType() == ClassType.LAB) {
            ClassType inferredFromSubject = parseClassType(entry.getRawClassTypeText(), entry.getRawSubjectText(), entry.getSpanPeriods());
            if (inferredFromSubject.isActivity()) {
                entry.setClassType(inferredFromSubject);
            }
        }

        List<PeriodConfigurationEntity> activeTeaching = periods.stream()
                .filter(p -> p.isActive() && p.getPeriodType() == PeriodType.TEACHING)
                .toList();

        // 1. Period matching (number or start/end time) + safe multi-period timing validation
        PeriodConfigurationEntity matchedPeriod = matchPeriod(entry, activeTeaching);
        if (matchedPeriod != null) {
            entry.setPeriodId(matchedPeriod.getId());
            PeriodTimingEvaluation timingEval = evaluatePeriodTiming(
                    matchedPeriod, entry.getStartTime(), entry.getEndTime(), Math.max(1, entry.getSpanPeriods()), activeTeaching);

            if (entry.getStartTime() == null) entry.setStartTime(timingEval.expectedStart());
            if (entry.getEndTime() == null) entry.setEndTime(timingEval.expectedEnd());

            if (entry.isPeriodTimingConfirmed()) {
                entry.setStartTime(timingEval.expectedStart());
                entry.setEndTime(timingEval.expectedEnd());
            } else if (timingEval.multiPeriodSpanIncomplete()) {
                timingMismatch = true;
                suggested = true;
                exact = false;
                notes.append(timingEval.note()).append("; ");
            } else if (timingEval.timingMismatch()) {
                timingMismatch = true;
                suggested = true;
                exact = false;
                notes.append(timingEval.note()).append("; ");
            } else if (timingEval.suggestsMultiPeriodBlock() && entry.getSpanPeriods() <= 1 && timingEval.note() != null) {
                notes.append(timingEval.note()).append("; ");
            }
        } else {
            entry.setPeriodId(null);
            exact = false;
            notes.append("Period not matched; ");
        }

        // 2. Subject matching (never treat a timing string as a subject name)
        String rawSubj = entry.getRawSubjectText();
        if (TimetableTextParser.looksLikeTimeRange(rawSubj)) {
            entry.setSubjectId(null);
            exact = false;
            notes.append("Extracted subject looks like a timing, not a subject name; ");
        } else {
            SubjectMatch subjMatch = matchSubject(rawSubj, departmentId, subjects);
            if (subjMatch.subject() != null) {
                entry.setSubjectId(subjMatch.subject().getId());
                if (!subjMatch.exact()) {
                    suggested = true;
                    exact = false;
                    notes.append(subjMatch.note()).append("; ");
                }
            } else {
                entry.setSubjectId(null);
                exact = false;
                notes.append("Subject unrecognized; ");
            }
        }

        // 3. Multi-faculty matching (split "+" separated tokens individually) + policy-gated activity exemption
        List<String> facultyTokens = TimetableTextParser.splitFacultyTokens(entry.getRawFacultyText());
        boolean policyAllowsNoFaculty = isNoFacultyPermitted(entry.getClassType(), activityPolicies);
        boolean exemptConfirmed = entry.isFacultyExemptConfirmed() && policyAllowsNoFaculty;

        if (facultyTokens.isEmpty()) {
            if (exemptConfirmed) {
                entry.setFacultyAssignmentId(null);
                entry.setAdditionalFacultyAssignmentIdsJson(null);
                notes.append("No faculty (confirmed by policy); ");
            } else {
                entry.setFacultyAssignmentId(null);
                entry.setAdditionalFacultyAssignmentIdsJson(null);
                exact = false;
                if (policyAllowsNoFaculty) {
                    notes.append("Activity without faculty requires explicit admin confirmation; ");
                } else {
                    notes.append("Faculty assignment unresolved; ");
                }
            }
        } else if (facultyTokens.size() == 1) {
            UUID currentAssignId = entry.getFacultyAssignmentId();
            FacultyAssignmentEntity currentAssign = currentAssignId == null ? null
                    : assignments.stream().filter(a -> a.getId().equals(currentAssignId)).findFirst().orElse(null);
            if (currentAssign != null && !isAssignmentCompatible(currentAssign, entry.getSubjectId(), null, null)) {
                entry.setFacultyAssignmentId(null);
                currentAssign = null;
            }
            if (currentAssign == null) {
                FacultyMatch facMatch = matchFacultyToken(facultyTokens.get(0), entry.getSubjectId(), departmentId, assignments);
                if (facMatch.assignment() != null) {
                    entry.setFacultyAssignmentId(facMatch.assignment().getId());
                    if (!facMatch.exact()) {
                        suggested = true;
                        exact = false;
                        notes.append(facMatch.note()).append("; ");
                    }
                } else {
                    exact = false;
                    notes.append("Faculty unresolved (").append(facultyTokens.get(0)).append("); ");
                }
            }
        } else {
            // Multiple "+" separated co-faculty tokens: match EACH individually against the entry's subject, never combined
            Map<UUID, FacultyAssignmentEntity> assignById = new HashMap<>();
            for (FacultyAssignmentEntity fa : assignments) {
                assignById.put(fa.getId(), fa);
            }
            Set<UUID> matchedIds = new LinkedHashSet<>();
            Set<UUID> matchedTeacherIds = new LinkedHashSet<>();
            List<UUID> existingIds = new ArrayList<>();
            if (entry.getFacultyAssignmentId() != null) {
                existingIds.add(entry.getFacultyAssignmentId());
            }
            existingIds.addAll(readUuidList(entry.getAdditionalFacultyAssignmentIdsJson()));
            for (UUID existingId : existingIds) {
                FacultyAssignmentEntity fa = assignById.get(existingId);
                if (fa != null && isAssignmentCompatible(fa, entry.getSubjectId(), null, null)
                        && matchedTeacherIds.add(fa.getTeacher().getId())) {
                    matchedIds.add(fa.getId());
                }
            }
            List<String> unresolvedTokens = new ArrayList<>();
            boolean anySuggestedFac = false;
            for (String token : facultyTokens) {
                FacultyMatch fm = matchFacultyToken(token, entry.getSubjectId(), departmentId, assignments);
                if (fm.assignment() != null) {
                    if (matchedTeacherIds.add(fm.assignment().getTeacher().getId())) {
                        matchedIds.add(fm.assignment().getId());
                    }
                    if (!fm.exact()) {
                        anySuggestedFac = true;
                        notes.append(fm.note()).append("; ");
                    }
                } else if (!alreadyMatchedByAliasOrId(token, matchedIds, deptIdOrNull(departmentId), assignments)) {
                    unresolvedTokens.add(token);
                }
            }
            List<UUID> idList = new ArrayList<>(matchedIds);
            if (!idList.isEmpty()) {
                entry.setFacultyAssignmentId(idList.get(0));
                List<UUID> extras = idList.size() > 1 ? idList.subList(1, idList.size()) : List.of();
                entry.setAdditionalFacultyAssignmentIdsJson(extras.isEmpty() ? null : writeUuidList(extras));
            } else {
                entry.setFacultyAssignmentId(null);
                entry.setAdditionalFacultyAssignmentIdsJson(null);
            }
            if (!unresolvedTokens.isEmpty()) {
                exact = false;
                notes.append("Unresolved co-faculty: ").append(String.join(", ", unresolvedTokens)).append("; ");
            } else if (anySuggestedFac) {
                suggested = true;
                exact = false;
            }
        }

        // 4. Classroom matching
        ClassroomMatch roomMatch = matchClassroom(entry.getRawRoomText(), departmentId, classrooms);
        if (roomMatch.classroom() != null) {
            entry.setClassroomId(roomMatch.classroom().getId());
            if (!roomMatch.exact()) {
                suggested = true;
                exact = false;
                notes.append(roomMatch.note()).append("; ");
            }
        } else {
            entry.setClassroomId(null);
            exact = false;
            notes.append("Classroom unresolved; ");
        }

        boolean facultySatisfied = exemptConfirmed
                || (entry.getFacultyAssignmentId() != null
                    && !notes.toString().contains("Unresolved co-faculty:"));

        if (entry.getDayOfWeek() == null || entry.getPeriodId() == null || entry.getSubjectId() == null
                || !facultySatisfied || entry.getClassroomId() == null) {
            entry.setMatchStatus(entry.getSubjectId() == null ? ImportMatchStatus.UNRECOGNIZED : ImportMatchStatus.MISSING_REQUIRED);
        } else if (timingMismatch) {
            entry.setMatchStatus(ImportMatchStatus.SUGGESTED_MATCH);
        } else if (exact && !suggested) {
            entry.setMatchStatus(ImportMatchStatus.EXACT_MATCH);
            if (notes.isEmpty()) notes.append("Exact database match");
        } else {
            entry.setMatchStatus(ImportMatchStatus.SUGGESTED_MATCH);
        }
        String noteStr = notes.toString().trim();
        entry.setConfidenceNote(noteStr.length() > 250 ? noteStr.substring(0, 250) : noteStr);
        entry.setUpdatedAt(now);
    }

    public record PeriodTimingEvaluation(
            boolean timingMismatch,
            boolean multiPeriodSpanIncomplete,
            boolean suggestsMultiPeriodBlock,
            LocalTime expectedStart,
            LocalTime expectedEnd,
            String note
    ) {}

    /**
     * Evaluates an entry's extracted timing against the configured teaching periods.
     * Crucially prevents a multi-period block (e.g., 09:00-10:50 occupying P1 + P2) from
     * being reported as a single-period mismatch suggesting extending P1 to 10:50.
     */
    public static PeriodTimingEvaluation evaluatePeriodTiming(
            PeriodConfigurationEntity startPeriod,
            LocalTime docStart,
            LocalTime docEnd,
            int spanPeriods,
            List<PeriodConfigurationEntity> orderedTeachingPeriods
    ) {
        int span = Math.max(1, spanPeriods);
        LocalTime expectedStart = startPeriod.getStartTime();
        int idx = -1;
        if (orderedTeachingPeriods != null) {
            for (int i = 0; i < orderedTeachingPeriods.size(); i++) {
                if (orderedTeachingPeriods.get(i).getId().equals(startPeriod.getId())) {
                    idx = i;
                    break;
                }
            }
        }
        long singleMins = java.time.Duration.between(startPeriod.getStartTime(), startPeriod.getEndTime()).toMinutes();
        long docMins = (docStart != null && docEnd != null && docEnd.isAfter(docStart))
                ? java.time.Duration.between(docStart, docEnd).toMinutes()
                : -1;
        boolean docIsMultiPeriodDuration = singleMins > 0 && docMins >= Math.round(singleMins * 1.6);

        // Case 1: Entry declares span > 1, but subsequent periods (e.g. P2) are missing from DB config
        if (span > 1 && (orderedTeachingPeriods == null || idx == -1 || idx + span - 1 >= orderedTeachingPeriods.size())) {
            int lastNeededNum = startPeriod.getPeriodNumber() + span - 1;
            String note = "Multi-period block ("
                    + (docStart != null ? docStart : "?") + "-" + (docEnd != null ? docEnd : "?")
                    + ") occupies " + span + " periods starting at " + startPeriod.getLabel()
                    + " (through P" + lastNeededNum + "); configure subsequent period(s) instead of extending "
                    + startPeriod.getLabel();
            return new PeriodTimingEvaluation(false, true, true, expectedStart, startPeriod.getEndTime(), note);
        }

        // Case 2: Entry has span == 1 but its duration covers multiple periods (e.g. 09:00-10:50 vs 55-min P1)
        if (span == 1 && docIsMultiPeriodDuration) {
            if (orderedTeachingPeriods != null && idx >= 0) {
                for (int endIdx = idx + 1; endIdx < orderedTeachingPeriods.size(); endIdx++) {
                    PeriodConfigurationEntity candidateEnd = orderedTeachingPeriods.get(endIdx);
                    if (candidateEnd.getEndTime().equals(docEnd)) {
                        int inferredSpan = endIdx - idx + 1;
                        if (expectedStart.equals(docStart)) {
                            String note = "Occupies " + inferredSpan + " periods (" + startPeriod.getLabel()
                                    + " to " + candidateEnd.getLabel() + ", " + expectedStart + "-" + docEnd
                                    + "); do not extend " + startPeriod.getLabel();
                            return new PeriodTimingEvaluation(false, false, true, expectedStart, candidateEnd.getEndTime(), note);
                        }
                        break;
                    }
                }
            }
            int approxSpan = (int) Math.max(2, Math.round((double) docMins / singleMins));
            String note = "Multi-period block (" + docStart + "-" + docEnd
                    + ") spans ~" + approxSpan + " periods from " + startPeriod.getLabel()
                    + "; configure subsequent period(s) instead of extending " + startPeriod.getLabel();
            return new PeriodTimingEvaluation(false, true, true, expectedStart, startPeriod.getEndTime(), note);
        }

        // Case 3: Standard single-period comparison or span > 1 where all covered periods exist in DB
        LocalTime expectedEnd = computeSpanEndTime(startPeriod, span, orderedTeachingPeriods);
        boolean startDiffers = docStart != null && !docStart.equals(expectedStart);
        boolean endDiffers = docEnd != null && !docEnd.equals(expectedEnd);
        if (startDiffers || endDiffers) {
            String note = "Period timing mismatch: DB "
                    + expectedStart + "-" + expectedEnd
                    + " vs doc "
                    + (docStart != null ? docStart : "?") + "-" + (docEnd != null ? docEnd : "?");
            return new PeriodTimingEvaluation(true, false, false, expectedStart, expectedEnd, note);
        }
        return new PeriodTimingEvaluation(false, false, false, expectedStart, expectedEnd, null);
    }

    public static LocalTime computeSpanEndTime(
            PeriodConfigurationEntity startPeriod,
            int spanPeriods,
            List<PeriodConfigurationEntity> orderedTeachingPeriods
    ) {
        if (spanPeriods <= 1 || orderedTeachingPeriods == null || orderedTeachingPeriods.isEmpty()) {
            return startPeriod.getEndTime();
        }
        int idx = -1;
        for (int i = 0; i < orderedTeachingPeriods.size(); i++) {
            if (orderedTeachingPeriods.get(i).getId().equals(startPeriod.getId())) {
                idx = i;
                break;
            }
        }
        if (idx == -1) return startPeriod.getEndTime();
        int endIdx = Math.min(orderedTeachingPeriods.size() - 1, idx + spanPeriods - 1);
        return orderedTeachingPeriods.get(endIdx).getEndTime();
    }

    public static boolean isAssignmentCompatible(
            FacultyAssignmentEntity fa,
            UUID expectedSubjectId,
            UUID expectedSectionId,
            UUID expectedAcademicYearId
    ) {
        if (fa == null || !fa.isActive()
                || fa.getTeacher() == null
                || fa.getTeacher().getTeacherStatus() != com.smartcampus.common.domain.TeacherStatus.ACTIVE) {
            return false;
        }
        if (expectedSubjectId != null && !fa.getSubject().getId().equals(expectedSubjectId)) return false;
        if (expectedSectionId != null && !fa.getSection().getId().equals(expectedSectionId)) return false;
        if (expectedAcademicYearId != null && !fa.getAcademicYear().getId().equals(expectedAcademicYearId)) return false;
        return true;
    }

    /**
     * Single source of truth for validating a primary or co-faculty assignment against a timetable
     * entry's complete academic context (subject, section, academic year, effective dates, and active state).
     */
    public static List<String> validateFacultyAssignmentForContext(
            FacultyAssignmentEntity fa,
            UUID expectedSubjectId,
            String expectedSubjectCode,
            UUID expectedSectionId,
            String expectedSectionLabel,
            UUID expectedAcademicYearId,
            String expectedAcademicYearLabel,
            java.time.LocalDate effectiveFrom,
            java.time.LocalDate effectiveTo,
            String slotLabel
    ) {
        List<String> errors = new ArrayList<>();
        String prefix = (slotLabel != null && !slotLabel.isBlank() ? slotLabel + ": " : "");
        if (fa == null) {
            errors.add(prefix + "Referenced faculty assignment does not exist.");
            return errors;
        }
        String facId = fa.getTeacher().getFacultyId().value();
        String facName = (fa.getTeacher().getFirstName() + " " + fa.getTeacher().getLastName()).trim();
        String facDesc = "Faculty assignment " + facId + " (" + facName + ")";

        if (!fa.isActive() || fa.getTeacher().getTeacherStatus() != com.smartcampus.common.domain.TeacherStatus.ACTIVE) {
            errors.add(prefix + facDesc + " or lecturer account is inactive.");
        }
        if (expectedSubjectId != null && !fa.getSubject().getId().equals(expectedSubjectId)) {
            String actualSubj = fa.getSubject().getCode().value();
            String expSubj = expectedSubjectCode != null ? expectedSubjectCode : expectedSubjectId.toString();
            errors.add(prefix + facDesc + " is linked to subject " + actualSubj + " instead of " + expSubj + ".");
        }
        if (expectedSectionId != null && !fa.getSection().getId().equals(expectedSectionId)) {
            String actualSec = fa.getSection().getDepartment().getCode().value()
                    + " Sem " + fa.getSection().getSemester().getSemesterNumber()
                    + " Sec " + fa.getSection().getSectionName();
            String expSec = expectedSectionLabel != null ? expectedSectionLabel : expectedSectionId.toString();
            errors.add(prefix + facDesc + " belongs to section " + actualSec + " instead of " + expSec + ".");
        }
        if (expectedAcademicYearId != null && !fa.getAcademicYear().getId().equals(expectedAcademicYearId)) {
            String actualYr = fa.getAcademicYear().getYearLabel();
            String expYr = expectedAcademicYearLabel != null ? expectedAcademicYearLabel : expectedAcademicYearId.toString();
            errors.add(prefix + facDesc + " belongs to academic year " + actualYr + " instead of " + expYr + ".");
        }
        if (fa.getEffectiveFrom() != null && effectiveTo != null && fa.getEffectiveFrom().isAfter(effectiveTo)) {
            errors.add(prefix + facDesc + " starts on " + fa.getEffectiveFrom()
                    + ", after timetable effective end " + effectiveTo + ".");
        }
        if (fa.getEffectiveTo() != null && effectiveFrom != null && fa.getEffectiveTo().isBefore(effectiveFrom)) {
            errors.add(prefix + facDesc + " ended on " + fa.getEffectiveTo()
                    + ", before timetable effective start " + effectiveFrom + ".");
        }
        return errors;
    }

    public static boolean isNoFacultyPermitted(
            ClassType classType,
            Map<ClassType, TimetableActivityPolicyEntity> activityPolicies
    ) {
        if (classType == null || !classType.isActivity()) {
            return false;
        }
        if (activityPolicies != null && activityPolicies.containsKey(classType)) {
            return activityPolicies.get(classType).isAllowWithoutFaculty();
        }
        return false;
    }

    public boolean tokenMatchesAssignment(
            String token,
            UUID deptId,
            FacultyAssignmentEntity a
    ) {
        if (TimetableTextParser.isPlaceholderFacultyLabel(token)) return false;
        String norm = normalize(stripHonorific(token));
        if (norm.isBlank()) return false;
        if (normalize(a.getTeacher().getFacultyId().value()).equals(norm)) return true;
        String fullName = a.getTeacher().getFirstName() + " " + a.getTeacher().getLastName();
        if (normalize(fullName).equals(norm) || acronymOf(fullName).equals(norm)) return true;
        TimetableAliasEntity alias = lookupAlias(TimetableAliasType.FACULTY, norm, deptId);
        if (alias == null) {
            alias = lookupAlias(TimetableAliasType.FACULTY, normalize(token), deptId);
        }
        return alias != null && (a.getTeacher().getId().equals(alias.getTargetId()) || a.getId().equals(alias.getTargetId()));
    }

    public List<MatchedTeacherCandidateDto> findExistingTeacherCandidates(
            String token,
            UUID deptId,
            UUID subjectId,
            List<TeacherEntity> teachers,
            List<FacultyAssignmentEntity> existingAssignments
    ) {
        if (TimetableTextParser.isPlaceholderFacultyLabel(token) || teachers == null || teachers.isEmpty()) {
            return List.of();
        }
        String cleaned = stripHonorific(token);
        String norm = normalize(cleaned);
        String rawNorm = normalize(token);
        if (norm.isBlank()) return List.of();

        Set<UUID> assignedTeacherIds = new java.util.HashSet<>();
        if (subjectId != null && existingAssignments != null) {
            for (FacultyAssignmentEntity a : existingAssignments) {
                if (a.isActive() && a.getSubject().getId().equals(subjectId)) {
                    assignedTeacherIds.add(a.getTeacher().getId());
                }
            }
        }

        TimetableAliasEntity alias = lookupAlias(TimetableAliasType.FACULTY, norm, deptId);
        if (alias == null && !rawNorm.equals(norm)) {
            alias = lookupAlias(TimetableAliasType.FACULTY, rawNorm, deptId);
        }

        List<MatchedTeacherCandidateDto> exactMatches = new ArrayList<>();
        List<MatchedTeacherCandidateDto> initialMatches = new ArrayList<>();
        List<MatchedTeacherCandidateDto> anagramInitialMatches = new ArrayList<>();
        List<MatchedTeacherCandidateDto> partialMatches = new ArrayList<>();
        String sortedNorm = norm.length() >= 2 && norm.length() <= 5 ? sortedLetters(norm) : "";

        for (TeacherEntity t : teachers) {
            String fidNorm = normalize(t.getFacultyId().value());
            String fullName = t.getFirstName() + " " + t.getLastName();
            String nameNorm = normalize(fullName);
            String acro = acronymOf(fullName);
            boolean assigned = assignedTeacherIds.contains(t.getId());
            String deptCode = t.getDepartment() != null ? t.getDepartment().getCode().value() : "";

            if (fidNorm.equals(norm) || fidNorm.equals(rawNorm)) {
                exactMatches.add(new MatchedTeacherCandidateDto(t.getId(), t.getFacultyId().value(), fullName, deptCode, "EXACT_ID", assigned));
            } else if (alias != null && t.getId().equals(alias.getTargetId())) {
                exactMatches.add(new MatchedTeacherCandidateDto(t.getId(), t.getFacultyId().value(), fullName, deptCode, "ALIAS", assigned));
            } else if (nameNorm.equals(norm)) {
                exactMatches.add(new MatchedTeacherCandidateDto(t.getId(), t.getFacultyId().value(), fullName, deptCode, "EXACT_NAME", assigned));
            } else if (!acro.isBlank() && acro.equals(norm)) {
                initialMatches.add(new MatchedTeacherCandidateDto(t.getId(), t.getFacultyId().value(), fullName, deptCode, "INITIALS", assigned));
            } else if (!sortedNorm.isBlank() && acro.length() == sortedNorm.length() && sortedLetters(acro).equals(sortedNorm)) {
                anagramInitialMatches.add(new MatchedTeacherCandidateDto(t.getId(), t.getFacultyId().value(), fullName, deptCode, "INITIAL_ORDER", assigned));
            } else if (norm.length() >= 3 && (nameNorm.contains(norm) || (t.getFirstName() != null && normalize(t.getFirstName()).equals(norm)))) {
                partialMatches.add(new MatchedTeacherCandidateDto(t.getId(), t.getFacultyId().value(), fullName, deptCode, "POSSIBLE_NAME", assigned));
            }
        }

        if (!exactMatches.isEmpty()) return exactMatches;
        if (initialMatches.size() == 1) {
            MatchedTeacherCandidateDto only = initialMatches.get(0);
            return List.of(new MatchedTeacherCandidateDto(
                    only.teacherId(), only.facultyId(), only.fullName(), only.departmentCode(),
                    "UNIQUE_INITIALS", only.alreadyAssignedToSubject()));
        }
        if (initialMatches.isEmpty() && anagramInitialMatches.size() == 1) {
            MatchedTeacherCandidateDto only = anagramInitialMatches.get(0);
            return List.of(new MatchedTeacherCandidateDto(
                    only.teacherId(), only.facultyId(), only.fullName(), only.departmentCode(),
                    "UNIQUE_INITIAL_ORDER", only.alreadyAssignedToSubject()));
        }
        List<MatchedTeacherCandidateDto> combined = new ArrayList<>(initialMatches);
        combined.addAll(anagramInitialMatches);
        combined.addAll(partialMatches);
        return combined;
    }

    private boolean alreadyMatchedByAliasOrId(
            String token,
            Set<UUID> matchedIds,
            UUID deptId,
            List<FacultyAssignmentEntity> assignments
    ) {
        for (FacultyAssignmentEntity a : assignments) {
            if (matchedIds.contains(a.getId()) && tokenMatchesAssignment(token, deptId, a)) {
                return true;
            }
        }
        return false;
    }

    private UUID deptIdOrNull(UUID id) {
        return id;
    }

    private PeriodConfigurationEntity matchPeriod(TimetableImportEntryEntity entry, List<PeriodConfigurationEntity> periods) {
        if (entry.getPeriodId() != null) {
            PeriodConfigurationEntity byId = periods.stream()
                    .filter(p -> p.getId().equals(entry.getPeriodId())).findFirst().orElse(null);
            if (byId != null) return byId;
        }
        Integer pNum = TimetableTextParser.parsePeriodNumber(entry.getRawPeriodText());
        if (pNum != null) {
            PeriodConfigurationEntity byNum = periods.stream()
                    .filter(p -> p.getPeriodNumber() == pNum && p.isActive())
                    .findFirst().orElse(null);
            if (byNum != null) return byNum;
        }
        if (entry.getStartTime() != null) {
            return periods.stream()
                    .filter(p -> p.isActive() && p.getStartTime().equals(entry.getStartTime()))
                    .findFirst().orElse(null);
        }
        return null;
    }

    private record SubjectMatch(SubjectEntity subject, boolean exact, String note) {}

    private SubjectMatch matchSubject(String raw, UUID deptId, List<SubjectEntity> subjects) {
        if (raw == null || raw.isBlank()) return new SubjectMatch(null, false, "Missing subject");
        String norm = normalize(raw);

        for (SubjectEntity s : subjects) {
            if (normalize(s.getCode().value()).equals(norm)) {
                return new SubjectMatch(s, true, "Exact subject code");
            }
        }
        TimetableAliasEntity alias = lookupAlias(TimetableAliasType.SUBJECT, norm, deptId);
        if (alias != null) {
            for (SubjectEntity s : subjects) {
                if (s.getId().equals(alias.getTargetId())) {
                    return new SubjectMatch(s, true, "Configured alias match");
                }
            }
        }
        for (SubjectEntity s : subjects) {
            if (normalize(s.getName()).equals(norm)) {
                return new SubjectMatch(s, false, "Suggested by subject name");
            }
        }
        if (looksLikeSubjectCode(raw)) {
            return new SubjectMatch(null, false, "Subject code not registered in database");
        }
        SubjectEntity best = null;
        boolean tie = false;
        for (SubjectEntity s : subjects) {
            String nameNorm = normalize(s.getName());
            if (nameNorm.contains(norm) || acronymOf(s.getName()).equals(norm)) {
                if (best != null) tie = true;
                best = s;
            }
        }
        if (best != null && !tie) {
            return new SubjectMatch(best, false, "Suggested subject match (" + best.getCode() + ")");
        }
        return new SubjectMatch(null, false, "Ambiguous or unrecognized subject");
    }

    private boolean looksLikeSubjectCode(String raw) {
        if (raw == null) return false;
        String compact = raw.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
        return compact.matches(".*\\d.*") && compact.matches("[A-Z0-9-]{3,16}");
    }

    private record FacultyMatch(FacultyAssignmentEntity assignment, boolean exact, String note) {}

    public FacultyMatch matchFacultyToken(
            String token,
            UUID subjectId,
            UUID deptId,
            List<FacultyAssignmentEntity> assignments
    ) {
        List<FacultyAssignmentEntity> candidates = subjectId == null
                ? assignments
                : assignments.stream().filter(a -> a.getSubject().getId().equals(subjectId)).toList();

        if (TimetableTextParser.isPlaceholderFacultyLabel(token)) {
            return new FacultyMatch(null, false, "Missing faculty");
        }
        String norm = normalize(stripHonorific(token));
        String rawNorm = normalize(token);

        for (FacultyAssignmentEntity a : candidates) {
            if (normalize(a.getTeacher().getFacultyId().value()).equals(norm)
                    || normalize(a.getTeacher().getFacultyId().value()).equals(rawNorm)) {
                return new FacultyMatch(a, true, "Exact faculty ID");
            }
        }
        TimetableAliasEntity alias = lookupAlias(TimetableAliasType.FACULTY, norm, deptId);
        if (alias == null && !rawNorm.equals(norm)) {
            alias = lookupAlias(TimetableAliasType.FACULTY, rawNorm, deptId);
        }
        if (alias != null) {
            for (FacultyAssignmentEntity a : candidates) {
                if (a.getTeacher().getId().equals(alias.getTargetId()) || a.getId().equals(alias.getTargetId())) {
                    return new FacultyMatch(a, true, "Configured faculty alias");
                }
            }
        }
        for (FacultyAssignmentEntity a : candidates) {
            String fullName = a.getTeacher().getFirstName() + " " + a.getTeacher().getLastName();
            if (normalize(fullName).equals(norm)) {
                return new FacultyMatch(a, false, "Suggested faculty match (" + fullName + ")");
            }
        }
        // Only match by initials when unique within candidate assignments (never guess on ties)
        FacultyAssignmentEntity uniqueInitialMatch = null;
        boolean initialTie = false;
        for (FacultyAssignmentEntity a : candidates) {
            String fullName = a.getTeacher().getFirstName() + " " + a.getTeacher().getLastName();
            if (acronymOf(fullName).equals(norm)) {
                if (uniqueInitialMatch != null) initialTie = true;
                uniqueInitialMatch = a;
            }
        }
        if (uniqueInitialMatch != null && !initialTie) {
            String fn = uniqueInitialMatch.getTeacher().getFirstName() + " " + uniqueInitialMatch.getTeacher().getLastName();
            return new FacultyMatch(uniqueInitialMatch, false, "Suggested faculty match by initials (" + fn + ")");
        }
        return new FacultyMatch(null, false, "Faculty not matched");
    }

    private record ClassroomMatch(ClassroomEntity classroom, boolean exact, String note) {}

    private ClassroomMatch matchClassroom(String raw, UUID deptId, List<ClassroomEntity> classrooms) {
        if (raw == null || raw.isBlank()) return new ClassroomMatch(null, false, "Missing classroom");
        String norm = normalize(raw);

        for (ClassroomEntity c : classrooms) {
            if (normalize(c.getRoomCode()).equals(norm)) {
                return new ClassroomMatch(c, true, "Exact room code");
            }
        }
        TimetableAliasEntity alias = lookupAlias(TimetableAliasType.CLASSROOM, norm, deptId);
        if (alias != null) {
            for (ClassroomEntity c : classrooms) {
                if (c.getId().equals(alias.getTargetId())) {
                    return new ClassroomMatch(c, true, "Configured room alias");
                }
            }
        }
        for (ClassroomEntity c : classrooms) {
            if (normalize(c.getRoomName()).contains(norm)) {
                return new ClassroomMatch(c, false, "Suggested classroom (" + c.getRoomCode() + ")");
            }
        }
        return new ClassroomMatch(null, false, "Classroom not matched");
    }

    private TimetableAliasEntity lookupAlias(TimetableAliasType type, String norm, UUID deptId) {
        if (deptId != null) {
            var scoped = aliasRepository.findByAliasTypeAndNormalizedAliasAndDepartmentIdAndActiveTrue(type, norm, deptId);
            if (scoped.isPresent()) return scoped.get();
        }
        return aliasRepository.findByAliasTypeAndNormalizedAliasAndDepartmentIdIsNullAndActiveTrue(type, norm).orElse(null);
    }

    public static String stripHonorific(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceFirst("(?i)^(?:dr|mr|mrs|ms|prof)\\.?\\s+", "").trim();
    }

    public static String normalize(String raw) {
        if (raw == null) return "";
        return raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    public static String sortedLetters(String raw) {
        if (raw == null || raw.isBlank()) return "";
        char[] chars = normalize(raw).toCharArray();
        java.util.Arrays.sort(chars);
        return new String(chars);
    }

    public static String acronymOf(String phrase) {
        if (phrase == null || phrase.isBlank()) return "";
        StringBuilder sb = new StringBuilder();
        for (String w : phrase.trim().split("\\s+")) {
            if (!w.isBlank() && Character.isLetterOrDigit(w.charAt(0))) {
                sb.append(Character.toUpperCase(w.charAt(0)));
            }
        }
        return sb.toString();
    }

    public static ClassType parseClassType(String rawClassType, String rawSubjectText, int span) {
        String combined = ((rawClassType != null ? rawClassType : "") + " " + (rawSubjectText != null ? rawSubjectText : "")).trim();
        String name = TimetableTextParser.inferClassTypeName(combined, span);
        return ClassType.valueOf(name);
    }

    public static List<UUID> readUuidList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            List<String> raw = MAPPER.readValue(json, MAPPER.getTypeFactory().constructCollectionType(List.class, String.class));
            List<UUID> out = new ArrayList<>();
            for (String s : raw) {
                try {
                    out.add(UUID.fromString(s));
                } catch (Exception ignored) {
                    // ignore invalid UUID
                }
            }
            return out;
        } catch (Exception ex) {
            return List.of();
        }
    }

    public static String writeUuidList(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return null;
        try {
            return MAPPER.writeValueAsString(ids.stream().map(UUID::toString).toList());
        } catch (Exception ex) {
            return null;
        }
    }

    public static int levenshtein(String a, String b) {
        int[] dp = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) dp[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int prev = dp[0];
            dp[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int temp = dp[j];
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                dp[j] = Math.min(Math.min(dp[j] + 1, dp[j - 1] + 1), prev + cost);
                prev = temp;
            }
        }
        return dp[b.length()];
    }
}
