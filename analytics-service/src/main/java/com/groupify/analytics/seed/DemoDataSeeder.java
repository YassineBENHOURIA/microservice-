package com.groupify.analytics.seed;

import com.groupify.analytics.domain.BadgeAward;
import com.groupify.analytics.domain.ContributionEvent;
import com.groupify.analytics.domain.ContributionType;
import com.groupify.analytics.domain.GroupSnapshot;
import com.groupify.analytics.domain.StudentSnapshot;
import com.groupify.analytics.repository.BadgeAwardRepository;
import com.groupify.analytics.repository.ContributionEventRepository;
import com.groupify.analytics.repository.GroupSnapshotRepository;
import com.groupify.analytics.repository.StudentSnapshotRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Données de démonstration (profil "local", base vide uniquement) : 24 étudiants (student1..student24, comme le front),
 * 6 groupes pour le module 1 (AWD) et 4 pour le module 2 (ML), 4 semaines de contributions, des badges et des livrables.
 * Permet de tester le front avec le vrai service sans attendre les autres microservices.
 */
@Component
@Profile("local")
@ConditionalOnProperty(name = "analytics.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String[] FIRST = {"Sara", "Youssef", "Ines", "Amine", "Mariem", "Hamza", "Yasmine", "Omar", "Rania", "Karim", "Nour", "Aziz",
            "Salma", "Walid", "Lina", "Bilel", "Emna", "Fares", "Hiba", "Iyed", "Jihen", "Khalil", "Maha", "Nidhal"};
    private static final String[] LAST = {"Ben Ali", "Trabelsi", "Gharbi", "Jlassi", "Fezai", "Mansouri", "Bouazizi", "Hammami", "Saidi", "Chebbi",
            "Dridi", "Ferchichi", "Gaaloul", "Haddad", "Ismail", "Jebali", "Kacem", "Louati", "Msakni", "Nasri", "Ouertani", "Rekik", "Sassi", "Tlili"};
    private static final String[] SKILLS = {"PROGRAMMING", "DESIGN", "WRITING", "PROJECT_MANAGEMENT", "PUBLIC_SPEAKING"};
    private static final String[] TEAM_NAMES = {"Alpha", "Bravo", "Cobalt", "Delta", "Echo", "Fusion", "Gamma", "Helix", "Ion", "Jade"};
    private static final String[] BADGES = {"FIRST_STEPS", "TEAM_PLAYER", "REGULAR", "DREAM_TEAM"};

    private final StudentSnapshotRepository students;
    private final GroupSnapshotRepository groups;
    private final ContributionEventRepository events;
    private final BadgeAwardRepository badges;

    public DemoDataSeeder(StudentSnapshotRepository students, GroupSnapshotRepository groups,
                          ContributionEventRepository events, BadgeAwardRepository badges) {
        this.students = students;
        this.groups = groups;
        this.events = events;
        this.badges = badges;
    }

    @Override
    public void run(String... args) {
        if (students.count() > 0) return;
        Random rnd = new Random(42);
        Instant now = Instant.now();

        List<StudentSnapshot> all = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            Map<String, Integer> skills = new java.util.HashMap<>();
            for (String s : SKILLS) skills.put(s, 1 + rnd.nextInt(5));
            double gpa = Math.round((9 + rnd.nextDouble() * 9) * 10) / 10.0;
            all.add(new StudentSnapshot("student" + (i + 1), FIRST[i] + " " + LAST[i], gpa, skills, i % 4,
                    i < 16 ? "4DAS1" : "4DAS2", "4DAS", now));
        }
        students.saveAll(all);

        long gid = 1;
        gid = seedCourse(rnd, now, all, 1L, "AWD", 1L, gid, 6, 5, true);
        seedCourse(rnd, now, all.subList(0, 16), 2L, "ML", 2L, gid, 4, 2, false);
        log.info("Données de démonstration Analytics créées (24 étudiants, 10 groupes)");
    }

    /** Répartition en serpentin par GPA : des groupes équilibrés, comme le ferait le clustering. */
    private long seedCourse(Random rnd, Instant now, List<StudentSnapshot> pool, long courseId, String code, long projectId,
                            long firstGroupId, int nGroups, int lateGroupIdx, boolean withDeliverables) {
        List<StudentSnapshot> sorted = new ArrayList<>(pool);
        sorted.sort(Comparator.comparingDouble(StudentSnapshot::gpa).reversed());
        List<List<String>> members = new ArrayList<>();
        for (int i = 0; i < nGroups; i++) members.add(new ArrayList<>());
        int gi = 0, dir = 1;
        for (StudentSnapshot s : sorted) {
            members.get(gi).add(s.studentId());
            gi += dir;
            if (gi == nGroups) { gi = nGroups - 1; dir = -1; } else if (gi < 0) { gi = 0; dir = 1; }
        }

        ContributionType[] types = {ContributionType.COMMIT, ContributionType.DOCUMENT, ContributionType.MEETING, ContributionType.REVIEW};
        for (int g = 0; g < nGroups; g++) {
            long groupId = firstGroupId + g;
            groups.save(new GroupSnapshot(groupId, courseId, code, projectId, "Équipe " + TEAM_NAMES[(int) ((groupId - 1) % TEAM_NAMES.length)],
                    members.get(g), "PUBLISHED", now));
            int n = 0;
            for (String sid : members.get(g)) {
                // un membre inactif par groupe de temps en temps : de quoi alimenter les alertes et l'activité
                boolean sleepy = (sid.hashCode() + g) % 7 == 0;
                for (int week = 0; week < 4; week++) {
                    int count = sleepy && week == 0 ? 0 : rnd.nextInt(4) + (week == 0 ? 0 : 1);
                    for (int c = 0; c < count; c++) {
                        ContributionType t = types[rnd.nextInt(types.length)];
                        Instant at = now.minus(week * 7L, ChronoUnit.DAYS).minus(rnd.nextInt(6 * 24), ChronoUnit.HOURS).minus(1, ChronoUnit.HOURS);
                        events.save(new ContributionEvent(null, "seed-" + courseId + "-" + groupId + "-" + sid + "-" + week + "-" + c, sid,
                                groupId, courseId, t, t.defaultWeight() + rnd.nextInt(3), Map.of("source", "seed"), at));
                        n++;
                    }
                }
                if (rnd.nextInt(3) == 0) {
                    badges.save(new BadgeAward(null, "seed-badge-" + courseId + "-" + sid, sid, groupId,
                            BADGES[rnd.nextInt(BADGES.length)], now.minus(rnd.nextInt(20), ChronoUnit.DAYS)));
                }
            }
            if (withDeliverables && g != nGroups - 1) {
                boolean onTime = g != lateGroupIdx;
                events.save(new ContributionEvent(null, "seed-deliv-" + groupId, members.get(g).get(0), groupId, courseId,
                        ContributionType.DELIVERABLE_SUBMITTED, ContributionType.DELIVERABLE_SUBMITTED.defaultWeight(),
                        Map.of("onTime", onTime), now.minus(3, ChronoUnit.DAYS)));
            }
        }
        return firstGroupId + nGroups;
    }
}
