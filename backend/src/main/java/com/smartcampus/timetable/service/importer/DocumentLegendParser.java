package com.smartcampus.timetable.service.importer;

import com.smartcampus.common.domain.SubjectType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Parses course-code, official course-name, faculty-name, and counsellor legend blocks
 * typically printed beneath institutional timetables, building dynamic abbreviation,
 * staff-initial, and multi-faculty lab/project mappings.
 */
@Component
public class DocumentLegendParser {

    public record LegendEntry(
            String courseCode,
            String courseName,
            String staffNames,
            boolean labVariant
    ) {
        public LegendEntry(String courseCode, String courseName, String staffNames) {
            this(courseCode, courseName, staffNames, false);
        }
    }

    public record DocumentLegend(
            List<LegendEntry> entries,
            Map<String, LegendEntry> byAbbreviation,
            Map<String, String> staffByInitials,
            List<String> counsellors
    ) {
        public DocumentLegend(
                List<LegendEntry> entries,
                Map<String, LegendEntry> byAbbreviation,
                Map<String, String> staffByInitials
        ) {
            this(entries, byAbbreviation, staffByInitials, List.of());
        }
    }

    private static final Pattern COURSE_CODE_START = Pattern.compile(
            "^([0-9A-Za-z]{2,6}[A-Za-z0-9]{2,6})\\s+(.+)$"
    );
    private static final Pattern STAFF_PREFIX = Pattern.compile(
            "((?:Dr|Mr|Mrs|Ms|Me|Prof)[.,]\\s*[A-Za-z].*)$"
    );
    private static final Pattern COUNSELLOR_ITEM = Pattern.compile(
            "(?im)\\bC[0-9Il]\\s*[:.;]\\s*((?:Dr|Mr|Mrs|Ms|Me|Prof)[.,]\\s*[A-Za-z][A-Za-z .]*?)(?=\\s*(?:[\\[|]|\\bC[0-9Il]\\s*[:.;]|$))"
    );
    private static final Pattern SIGNATURE_LINE_STOP = Pattern.compile(
            "(?i)(time\\s*table\\s*co-?ord|co-?ordinator|iqac|principal|head\\s*,?\\s*dept|dept\\.?\\s*of\\s*cse|hod|dean|signature|scanned\\s+with)"
    );

    public DocumentLegend parse(String legendText) {
        List<LegendEntry> entries = new ArrayList<>();
        Map<String, LegendEntry> byAbbrev = new HashMap<>();
        Map<String, String> staffByInitials = new HashMap<>();
        Set<String> counsellors = new LinkedHashSet<>();

        if (legendText == null || legendText.isBlank()) {
            return new DocumentLegend(entries, byAbbrev, staffByInitials, List.of());
        }

        // First scan full legend text for counsellors column (C1: Mrs. Rashmi N [CT*], C2: Mrs. Mamatha L)
        Matcher cm = COUNSELLOR_ITEM.matcher(legendText);
        while (cm.find()) {
            String cName = cm.group(1)
                    .replaceFirst("(?i)^(dr|mr|mrs|ms|me|prof),", "$1.")
                    .replaceFirst("(?i)^Me\\.", "Mr.")
                    .replaceAll("\\s+", " ")
                    .trim();
            if (!cName.isBlank() && !TimetableTextParser.isPlaceholderFacultyLabel(cName)) {
                counsellors.add(cName);
                registerStaffInitials(cName, staffByInitials);
            }
        }

        String lastCode = null;
        for (String rawLine : legendText.split("\\R")) {
            String line = rawLine.trim();
            if (line.isBlank()) continue;
            String upper = line.toUpperCase(Locale.ROOT);
            if (upper.startsWith("COURSE") || upper.startsWith("TIME TABLE")
                    || upper.startsWith("SCANNED") || upper.startsWith("COUNSELLOR")
                    || upper.startsWith("COUNSELOR")) {
                continue;
            }
            // Stop parsing legend once the signature / footer block starts
            if (SIGNATURE_LINE_STOP.matcher(line).find() || line.contains("}") || line.contains("D!")) {
                break;
            }
            // Strip trailing counsellor column if OCR merged columns onto the same line
            line = line.replaceAll("(?i)\\bC[0-9Il]\\s*[:.;].*$", "").trim();
            // Strip leading bracket/pipe noise
            line = line.replaceFirst("^[\\[\\]|\\\\/]+\\s*", "").trim();
            if (line.isBlank()) continue;

            Matcher codeM = COURSE_CODE_START.matcher(line);
            String code = null;
            String rest = line;
            boolean continuation = false;
            if (codeM.find() && codeM.group(1).matches(".*\\d.*") && looksLikeLegendCourseCode(codeM.group(1))) {
                code = fixCommonOcrCode(codeM.group(1));
                rest = codeM.group(2).trim();
                lastCode = code;
            } else if (lastCode != null && STAFF_PREFIX.matcher(line).find()) {
                code = lastCode;
                continuation = true;
            } else {
                continue;
            }

            String staff = null;
            String courseName = rest;
            Matcher staffM = STAFF_PREFIX.matcher(rest);
            if (staffM.find()) {
                staff = cleanStaffList(staffM.group(1));
                courseName = rest.substring(0, staffM.start()).trim();
            }
            courseName = cleanCourseName(courseName);

            // Never accept a period timing as a course name
            if (TimetableTextParser.looksLikeTimeRange(courseName)) {
                courseName = "";
            }
            if (courseName.isBlank() && (staff == null || staff.isBlank())) {
                continue;
            }

            boolean labVariant = continuation && courseName.toUpperCase(Locale.ROOT).contains("LAB");
            LegendEntry entry = new LegendEntry(code, courseName, staff, labVariant);
            entries.add(entry);

            registerCourseAbbreviations(entry, byAbbrev);
            if (staff != null && !staff.isBlank()) {
                registerStaffInitials(staff, staffByInitials);
            }
        }
        return new DocumentLegend(entries, byAbbrev, staffByInitials, new ArrayList<>(counsellors));
    }

