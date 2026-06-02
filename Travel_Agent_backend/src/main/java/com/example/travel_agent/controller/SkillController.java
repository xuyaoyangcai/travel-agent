package com.example.travel_agent.controller;

import com.example.travel_agent.po.Skill;
import com.example.travel_agent.po.User;
import com.example.travel_agent.dto.SessionSkillRequest;
import com.example.travel_agent.service.SkillService;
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
@RequestMapping("/api/skills")
public class SkillController {
    private final SkillService skillService;
    private final TokenUtil tokenUtil;

    @Autowired
    public SkillController(SkillService skillService, TokenUtil tokenUtil) {
        this.skillService = skillService;
        this.tokenUtil = tokenUtil;
    }

    @GetMapping
    public Response<?> list(@RequestHeader(value = "token", required = false) String token,
                            @RequestParam(defaultValue = "1") int page,
                            @RequestParam(defaultValue = "20") int size) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(skillService.getAccessibleSkills(user.getId(), page, size));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/{id}")
    public Response<?> detail(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable Long id) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(skillService.getSkill(id, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping
    public Response<?> create(@RequestHeader(value = "token", required = false) String token,
                              @RequestBody Skill skill) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            skill.setCreatedBy(user.getId());
            return Response.buildSuccess(skillService.createSkill(skill));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping("/{id}")
    public Response<?> update(@RequestHeader(value = "token", required = false) String token,
                              @PathVariable Long id,
                              @RequestBody Skill skill) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(skillService.updateSkill(id, skill, user.getId()));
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
            skillService.deleteSkill(id, user.getId());
            return Response.buildSuccess("删除成功");
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PostMapping("/attach")
    public Response<?> attach(@RequestHeader(value = "token", required = false) String token,
                              @RequestParam String taskId,
                              @RequestParam Long skillId) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(skillService.attachSkill(taskId, skillId, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @DeleteMapping("/detach")
    public Response<?> detach(@RequestHeader(value = "token", required = false) String token,
                              @RequestParam String taskId,
                              @RequestParam Long skillId) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            skillService.detachSkill(taskId, skillId);
            return Response.buildSuccess("已解除技能关联");
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/session")
    public Response<?> sessionSkills(@RequestHeader(value = "token", required = false) String token,
                                     @RequestParam String sessionId) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(skillService.getSessionSkillIds(sessionId, user.getId()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping("/session")
    public Response<?> saveSessionSkills(@RequestHeader(value = "token", required = false) String token,
                                         @RequestParam String sessionId,
                                         @RequestBody(required = false) SessionSkillRequest request) {
        User user = requireUser(token);
        if (user == null) return unauthorized();
        try {
            return Response.buildSuccess(skillService.saveSessionSkillIds(
                    sessionId,
                    request == null ? null : request.getSkillIds(),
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
