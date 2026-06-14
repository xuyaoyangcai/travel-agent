package com.example.travel_agent.service.crawler;

import com.example.travel_agent.po.ExternalSourceConfig;
import com.example.travel_agent.repository.ExternalSourceConfigRepository;
import com.example.travel_agent.service.ExternalSourceConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;

@Component
@EnableScheduling
public class CrawlerScheduler {

    private final ExternalSourceConfigRepository configRepository;
    private final ExternalSourceConfigService configService;
    private final CrawlerService crawlerService;

    @Autowired
    public CrawlerScheduler(ExternalSourceConfigRepository configRepository,
                            ExternalSourceConfigService configService,
                            CrawlerService crawlerService) {
        this.configRepository = configRepository;
        this.configService = configService;
        this.crawlerService = crawlerService;
    }

    @Scheduled(fixedDelay = 3600000)
    public void scheduleAll() {
        List<ExternalSourceConfig> enabledConfigs = configRepository.findByEnabledTrue();
        for (ExternalSourceConfig config : enabledConfigs) {
            try {
                configService.updateStatus(config.getId(), "RUNNING", null);
                int count = crawlerService.crawl(config);
                configService.updateStatus(config.getId(), "IDLE", new Date());
                System.out.println("[CrawlerScheduler] 爬取完成: " + config.getName() + " 新增/更新 " + count + " 条");
            } catch (Exception e) {
                configService.updateStatus(config.getId(), "ERROR", null);
                System.err.println("[CrawlerScheduler] 爬取失败: " + config.getName() + " - " + e.getMessage());
            }
        }
    }

    public int trigger(Long configId) {
        ExternalSourceConfig config = configService.getById(configId);
        configService.updateStatus(configId, "RUNNING", null);
        try {
            int count = crawlerService.crawl(config);
            configService.updateStatus(configId, "IDLE", new Date());
            return count;
        } catch (Exception e) {
            configService.updateStatus(configId, "ERROR", null);
            throw new RuntimeException("爬取失败: " + e.getMessage(), e);
        }
    }
}
