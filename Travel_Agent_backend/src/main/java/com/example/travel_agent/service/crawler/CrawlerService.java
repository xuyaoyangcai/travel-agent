package com.example.travel_agent.service.crawler;

import com.example.travel_agent.po.ExternalSourceConfig;

public interface CrawlerService {
    int crawl(ExternalSourceConfig sourceConfig);
}
