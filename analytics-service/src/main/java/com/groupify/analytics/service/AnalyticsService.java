package com.groupify.analytics.service;

import com.groupify.analytics.domain.ContributionEvent;
import com.groupify.analytics.domain.GroupSnapshot;
import com.groupify.analytics.domain.StudentSnapshot;
import com.groupify.analytics.dto.BalanceReport;
import com.groupify.analytics.dto.BalanceReport.GroupBalance;
import com.groupify.analytics.dto.CourseEngagement;
import com.groupify.analytics.dto.CourseEngagement.TeamEngagement;
import com.groupify.analytics.dto.PromotionSummary;
import com.groupify.analytics.dto.PromotionSummary.ClassSummary;
import com.groupify.analytics.repository.BadgeAwardRepository;
import com.groupify.analytics.repository.ContributionEventRepository;
import com.groupify.analytics.repository.GroupSnapshotRepository;
import com.groupify.analytics.repository.StudentSnapshotRepository;
import com.groupify.analytics.service.BalanceMath.GroupStats;
import com.groupify.analytics.service.BalanceMath.Member;
import com.groupify.analytics.service.BalanceMath.Overall;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Calcule les indicateurs à partir des copies locales (groupes, profils) et des événements de contribution.
 * Aucun appel synchrone vers un autre microservice : le service répond même si les autres sont arrêtés.
 */
@Service
public class AnalyticsService {

    private static final String PUBLISHED = "PUBLISHED";

    private final GroupSnapshotRepository groups;
    private final StudentSnapshotRepository students;
    private final ContributionEventRepository events;
    private final BadgeAwardRepository badges;
    private final int k;
    private final String academicYear;

    public AnalyticsService(GroupSnapshotRepository groups, StudentSnapshotRepository students,
                            ContributionEventRepository events, BadgeAwardRepository badges,
                            @Value("${analytics.clustering.k:4}") int k,
                            @Value("${analytics.academic-year:2026-2027}") String academicYear) {
        this.groups = groups;
        this.students = students;
        this.events = events;
        this.badges = badges;
        this.k = k;
        this.academicYear = academicYear;
    }

    // ------------------------------------------------------------------ sélection des groupes

    private static long projectOf(GroupSnapshot g) { return g.projectId() == null ? 0L : g.projectId(); }

    /** Groupes publiés du dernier projet d'un module. */
    public List<GroupSnapshot> publishedGroups(long courseId) {
        return latestProject(groups.findByCourseIdAndStatus(courseId, PUBLISHED));
    }

    private static List<GroupSnapshot> latestProject(List<GroupSnapshot> all) {
        long latest = all.stream().mapToLong(AnalyticsService::projectOf).max().orElse(0L);
        return all.stream().filter(g -> projectOf(g) == latest)
                .sorted(Comparator.comparing(GroupSnapshot::groupId)).toList();
    }

    /** Un module est désigné par son identifiant numérique ou son code (ex. « AWD »). */
    public long resolveCourseId(String scopeId) {
        try {
            return Long.parseLong(scopeId.trim());
        } catch (NumberFormatException e) {
            return groups.findByStatus(PUBLISHED).stream()
                    .filter(g -> g.courseCode() != null && g.courseCode().equalsIgnoreCase(scopeId.trim()))
                    .map(GroupSnapshot::courseId).filter(Objects::nonNull).findFirst()
                    .orElseThrow(() -> new NotFoundException("Module inconnu : " + scopeId));
        }
    }

    /** Groupes publiés (dernier projet de chaque module) dont au moins un membre appartient à la classe. */
    public List<GroupSnapshot> groupsOfClass(String className) {
        Set<String> ids = students.findByClassId(className).stream().map(StudentSnapshot::studentId).collect(Collectors.toSet());
        if (ids.isEmpty()) throw new NotFoundException("Classe inconnue : " + className);
        return latestProjectPerCourse(groups.findByStatus(PUBLISHED).stream()
                .filter(g -> g.memberIds().stream().anyMatch(ids::contains)).toList());
    }

    private static List<GroupSnapshot> latestProjectPerCourse(List<GroupSnapshot> all) {
        Map<Long, List<GroupSnapshot>> byCourse = all.stream()
                .collect(Collectors.groupingBy(g -> g.courseId() == null ? 0L : g.courseId(), TreeMap::new, Collectors.toList()));
        List<GroupSnapshot> out = new ArrayList<>();
        byCourse.values().forEach(list -> out.addAll(latestProject(list)));
        return out;
    }