    public LegendEntry resolveCellText(String cellText, DocumentLegend legend) {
        if (cellText == null || cellText.isBlank() || legend == null) return null;
        String clean = cellText.replaceAll("[←→<>€£]+", " ").trim();
        String norm = clean.toUpperCase(Locale.ROOT)
                .replaceAll("\\(.*?\\)", "")
                .replaceAll("[^A-Z0-9]", "");
        if (norm.isBlank()) return null;

        // Normalize common OCR letter/digit swaps
        String normFixed = norm.replace("O0PJ", "OOPJ").replace("0OPJ", "OOPJ").replace("00PJ", "OOPJ");
        // Check unambiguous keyword matches first (handles OCR noise like "←GIT LAB", "€DS LAB", "Community Project")
        if (normFixed.contains("GIT") || normFixed.contains("G1T") || normFixed.contains("6IT")) {
            LegendEntry gitEntry = legend.byAbbreviation().get("GITLAB");
            if (gitEntry == null) gitEntry = legend.byAbbreviation().get("GIT");
            if (gitEntry != null) return gitEntry;
        }
        if (normFixed.contains("OOPJ") && normFixed.contains("LAB")) {
            LegendEntry oopjLab = legend.byAbbreviation().get("OOPJLAB");
            if (oopjLab != null) return oopjLab;
        }
        if (normFixed.contains("DSLAB")) {
            LegendEntry dsLab = legend.byAbbreviation().get("DSLAB");
            if (dsLab != null) return dsLab;
        }
        if (normFixed.contains("COMMUNITYPROJ") || normFixed.contains("COMMENITYPRO")) {
            LegendEntry cp = legend.byAbbreviation().get("COMMUNITYPROJECT");
            if (cp != null) return cp;
        }
        if (legend.byAbbreviation().containsKey(normFixed)) {
            return legend.byAbbreviation().get(normFixed);
        }
        if (legend.byAbbreviation().containsKey(norm)) {
            return legend.byAbbreviation().get(norm);
        }
        // Try matching with/without trailing LAB/TUTORIAL
        String withoutLab = normFixed.replaceAll("(LAB|LABORATORY|TUTORIAL)$", "");
        boolean cellLooksLab = normFixed.contains("LAB");
        if (cellLooksLab && !withoutLab.isBlank()) {
            // Prefer a dedicated lab variant or laboratory legend entry first
            LegendEntry directLab = legend.entries().stream()
                    .filter(e -> e.labVariant() || e.courseName().toUpperCase(Locale.ROOT).contains("LAB")
                            || e.courseName().toUpperCase(Locale.ROOT).contains("PROJECT MANAGEMENT"))
                    .filter(e -> {
                        LegendEntry base = legend.byAbbreviation().get(withoutLab);
                        return (base != null && base.courseCode().equalsIgnoreCase(e.courseCode()))
                                || matchesCourseKeywords(withoutLab, e);
                    })
                    .findFirst().orElse(null);
            if (directLab != null) return directLab;
        }
        if (!withoutLab.isBlank() && legend.byAbbreviation().containsKey(withoutLab)) {
            return legend.byAbbreviation().get(withoutLab);
        }
        // Controlled 1-edit fuzzy match against legend abbreviations (e.g., OOPY -> OOPJ, DDCCO -> DDCO)
        if (normFixed.length() >= 3) {
            LegendEntry best = null;
            int bestDist = 2;
            boolean tie = false;
            for (Map.Entry<String, LegendEntry> e : legend.byAbbreviation().entrySet()) {
                int d = TimetableDatabaseMatcher.levenshtein(normFixed, e.getKey());
                if (d < bestDist) {
                    bestDist = d;
                    best = e.getValue();
                    tie = false;
                } else if (d == bestDist && best != null && !best.courseCode().equals(e.getValue().courseCode())) {
                    tie = true;
                }
            }
            if (best != null && !tie) {
                return best;
            }
        }
        return null;
    }

