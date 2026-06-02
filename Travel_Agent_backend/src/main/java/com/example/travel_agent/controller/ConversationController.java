package com.example.travel_agent.controller;

import com.example.travel_agent.po.User;
import com.example.travel_agent.service.ConversationService;
import com.example.travel_agent.util.TokenUtil;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/conversations")
public class ConversationController {
    private final ConversationService conversationService;
    private final TokenUtil tokenUtil;

    @Autowired
    public ConversationController(ConversationService conversationService, TokenUtil tokenUtil) {
        this.conversationService = conversationService;
        this.tokenUtil = tokenUtil;
    }

    @GetMapping
    public Response<?> list(@RequestHeader(value = "token", required = false) String token,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "20") int size,
                            @RequestParam(required = false) String keyword) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            Map<String, Object> result = conversationService.getUserConversations(user.getId(), page, size, keyword);
            return Response.buildSuccess(result);
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/{sessionId}")
    public Response<?> detail(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable String sessionId) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(conversationService.getConversationDetail(sessionId, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping("/{sessionId}/rename")
    public Response<?> rename(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable String sessionId,
                              @RequestParam String name) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(conversationService.renameConversation(sessionId, user.getId(), name));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @DeleteMapping("/{sessionId}")
    public Response<?> delete(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable String sessionId) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            conversationService.deleteConversation(sessionId, user.getId());
            return Response.buildSuccess("删除成功");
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