    // ------------------------------------------------------------------ équilibre

    public BalanceReport balance(long courseId) {
        List<GroupSnapshot> gs = publishedGroups(courseId);
        if (gs.isEmpty()) throw new NotFoundException("Aucun groupe publié pour ce module");
        return buildBalance(courseId, gs);
    }

    public BalanceReport buildBalance(long courseId, List<GroupSnapshot> gs) {
        Map<String, StudentSnapshot> idx = loadStudents(gs);
        List<List<Member>> lists = membersOf(gs, idx);
        Overall o = BalanceMath.overall(lists, k);
        double random = BalanceMath.randomBaselineStdDev(lists, 7L);
        List<GroupBalance> rows = new ArrayList<>();
        for (int i = 0; i < gs.size(); i++) {
            GroupStats s = BalanceMath.group(lists.get(i), k);
            rows.add(new GroupBalance(gs.get(i).groupId(), gs.get(i).name(), s.avgGpa(), s.skillCoverage(), s.diversity()));
        }
        long projectId = gs.isEmpty() ? 0L : projectOf(gs.get(0));
        return new BalanceReport(courseId, projectId, o.gpaStdDev(), o.skillCoverage(), o.diversityIndex(), random, rows, Instant.now());
    }

    private Map<String, StudentSnapshot> loadStudents(List<GroupSnapshot> gs) {
        Set<String> ids = gs.stream().flatMap(g -> g.memberIds().stream()).collect(Collectors.toSet());
        Map<String, StudentSnapshot> map = new HashMap<>();
        students.findAllById(ids).forEach(s -> map.put(s.studentId(), s));
        return map;
    }

    private static List<List<Member>> membersOf(List<GroupSnapshot> gs, Map<String, StudentSnapshot> idx) {
        List<List<Member>> out = new ArrayList<>();
        for (GroupSnapshot g : gs) {
            List<Member> ms = new ArrayList<>();
            for (String id : g.memberIds()) {
                StudentSnapshot s = idx.get(id);
                if (s != null) ms.add(new Member(s.studentId(), s.gpa(), s.skills(), s.clusterId()));
            }
            out.add(ms);
        }
        return out;
    }

    // ------------------------------------------------------------------ engagement

    public CourseEngagement engagement(long courseId) {
        return buildEngagement(courseId, publishedGroups(courseId), events.findByCourseId(courseId));
    }

    private static boolean isContribution(ContributionEvent e) { return !e.isDeliverable(); }

    public CourseEngagement buildEngagement(long courseId, List<GroupSnapshot> gs, List<ContributionEvent> evs) {
        Instant now = Instant.now();
        Instant sevenDaysAgo = now.minus(7, ChronoUnit.DAYS);
        Map<Long, List<ContributionEvent>> byGroup = evs.stream().filter(e -> e.groupId() != null)
                .collect(Collectors.groupingBy(ContributionEvent::groupId));

        List<TeamEngagement> teams = new ArrayList<>();
        int onTimeGroups = 0;
        for (GroupSnapshot g : gs) {
            List<ContributionEvent> ge = byGroup.getOrDefault(g.groupId(), List.of());
            double points = 0;
            double[] weekly = new double[4];
            for (ContributionEvent e : ge) {
                if (!isContribution(e)) continue;
                points += e.weight();
                long days = Math.max(0, Duration.between(e.occurredAt(), now).toDays());
                int weekIdx = (int) (days / 7);
                if (weekIdx >= 0 && weekIdx < 4) weekly[3 - weekIdx] += e.weight();
            }
            long active = g.memberIds().stream()
                    .filter(m -> ge.stream().anyMatch(e -> isContribution(e) && m.equals(e.studentId()) && e.occurredAt().isAfter(sevenDaysAgo)))
                    .count();
            double activeRate = g.memberIds().isEmpty() ? 0 : BalanceMath.round(active * 100.0 / g.memberIds().size(), 0);
            int badgeCount = g.memberIds().isEmpty() ? 0 : badges.findByStudentIdIn(g.memberIds()).size();
            List<Integer> w = new ArrayList<>();
            for (double v : weekly) w.add((int) Math.round(v));
            teams.add(new TeamEngagement(g.groupId(), g.name(), (int) Math.round(points), badgeCount, activeRate, w));
            if (ge.stream().anyMatch(e -> e.isDeliverable() && e.isOnTime())) onTimeGroups++;
        }
        teams.sort(Comparator.comparingInt(TeamEngagement::points).reversed());

        double activeRate = BalanceMath.round(BalanceMath.mean(teams.stream().map(TeamEngagement::activeRate).toList()), 0);
        int last7 = (int) evs.stream().filter(e -> isContribution(e) && e.occurredAt().isAfter(sevenDaysAgo)).count();
        double onTimeRate = gs.isEmpty() ? 0 : BalanceMath.round(onTimeGroups * 100.0 / gs.size(), 0);
        return new CourseEngagement(courseId, teams, activeRate, last7, onTimeRate);
    }

