package com.groupify.analytics.web;

import com.groupify.analytics.domain.ReportDoc;
import com.groupify.analytics.domain.ReportStatus;
import com.groupify.analytics.dto.BalanceReport;
import com.groupify.analytics.dto.ContributionRequest;
import com.groupify.analytics.dto.CourseEngagement;
import com.groupify.analytics.dto.PromotionSummary;
import com.groupify.analytics.dto.ReportRequest;
import com.groupify.analytics.dto.ReportResponse;
import com.groupify.analytics.service.AnalyticsService;
import com.groupify.analytics.service.ConflictException;
import com.groupify.analytics.service.ContributionService;
import com.groupify.analytics.service.ReportService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API REST du Analytics Service. Préfixe /api/analytics, exposé uniquement via l'API Gateway. */
@RestController
@RequestMapping("/api/analytics")
@Tag(name = "Analytics", description = "Équilibre des groupes, engagement, synthèse de promotion, rapports et contributions")
public class AnalyticsController {

    private final AnalyticsService analytics;
    private final ReportService reports;
    private final ContributionService contributions;

    public AnalyticsController(AnalyticsService analytics, ReportService reports, ContributionService contributions) {
        this.analytics = analytics;
        this.reports = reports;
        this.contributions = contributions;
    }

    private static boolean isAdmin(Authentication a) {
        return a.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals("ROLE_ADMIN"));
    }

    /** 200, 401, 403, 404 (aucun groupe publié pour ce module). */
    @GetMapping("/courses/{courseId}/balance")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public BalanceReport balance(@PathVariable long courseId) {
        return analytics.balance(courseId);
    }

    /** 200, 401, 403. */
    @GetMapping("/courses/{courseId}/engagement")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public CourseEngagement engagement(@PathVariable long courseId) {
        return analytics.engagement(courseId);
    }

    /** 200, 401, 403, 404. */
    @GetMapping("/promotions/{promotionId}/summary")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public PromotionSummary promotion(@PathVariable String promotionId) {
        return analytics.promotion(promotionId);
    }

    /** 200, 401, 403. */
    @GetMapping("/reports")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public List<ReportResponse> reports(@Parameter(hidden = true) Authentication auth) {
        return reports.list(auth.getName(), isAdmin(auth));
    }

    /** 202 (génération asynchrone : PENDING puis READY), 400, 401, 403. */
    @PostMapping("/reports")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ResponseEntity<ReportResponse> generate(@Valid @RequestBody ReportRequest req, @Parameter(hidden = true) Authentication auth) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(reports.request(req, auth.getName()));
    }

    /** 200 (CSV), 401, 403, 404, 409 (rapport pas encore prêt). */
    @GetMapping("/reports/{id}/download")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ResponseEntity<byte[]> download(@PathVariable long id, @Parameter(hidden = true) Authentication auth) {
        ReportDoc d = reports.get(id, auth.getName(), isAdmin(auth));
        if (d.getStatus() != ReportStatus.READY) throw new ConflictException("Rapport pas encore prêt (statut " + d.getStatus() + ")");
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("rapport_" + d.getId() + "_" + d.getScopeId() + ".csv").build().toString())
                .body(d.getCsv().getBytes(StandardCharsets.UTF_8));
    }

    /** Enregistrement d'une contribution (en plus de la voie RabbitMQ). 201, 400, 401, 403, 409 (eventId déjà vu). */
    @PostMapping("/contributions")
    @PreAuthorize("hasAnyRole('TEACHER','ADMIN')")
    public ResponseEntity<Map<String, String>> contribution(@Valid @RequestBody ContributionRequest req) {
        contributions.record(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("eventId", req.eventId()));
    }
}