    /**
     * Classifies a legend subject strictly into the backend SubjectType enum from its code and name.
     * Never guesses LABORATORY purely from a timetable slot span.
     */
    public static SubjectType inferSubjectType(String courseCode, String courseName) {
        String combined = ((courseCode != null ? courseCode : "") + " " + (courseName != null ? courseName : "")).trim();
        String upper = combined.toUpperCase(Locale.ROOT);
        String codeUpper = courseCode != null ? courseCode.trim().toUpperCase(Locale.ROOT) : "";
        if (upper.contains("COMMUNITY PROJECT") || codeUpper.matches(".*BCP\\d+.*")
                || upper.matches(".*\\bPROJECT-BASED\\b.*")) {
            return SubjectType.PROJECT;
        }
        if (upper.matches(".*\\b(LAB|LABORATORY|PRACTICAL)\\b.*") || codeUpper.matches(".*CSL\\d+.*")
                || upper.contains("WITH GIT")) {
            return SubjectType.LABORATORY;
        }
        if (upper.contains("NSS") || upper.contains("NATIONAL SERVICE") || upper.contains("COUNSEL")
                || upper.contains("ACTVITY") || upper.contains("ACTIVITY") || upper.contains("SPORTS")
                || upper.contains("YOGA") || upper.contains("LIBRARY")) {
            return SubjectType.ELECTIVE;
        }
        return SubjectType.THEORY;
    }

    private boolean matchesCourseKeywords(String token, LegendEntry e) {
        String nameUp = e.courseName().toUpperCase(Locale.ROOT);
        if (token.equals("GIT") && nameUp.contains("GIT")) return true;
        if (token.equals("DS") && nameUp.contains("DATA STRUCTURE")) return true;
        if (token.equals("OOPJ") && nameUp.contains("JAVA")) return true;
        return false;
    }