    // ------------------------------------------------------------------ promotion

    public PromotionSummary promotion(String promotionId) {
        List<StudentSnapshot> promoStudents = students.findByPromotion(promotionId);
        Set<String> promoIds = promoStudents.stream().map(StudentSnapshot::studentId).collect(Collectors.toSet());
        List<GroupSnapshot> gs = latestProjectPerCourse(groups.findByStatus(PUBLISHED).stream()
                .filter(g -> g.memberIds().stream().anyMatch(promoIds::contains)).toList());
        if (promoStudents.isEmpty() && gs.isEmpty()) throw new NotFoundException("Promotion inconnue : " + promotionId);

        Map<Long, List<GroupSnapshot>> byCourse = gs.stream()
                .collect(Collectors.groupingBy(g -> g.courseId() == null ? 0L : g.courseId(), TreeMap::new, Collectors.toList()));
        List<Double> stds = new ArrayList<>();
        List<Double> covs = new ArrayList<>();
        List<Double> actives = new ArrayList<>();
        Map<Long, Double> activeByGroup = new HashMap<>();
        for (Map.Entry<Long, List<GroupSnapshot>> e : byCourse.entrySet()) {
            BalanceReport b = buildBalance(e.getKey(), e.getValue());
            CourseEngagement en = buildEngagement(e.getKey(), e.getValue(), events.findByCourseId(e.getKey()));
            stds.add(b.gpaStdDev());
            covs.add(b.skillCoverage());
            actives.add(en.activeRate());
            en.teams().forEach(t -> activeByGroup.put(t.teamId(), t.activeRate()));
        }

        // classes : chaque groupe est rattaché à la classe majoritaire de ses membres
        Map<String, StudentSnapshot> idx = loadStudents(gs);
        Map<String, List<GroupSnapshot>> byClass = new TreeMap<>();
        for (GroupSnapshot g : gs) byClass.computeIfAbsent(majorityClass(g, idx), c -> new ArrayList<>()).add(g);
        List<ClassSummary> classes = new ArrayList<>();
        for (Map.Entry<String, List<GroupSnapshot>> e : byClass.entrySet()) {
            Overall o = BalanceMath.overall(membersOf(e.getValue(), idx), k);
            double act = BalanceMath.round(BalanceMath.mean(e.getValue().stream()
                    .map(g -> activeByGroup.getOrDefault(g.groupId(), 0.0)).toList()), 0);
            classes.add(new ClassSummary(e.getKey(), e.getValue().size(), o.gpaStdDev(), act));
        }

        return new PromotionSummary(promotionId, "Promotion " + promotionId + " " + academicYear,
                promoStudents.size(), byCourse.size(), gs.size(),
                BalanceMath.round(BalanceMath.mean(stds), 2), BalanceMath.round(BalanceMath.mean(covs), 0),
                BalanceMath.round(BalanceMath.mean(actives), 0), classes);
    }

    private static String majorityClass(GroupSnapshot g, Map<String, StudentSnapshot> idx) {
        Map<String, Long> count = g.memberIds().stream().map(idx::get).filter(Objects::nonNull)
                .map(StudentSnapshot::classId).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(c -> c, LinkedHashMap::new, Collectors.counting()));
        return count.entrySet().stream()
                .max(Map.Entry.<String, Long>comparingByValue().thenComparing(Map.Entry.<String, Long>comparingByKey().reversed()))
                .map(Map.Entry::getKey).orElse("Non classé");
    }
}
