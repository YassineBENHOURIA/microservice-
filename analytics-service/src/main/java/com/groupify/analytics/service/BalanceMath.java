package com.groupify.analytics.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Calculs d'équilibre des groupes, sans dépendance Spring.
 * Mêmes définitions que les indicateurs affichés par le front :
 *  - gpaStdDev     : écart-type (population) des GPA moyens des groupes ;
 *  - skillCoverage : % de compétences (sur 5) maîtrisées (niveau >= 4) par au moins un membre ;
 *  - diversity     : profils (clusters) distincts / min(k, taille du groupe).
 */
public final class BalanceMath {

    public static final List<String> SKILLS =
            List.of("PROGRAMMING", "DESIGN", "WRITING", "PROJECT_MANAGEMENT", "PUBLIC_SPEAKING");
    public static final int SKILL_THRESHOLD = 4;

    private BalanceMath() {}

    public record Member(String id, double gpa, Map<String, Integer> skills, Integer clusterId) {}

    /** skillCoverage en pourcentage (0-100, arrondi à l'entier), diversity entre 0 et 1 (2 décimales). */
    public record GroupStats(double avgGpa, double skillCoverage, double diversity) {}

    public record Overall(double gpaStdDev, double skillCoverage, double diversityIndex) {}

    public static double round(double v, int decimals) {
        double p = Math.pow(10, decimals);
        return Math.round(v * p) / p;
    }

    public static double mean(Collection<Double> values) {
        if (values.isEmpty()) return 0;
        double s = 0;
        for (double v : values) s += v;
        return s / values.size();
    }

    /** Écart-type de population. */
    public static double stdDev(Collection<Double> values) {
        if (values.isEmpty()) return 0;
        double avg = mean(values);
        double s = 0;
        for (double v : values) s += (v - avg) * (v - avg);
        return Math.sqrt(s / values.size());
    }

    private static double rawCoverage(List<Member> members) {
        int covered = 0;
        for (String skill : SKILLS) {
            for (Member m : members) {
                if (m.skills().getOrDefault(skill, 0) >= SKILL_THRESHOLD) { covered++; break; }
            }
        }
        return (double) covered / SKILLS.size();
    }

    private static double rawDiversity(List<Member> members, int k) {
        if (members.isEmpty()) return 0;
        Set<Integer> clusters = new HashSet<>();
        for (Member m : members) if (m.clusterId() != null) clusters.add(m.clusterId());
        return (double) clusters.size() / Math.min(k, members.size());
    }

    private static double avgGpa(List<Member> members) {
        if (members.isEmpty()) return 0;
        double s = 0;
        for (Member m : members) s += m.gpa();
        return s / members.size();
    }

    public static GroupStats group(List<Member> members, int k) {
        return new GroupStats(round(avgGpa(members), 1), round(rawCoverage(members) * 100, 0), round(rawDiversity(members, k), 2));
    }

    public static Overall overall(List<List<Member>> groups, int k) {
        List<Double> means = new ArrayList<>();
        List<Double> coverage = new ArrayList<>();
        List<Double> diversity = new ArrayList<>();
        for (List<Member> g : groups) {
            means.add(avgGpa(g));
            coverage.add(rawCoverage(g));
            diversity.add(rawDiversity(g, k));
        }
        return new Overall(round(stdDev(means), 2), round(mean(coverage) * 100, 0), round(mean(diversity), 2));
    }

    /**
     * Écart-type des GPA moyens si les mêmes étudiants avaient été répartis au hasard dans le même nombre de groupes
     * (graine fixe : résultat reproductible). Sert de point de comparaison.
     */
    public static double randomBaselineStdDev(List<List<Member>> groups, long seed) {
        int n = groups.size();
        if (n == 0) return 0;
        List<Member> all = new ArrayList<>();
        for (List<Member> g : groups) all.addAll(g);
        Collections.shuffle(all, new Random(seed));
        List<List<Member>> buckets = new ArrayList<>();
        for (int i = 0; i < n; i++) buckets.add(new ArrayList<>());
        for (int i = 0; i < all.size(); i++) buckets.get(i % n).add(all.get(i));
        List<Double> means = new ArrayList<>();
        for (List<Member> b : buckets) means.add(avgGpa(b));
        return round(stdDev(means), 2);
    }
}
