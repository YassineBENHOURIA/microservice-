package com.groupify.analytics.domain;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("reports")
public class ReportDoc {
    @Id
    private Long id;
    private ReportScope scope;
    private String scopeId;
    private String period;
    private ReportStatus status;
    private Instant generatedAt;
    private String requestedBy;
    private String csv;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ReportScope getScope() { return scope; }
    public void setScope(ReportScope scope) { this.scope = scope; }
    public String getScopeId() { return scopeId; }
    public void setScopeId(String scopeId) { this.scopeId = scopeId; }
    public String getPeriod() { return period; }
    public void setPeriod(String period) { this.period = period; }
    public ReportStatus getStatus() { return status; }
    public void setStatus(ReportStatus status) { this.status = status; }
    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }
    public String getCsv() { return csv; }
    public void setCsv(String csv) { this.csv = csv; }
}
