package com.example.travel_agent.controller;

import com.example.travel_agent.dto.SessionKnowledgeRequest;
import com.example.travel_agent.po.User;
import com.example.travel_agent.service.KnowledgeService;
import com.example.travel_agent.util.TokenUtil;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {
    private final KnowledgeService knowledgeService;
    private final TokenUtil tokenUtil;

    @Autowired
    public KnowledgeController(KnowledgeService knowledgeService, TokenUtil tokenUtil) {
        this.knowledgeService = knowledgeService;
        this.tokenUtil = tokenUtil;
    }

    @PostMapping
    public Response<?> create(@RequestHeader(value = "token", required = false) String token,
                              @RequestParam String title,
                              @RequestParam String content,
                              @RequestParam(defaultValue = "综合") String category) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(knowledgeService.createKnowledge(user.getId(), title, content, category));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping("/extract/{sessionId}")
    public Response<?> extract(@RequestHeader(value = "token", required = false) String token,
                               @PathVariable String sessionId) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(knowledgeService.extractFromSession(sessionId, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping
    public Response<?> list(@RequestHeader(value = "token", required = false) String token,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "20") int size,
                            @RequestParam(required = false) String keyword,
                            @RequestParam(required = false) String sourceType) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(knowledgeService.getUserKnowledge(user.getId(), page, size, keyword, sourceType));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/{id:\\d+}")
    public Response<?> detail(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable Long id) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(knowledgeService.getKnowledge(id, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @DeleteMapping("/{id:\\d+}")
    public Response<?> delete(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable Long id) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            knowledgeService.deleteKnowledge(id, user.getId());
            return Response.buildSuccess("删除成功");
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping("/{id:\\d+}/title")
    public Response<?> updateTitle(@RequestHeader(value = "token", required = false) String token,
                                   @PathVariable Long id,
                                   @RequestParam String title) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            knowledgeService.updateTitle(id, title, user.getId());
            return Response.buildSuccess("标题已更新");
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping("/share")
    public Response<?> share(@RequestHeader(value = "token", required = false) String token,
                             @RequestParam Long knowledgeId,
                             @RequestParam String sessionId) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            knowledgeService.shareToSession(knowledgeId, sessionId, user.getId());
            return Response.buildSuccess("知识已共享到会话");
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/session")
    public Response<?> sessionKnowledge(@RequestHeader(value = "token", required = false) String token,
                                        @RequestParam String sessionId) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(knowledgeService.getSessionKnowledgeIds(sessionId, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping("/session")
    public Response<?> saveSessionKnowledge(@RequestHeader(value = "token", required = false) String token,
                                            @RequestParam String sessionId,
                                            @RequestBody(required = false) SessionKnowledgeRequest request) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(knowledgeService.saveSessionKnowledgeIds(
                    sessionId,
                    request == null ? null : request.getKnowledgeIds(),
                    user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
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
