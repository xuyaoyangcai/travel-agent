package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.ExternalSourceConfig;
import com.example.travel_agent.repository.ExternalSourceConfigRepository;
import com.example.travel_agent.service.ExternalSourceConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

@Service
public class ExternalSourceConfigServiceImpl implements ExternalSourceConfigService {

    private final ExternalSourceConfigRepository repository;

    @Autowired
    public ExternalSourceConfigServiceImpl(ExternalSourceConfigRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<ExternalSourceConfig> listAll() {
        return repository.findAll();
    }

    @Override
    public ExternalSourceConfig getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("数据源不存在"));
    }

    @Override
    @Transactional
    public ExternalSourceConfig create(ExternalSourceConfig config) {
        if (config.getEnabled() == null) config.setEnabled(true);
        if (config.getStatus() == null) config.setStatus("IDLE");
        return repository.save(config);
    }

    @Override
    @Transactional
    public ExternalSourceConfig update(Long id, ExternalSourceConfig updated) {
        ExternalSourceConfig existing = getById(id);
        if (updated.getName() != null) existing.setName(updated.getName());
        if (updated.getBaseUrl() != null) existing.setBaseUrl(updated.getBaseUrl());
        if (updated.getCrawlRule() != null) existing.setCrawlRule(updated.getCrawlRule());
        if (updated.getCronExpression() != null) existing.setCronExpression(updated.getCronExpression());
        if (updated.getEnabled() != null) existing.setEnabled(updated.getEnabled());
        return repository.save(existing);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) throw new RuntimeException("数据源不存在");
        repository.deleteById(id);
    }

    @Override
    @Transactional
    public void updateStatus(Long id, String status, Date lastCrawlAt) {
        ExternalSourceConfig config = getById(id);
        config.setStatus(status);
        if (lastCrawlAt != null) config.setLastCrawlAt(lastCrawlAt);
        repository.save(config);
    }
}
