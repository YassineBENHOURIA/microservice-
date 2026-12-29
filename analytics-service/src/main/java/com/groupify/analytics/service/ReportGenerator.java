package com.groupify.analytics.service;

import com.groupify.analytics.domain.ReportDoc;
import com.groupify.analytics.domain.ReportStatus;
import com.groupify.analytics.dto.BalanceReport;
import com.groupify.analytics.dto.CourseEngagement;
import com.groupify.analytics.dto.PromotionSummary;
import com.groupify.analytics.repository.ReportRepository;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** Génération asynchrone des rapports CSV (PENDING -> READY ou FAILED). Bean séparé pour que @Async passe par le proxy. */
@Component
public class ReportGenerator {

    private static final Logger log = LoggerFactory.getLogger(ReportGenerator.class);

    private final ReportRepository reports;
    private final AnalyticsService analytics;

    public ReportGenerator(ReportRepository reports, AnalyticsService analytics) {
        this.reports = reports;
        this.analytics = analytics;
    }

    @Async
    public void generate(long reportId) {
        ReportDoc d = reports.findById(reportId).orElse(null);
        if (d == null) return;
        try {
            d.setCsv(buildCsv(d));
            d.setStatus(ReportStatus.READY);
        } catch (Exception e) {
            log.warn("Échec de génération du rapport {} : {}", reportId, e.getMessage());
            d.setCsv("erreur;" + e.getMessage());
            d.setStatus(ReportStatus.FAILED);
        }
        d.setGeneratedAt(Instant.now());
        reports.save(d);
    }

    private String buildCsv(ReportDoc d) {
        StringBuilder sb = new StringBuilder();
        sb.append("rapport;").append(d.getScope()).append(';').append(d.getScopeId()).append(';').append(d.getPeriod()).append('\n');
        sb.append("indicateur;valeur\n");
        switch (d.getScope()) {
            case COURSE -> {
                long courseId = analytics.resolveCourseId(d.getScopeId());
                BalanceReport b = analytics.balance(courseId);
                CourseEngagement e = analytics.engagement(courseId);
                line(sb, "groupes", b.groups().size());
                line(sb, "ecart_type_gpa", b.gpaStdDev());
                line(sb, "ecart_type_gpa_hasard", b.randomBaselineGpaStdDev());
                line(sb, "couverture_competences_pct", b.skillCoverage());
                line(sb, "diversite_profils", b.diversityIndex());
                line(sb, "etudiants_actifs_7j_pct", e.activeRate());
                line(sb, "contributions_7j", e.contributionsLast7Days());
                line(sb, "livrables_a_temps_pct", e.deliverablesOnTimeRate());
                sb.append("\ngroupe;gpa_moyen;couverture_pct;points;actifs_pct\n");
                for (var g : b.groups()) {
                    var t = e.teams().stream().filter(x -> x.teamId() == g.groupId()).findFirst().orElse(null);
                    sb.append(g.name()).append(';').append(num(g.avgGpa())).append(';').append(num(g.skillCoverage())).append(';')
                      .append(t == null ? 0 : t.points()).append(';').append(t == null ? 0 : num(t.activeRate())).append('\n');
                }
            }
            case CLASS -> {
                BalanceReport b = analytics.buildBalance(0, analytics.groupsOfClass(d.getScopeId()));
                line(sb, "groupes", b.groups().size());
                line(sb, "ecart_type_gpa", b.gpaStdDev());
                line(sb, "ecart_type_gpa_hasard", b.randomBaselineGpaStdDev());
                line(sb, "couverture_competences_pct", b.skillCoverage());
                line(sb, "diversite_profils", b.diversityIndex());
            }
            case PROMOTION -> {
                PromotionSummary s = analytics.promotion(d.getScopeId());
                line(sb, "etudiants", s.students());
                line(sb, "modules", s.courses());
                line(sb, "groupes", s.groups());
                line(sb, "ecart_type_gpa", s.avgGpaStdDev());
                line(sb, "couverture_competences_pct", s.avgSkillCoverage());
                line(sb, "etudiants_actifs_7j_pct", s.activeRate());
                sb.append("\nclasse;groupes;ecart_type_gpa;actifs_pct\n");
                for (var c : s.classes()) {
                    sb.append(c.className()).append(';').append(c.groups()).append(';').append(num(c.gpaStdDev())).append(';')
                      .append(num(c.activeRate())).append('\n');
                }
            }
        }
        return sb.toString();
    }

    private static void line(StringBuilder sb, String k, Object v) {
        sb.append(k).append(';').append(v instanceof Double dd ? num(dd) : String.valueOf(v)).append('\n');
    }

    private static String num(double v) { return String.format(Locale.ROOT, "%.2f", v); }
}
