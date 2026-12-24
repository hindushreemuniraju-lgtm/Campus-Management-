package com.smartcampus.timetable.service.importer;

import com.smartcampus.timetable.domain.ClassType;
import com.smartcampus.timetable.domain.ImportMatchStatus;
import com.smartcampus.timetable.domain.TimetableAliasType;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import com.smartcampus.timetable.persistence.entity.PeriodConfigurationEntity;
import com.smartcampus.timetable.persistence.entity.TimetableAliasEntity;
import com.smartcampus.timetable.persistence.entity.TimetableImportEntryEntity;
import com.smartcampus.timetable.persistence.repository.TimetableAliasJpaRepository;
import com.smartcampus.subject.persistence.entity.SubjectEntity;
import com.smartcampus.teacher.persistence.entity.FacultyAssignmentEntity;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Maps extracted raw timetable slots against configured PostgreSQL academic records
 * (subjects, faculty assignments, classrooms, periods, and institution aliases).
 * Never silently assigns uncertain/ambiguous matches.
 */
@Service
public class TimetableDatabaseMatcher {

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
        if (entry.isBreakSlot()) {
            entry.setMatchStatus(ImportMatchStatus.BREAK_IGNORED);
            entry.setConfidenceNote("Break slot detected; excluded from teaching schedule.");
            entry.setUpdatedAt(now);
            return;
        }

        boolean exact = true;
        boolean suggested = false;
        StringBuilder notes = new StringBuilder();

        // 1. Period matching (number or start/end time)
        PeriodConfigurationEntity matchedPeriod = matchPeriod(entry, periods);
        if (matchedPeriod != null) {
            entry.setPeriodId(matchedPeriod.getId());
            if (entry.getStartTime() == null) entry.setStartTime(matchedPeriod.getStartTime());
            if (entry.getEndTime() == null) entry.setEndTime(matchedPeriod.getEndTime());
        } else {
            exact = false;
            notes.append("Period not matched; ");
        }

        // 2. Subject matching: exact code -> alias -> normalized name/similarity
        SubjectMatch subjMatch = matchSubject(entry.getRawSubjectText(), departmentId, subjects);
        if (subjMatch.subject() != null) {
            entry.setSubjectId(subjMatch.subject().getId());
            if (!subjMatch.exact()) {
                suggested = true;
                exact = false;
                notes.append(subjMatch.note()).append("; ");
            }
        } else {
            exact = false;
            notes.append("Subject unrecognized; ");
        }

        // 3. Faculty assignment matching (requires matched subject or explicit faculty ID/alias)
        FacultyMatch facMatch = matchFaculty(entry.getRawFacultyText(), entry.getSubjectId(), departmentId, assignments);
        if (facMatch.assignment() != null) {
            entry.setFacultyAssignmentId(facMatch.assignment().getId());
            if (!facMatch.exact()) {
                suggested = true;
                exact = false;
                notes.append(facMatch.note()).append("; ");
            }
        } else {
            exact = false;
            notes.append("Faculty assignment unresolved; ");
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
            exact = false;
            notes.append("Classroom unresolved; ");
        }

        if (entry.getClassType() == null) {
            entry.setClassType(parseClassType(entry.getRawClassTypeText()));
        }

