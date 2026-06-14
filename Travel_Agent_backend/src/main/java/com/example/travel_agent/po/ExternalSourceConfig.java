package com.example.travel_agent.po;

import javax.persistence.*;
import java.util.Date;

@Entity
@Table(name = "external_source_configs")
public class ExternalSourceConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "base_url", length = 512)
    private String baseUrl;

    @Lob
    @Column(name = "crawl_rule", columnDefinition = "TEXT")
    private String crawlRule;

    @Column(name = "cron_expression", length = 64)
    private String cronExpression;

    @Column(name = "enabled")
    private Boolean enabled;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "last_crawl_at")
    private Date lastCrawlAt;

    @Column(name = "status", length = 32)
    private String status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getCrawlRule() { return crawlRule; }
    public void setCrawlRule(String crawlRule) { this.crawlRule = crawlRule; }
    public String getCronExpression() { return cronExpression; }
    public void setCronExpression(String cronExpression) { this.cronExpression = cronExpression; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Date getLastCrawlAt() { return lastCrawlAt; }
    public void setLastCrawlAt(Date lastCrawlAt) { this.lastCrawlAt = lastCrawlAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
