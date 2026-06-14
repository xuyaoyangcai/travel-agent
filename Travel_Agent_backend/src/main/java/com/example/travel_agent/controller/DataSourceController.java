package com.example.travel_agent.controller;

import com.example.travel_agent.po.ExternalSourceConfig;
import com.example.travel_agent.po.User;
import com.example.travel_agent.service.ExternalSourceConfigService;
import com.example.travel_agent.service.crawler.CrawlerScheduler;
import com.example.travel_agent.util.TokenUtil;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/knowledge/sources")
public class DataSourceController {

    private final ExternalSourceConfigService configService;
    private final CrawlerScheduler crawlerScheduler;
    private final TokenUtil tokenUtil;

    @Autowired
    public DataSourceController(ExternalSourceConfigService configService,
                                CrawlerScheduler crawlerScheduler,
                                TokenUtil tokenUtil) {
        this.configService = configService;
        this.crawlerScheduler = crawlerScheduler;
        this.tokenUtil = tokenUtil;
    }

    @GetMapping
    public Response<?> list(@RequestHeader(value = "token", required = false) String token) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        return Response.buildSuccess(configService.listAll());
    }

    @PostMapping
    public Response<?> create(@RequestHeader(value = "token", required = false) String token,
                              @RequestBody ExternalSourceConfig config) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(configService.create(config));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping("/{id}")
    public Response<?> update(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable Long id,
                              @RequestBody ExternalSourceConfig config) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(configService.update(id, config));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @DeleteMapping("/{id}")
    public Response<?> delete(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable Long id) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            configService.delete(id);
            return Response.buildSuccess("已删除");
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping("/{id}/crawl")
    public Response<?> triggerCrawl(@RequestHeader(value = "token", required = false) String token,
                                    @PathVariable Long id) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            int count = crawlerScheduler.trigger(id);
            return Response.buildSuccess("爬取完成，保存 " + count + " 条知识");
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "500");
        }
    }

    private User requireUser(String token) {
        if (token == null || !tokenUtil.verifyToken(token)) return null;
        return tokenUtil.getUser(token);
    }

    private Response<?> unauthorized() {
        return Response.buildFailure("无效的token", "401");
    }
}