        if (entry.getDayOfWeek() == null || entry.getPeriodId() == null || entry.getSubjectId() == null
                || entry.getFacultyAssignmentId() == null || entry.getClassroomId() == null) {
            entry.setMatchStatus(entry.getSubjectId() == null ? ImportMatchStatus.UNRECOGNIZED : ImportMatchStatus.MISSING_REQUIRED);
        } else if (exact && !suggested) {
            entry.setMatchStatus(ImportMatchStatus.EXACT_MATCH);
            notes.append("Exact database match");
        } else {
            entry.setMatchStatus(ImportMatchStatus.SUGGESTED_MATCH);
        }
        entry.setConfidenceNote(notes.toString().trim());
        entry.setUpdatedAt(now);
    }

    private PeriodConfigurationEntity matchPeriod(TimetableImportEntryEntity entry, List<PeriodConfigurationEntity> periods) {
        if (entry.getPeriodId() != null) {
            return periods.stream().filter(p -> p.getId().equals(entry.getPeriodId())).findFirst().orElse(null);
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

        // Exact subject code
        for (SubjectEntity s : subjects) {
            if (normalize(s.getCode().value()).equals(norm)) {
                return new SubjectMatch(s, true, "Exact subject code");
            }
        }
        // Configured alias
        TimetableAliasEntity alias = lookupAlias(TimetableAliasType.SUBJECT, norm, deptId);
        if (alias != null) {
            for (SubjectEntity s : subjects) {
                if (s.getId().equals(alias.getTargetId())) {
                    return new SubjectMatch(s, true, "Configured alias match");
                }
            }
        }
        // Exact normalized name
        for (SubjectEntity s : subjects) {
            if (normalize(s.getName()).equals(norm)) {
                return new SubjectMatch(s, false, "Suggested by subject name");
            }
        }
        // Controlled similarity / acronym match (only if unique best match)
        SubjectEntity best = null;
        int bestDist = Integer.MAX_VALUE;
        boolean tie = false;
        for (SubjectEntity s : subjects) {
            String codeNorm = normalize(s.getCode().value());
            String nameNorm = normalize(s.getName());
            if (nameNorm.contains(norm) || acronymOf(s.getName()).equals(norm)) {
                if (best != null) {
                    tie = true;
                }
                best = s;
                bestDist = 0;
                continue;
            }
            int d = levenshtein(norm, codeNorm);
            if (d <= 2 && d < bestDist) {
                bestDist = d;
                best = s;
                tie = false;
            } else if (d == bestDist && d <= 2) {
                tie = true;
            }
        }
        if (best != null && !tie) {
            return new SubjectMatch(best, false, "Suggested subject match (" + best.getCode() + ")");
        }
        return new SubjectMatch(null, false, "Ambiguous or unrecognized subject");
    }

    private record FacultyMatch(FacultyAssignmentEntity assignment, boolean exact, String note) {}

    private FacultyMatch matchFaculty(
            String raw,
            UUID subjectId,
            UUID deptId,
            List<FacultyAssignmentEntity> assignments
    ) {
        List<FacultyAssignmentEntity> candidates = subjectId == null
                ? assignments
                : assignments.stream().filter(a -> a.getSubject().getId().equals(subjectId)).toList();

        if (raw == null || raw.isBlank()) {
            return new FacultyMatch(null, false, "Missing faculty");
        }
        String norm = normalize(raw);

        for (FacultyAssignmentEntity a : candidates) {
            if (normalize(a.getTeacher().getFacultyId().value()).equals(norm)) {
                return new FacultyMatch(a, true, "Exact faculty ID");
            }
        }
        TimetableAliasEntity alias = lookupAlias(TimetableAliasType.FACULTY, norm, deptId);
        if (alias != null) {
            for (FacultyAssignmentEntity a : candidates) {
                if (a.getTeacher().getId().equals(alias.getTargetId()) || a.getId().equals(alias.getTargetId())) {
                    return new FacultyMatch(a, true, "Configured faculty alias");
                }
            }
        }
        for (FacultyAssignmentEntity a : candidates) {
            String fullName = a.getTeacher().getFirstName() + " " + a.getTeacher().getLastName();
            if (normalize(fullName).equals(norm)
                    || acronymOf(fullName).equals(norm)) {
                return new FacultyMatch(a, false, "Suggested faculty match (" + fullName + ")");
            }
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

    public static String normalize(String raw) {
        if (raw == null) return "";
        return raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private static String acronymOf(String phrase) {
        if (phrase == null || phrase.isBlank()) return "";
        StringBuilder sb = new StringBuilder();
        for (String w : phrase.trim().split("\\s+")) {
            if (!w.isBlank() && Character.isLetterOrDigit(w.charAt(0))) {
                sb.append(Character.toUpperCase(w.charAt(0)));
            }
        }
        return sb.toString();
    }

    private static ClassType parseClassType(String raw) {
        if (raw == null) return ClassType.LECTURE;
        String u = raw.trim().toUpperCase(Locale.ROOT);
        if (u.contains("LAB")) return ClassType.LAB;
        if (u.contains("TUT")) return ClassType.TUTORIAL;
        return ClassType.LECTURE;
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
