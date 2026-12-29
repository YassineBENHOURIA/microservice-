package com.groupify.analytics.service;

import com.groupify.analytics.domain.ReportDoc;
import com.groupify.analytics.domain.ReportStatus;
import com.groupify.analytics.dto.ReportRequest;
import com.groupify.analytics.dto.ReportResponse;
import com.groupify.analytics.repository.ReportRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    private final ReportRepository reports;
    private final SequenceService sequences;
    private final ReportGenerator generator;

    public ReportService(ReportRepository reports, SequenceService sequences, ReportGenerator generator) {
        this.reports = reports;
        this.sequences = sequences;
        this.generator = generator;
    }

    /** Crée le rapport en PENDING et lance la génération asynchrone (réponse 202 côté API). */
    public ReportResponse request(ReportRequest req, String userId) {
        ReportDoc d = new ReportDoc();
        d.setId(sequences.next("reports"));
        d.setScope(req.scope());
        d.setScopeId(req.scopeId().trim());
        d.setPeriod(req.period().trim());
        d.setStatus(ReportStatus.PENDING);
        d.setGeneratedAt(Instant.now());
        d.setRequestedBy(userId);
        reports.save(d);
        generator.generate(d.getId());
        return ReportResponse.of(d);
    }

    /** L'administrateur voit tous les rapports, l'enseignant uniquement les siens. */
    public List<ReportResponse> list(String userId, boolean admin) {
        List<ReportDoc> docs = admin ? reports.findAllByOrderByIdDesc() : reports.findByRequestedByOrderByIdDesc(userId);
        return docs.stream().map(ReportResponse::of).toList();
    }

    public ReportDoc get(long id, String userId, boolean admin) {
        ReportDoc d = reports.findById(id).orElseThrow(() -> new NotFoundException("Rapport introuvable : " + id));
        if (!admin && !userId.equals(d.getRequestedBy())) throw new NotFoundException("Rapport introuvable : " + id);
        return d;
    }
}
