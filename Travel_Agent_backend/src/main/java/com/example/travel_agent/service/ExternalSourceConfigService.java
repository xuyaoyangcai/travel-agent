package com.example.travel_agent.service;

import com.example.travel_agent.po.ExternalSourceConfig;
import java.util.List;

public interface ExternalSourceConfigService {
    List<ExternalSourceConfig> listAll();
    ExternalSourceConfig getById(Long id);
    ExternalSourceConfig create(ExternalSourceConfig config);
    ExternalSourceConfig update(Long id, ExternalSourceConfig config);
    void delete(Long id);
    void updateStatus(Long id, String status, java.util.Date lastCrawlAt);
}