    private void registerCourseAbbreviations(LegendEntry entry, Map<String, LegendEntry> byAbbrev) {
        if (!entry.labVariant()) {
            byAbbrev.putIfAbsent(entry.courseCode().toUpperCase(Locale.ROOT), entry);
        }
        String name = entry.courseName();
        if (name == null || name.isBlank()) return;
        String upper = name.toUpperCase(Locale.ROOT);

        // Parenthesized acronym e.g. "National Service Scheme (NSS)"
        Matcher pm = Pattern.compile("\\(([A-Z0-9]{2,8})\\)").matcher(name);
        if (pm.find()) {
            byAbbrev.putIfAbsent(pm.group(1), entry);
        }

        // Initialism with & without stop words ("and", "of", "with", "for")
        StringBuilder fullInit = new StringBuilder();
        StringBuilder contentInit = new StringBuilder();
        for (String w : name.replaceAll("[^A-Za-z0-9 ]", " ").trim().split("\\s+")) {
            if (w.isBlank()) continue;
            String u = w.toUpperCase(Locale.ROOT);
            fullInit.append(u.charAt(0));
            if (!u.equals("AND") && !u.equals("OF") && !u.equals("WITH") && !u.equals("FOR") && !u.equals("TO")) {
                contentInit.append(u.charAt(0));
            }
        }
        if (fullInit.length() >= 2 && !entry.labVariant()) byAbbrev.putIfAbsent(fullInit.toString(), entry);
        if (contentInit.length() >= 2 && !entry.labVariant()) byAbbrev.putIfAbsent(contentInit.toString(), entry);
        if (contentInit.length() >= 3 && !entry.labVariant()) {
            byAbbrev.putIfAbsent(contentInit.substring(0, 2), entry);
        }
        if (upper.contains("JAVA")) {
            if (entry.labVariant()) {
                byAbbrev.putIfAbsent("OOPJLAB", entry);
            } else {
                byAbbrev.putIfAbsent("OOPJ", entry);
            }
        }
        if (upper.contains("DATA STRUCTURE") && upper.contains("LAB")) {
            byAbbrev.putIfAbsent("DSLAB", entry);
        }
        if (Pattern.compile("\\bGIT\\b").matcher(upper).find()) {
            byAbbrev.putIfAbsent("GIT", entry);
            byAbbrev.putIfAbsent("GITLAB", entry);
        }
        if (upper.contains("COMMUNITY PROJECT")) {
            byAbbrev.putIfAbsent("COMMUNITYPROJECT", entry);
        }
    }

    private void registerStaffInitials(String staff, Map<String, String> map) {
        for (String person : staff.split("\\+")) {
            String cleaned = TimetableDatabaseMatcher.stripHonorific(person);
            if (cleaned.isBlank() || TimetableTextParser.isPlaceholderFacultyLabel(cleaned)) continue;
            StringBuilder initials = new StringBuilder();
            for (String part : cleaned.split("\\s+")) {
                if (!part.isBlank() && Character.isLetter(part.charAt(0))) {
                    initials.append(Character.toUpperCase(part.charAt(0)));
                }
            }
            if (initials.length() >= 2) {
                map.putIfAbsent(initials.toString(), person.trim());
            }
        }
    }

    private boolean looksLikeLegendCourseCode(String token) {
        if (token == null) return false;
        String up = token.toUpperCase(Locale.ROOT);
        // Must contain letters AND digits and not look like a time or number
        return up.matches(".*[A-Z]{2,}.*") && up.matches(".*\\d{2,}.*");
    }

    private String cleanCourseName(String raw) {
        if (raw == null) return "";
        return raw.replaceAll("[|_:=]+", " ")
                .replaceAll("JavaLab", "Java Lab")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String cleanStaffList(String raw) {
        if (raw == null) return null;
        String cleaned = raw.replaceAll("[|\\[\\]]+", " ")
                .replaceAll("\\s*\\+\\s*", " + ")
                .replaceAll("\\s+", " ")
                .trim();
        cleaned = cleaned.replaceAll("\\s+[a-z]{1,2}$", "").trim();
        if (cleaned.isBlank()) return null;
        List<String> valid = new ArrayList<>();
        for (String part : cleaned.split("\\+")) {
            String p = part.trim().replaceFirst("(?i)^Me\\.", "Mr.");
            if (p.isBlank() || p.indexOf('\uFFFD') >= 0 || p.contains("}") || p.contains("{")) continue;
            String body = TimetableDatabaseMatcher.stripHonorific(p);
            if (body.length() < 3 || !body.matches(".*[A-Z].*")) continue;
            valid.add(p);
        }
        return valid.isEmpty() ? null : String.join(" + ", valid);
    }

    private String fixCommonOcrCode(String raw) {
        String up = raw.toUpperCase(Locale.ROOT);
        // Common OCR confusion on leading '1' read as 'I'/'l'/'t' and 'B' read as '8'
        if (up.startsWith("IB") || up.startsWith("LB") || up.startsWith("TB")) {
            return "1B" + up.substring(2);
        }
        if (up.startsWith("18CS") || up.startsWith("18CP") || up.startsWith("18NSS")) {
            return "1B" + up.substring(2);
        }
        if (up.startsWith("I8CS") || up.startsWith("L8CS") || up.startsWith("T8CS")) {
            return "1B" + up.substring(2);
        }
        return up;
    }
}
