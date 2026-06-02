package com.example.travel_agent.controller;

import com.example.travel_agent.po.ToolConfig;
import com.example.travel_agent.po.User;
import com.example.travel_agent.service.ToolConfigService;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tools/config")
public class ToolConfigController {
    private final ToolConfigService toolConfigService;
    private final TokenUtil tokenUtil;

    @Autowired
    public ToolConfigController(ToolConfigService toolConfigService, TokenUtil tokenUtil) {
        this.toolConfigService = toolConfigService;
        this.tokenUtil = tokenUtil;
    }

    @GetMapping
    public Response<?> list(@RequestHeader(value = "token", required = false) String token) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(toolConfigService.getAllTools(user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/{toolName}")
    public Response<?> detail(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable String toolName) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(toolConfigService.getToolByToolName(toolName));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping
    public Response<?> create(@RequestHeader(value = "token", required = false) String token,
                              @RequestBody ToolConfig toolConfig) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            toolConfig.setCreatedBy(user.getId());
            return Response.buildSuccess(toolConfigService.createTool(toolConfig));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping("/{id}")
    public Response<?> update(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable Long id,
                              @RequestBody ToolConfig toolConfig) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(toolConfigService.updateTool(id, toolConfig, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping("/{id}/toggle")
    public Response<?> toggle(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable Long id) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(toolConfigService.toggleTool(id, user.getId()));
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
            toolConfigService.deleteTool(id, user.getId());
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
