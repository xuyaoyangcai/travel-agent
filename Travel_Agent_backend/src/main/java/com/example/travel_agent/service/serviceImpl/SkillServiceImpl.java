package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.po.PlanSkill;
import com.example.travel_agent.po.PlanTask;
import com.example.travel_agent.po.Skill;
import com.example.travel_agent.po.ConversationSkill;
import com.example.travel_agent.po.User;
import com.example.travel_agent.repository.ConversationSkillRepository;
import com.example.travel_agent.repository.PlanSkillRepository;
import com.example.travel_agent.repository.PlanTaskRepository;
import com.example.travel_agent.repository.SkillRepository;
import com.example.travel_agent.repository.UserRepository;
import com.example.travel_agent.service.SkillService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SkillServiceImpl implements SkillService {

    private final SkillRepository skillRepository;
    private final PlanSkillRepository planSkillRepository;
    private final PlanTaskRepository planTaskRepository;
    private final ConversationSkillRepository conversationSkillRepository;
    private final UserRepository userRepository;

    @Autowired
    public SkillServiceImpl(SkillRepository skillRepository,
                            PlanSkillRepository planSkillRepository,
                            PlanTaskRepository planTaskRepository,
                            ConversationSkillRepository conversationSkillRepository,
                            UserRepository userRepository) {
        this.skillRepository = skillRepository;
        this.planSkillRepository = planSkillRepository;
        this.planTaskRepository = planTaskRepository;
        this.conversationSkillRepository = conversationSkillRepository;
        this.userRepository = userRepository;
    }

    @Override
    public Map<String, Object> getAccessibleSkills(Integer userId, int page, int size) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        int fixedPage = Math.max(page, 1);
        int fixedSize = Math.max(size, 1);
        Pageable pageable = PageRequest.of(fixedPage - 1, fixedSize);

        Page<Skill> skillPage = skillRepository.findAccessibleByUser(userId, pageable);

        List<Map<String, Object>> list = new ArrayList<>();
        for (Skill skill : skillPage.getContent()) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", skill.getId());
            item.put("name", skill.getName());
            item.put("description", skill.getDescription());
            item.put("category", skill.getCategory());
            item.put("isPublic", skill.getIsPublic());
            item.put("createdBy", skill.getCreatedBy());
            item.put("createdByMe", skill.getCreatedBy() != null && skill.getCreatedBy().equals(userId));
            item.put("createdUsername", usernameOf(skill.getCreatedBy()));
            item.put("createdTime", skill.getCreatedTime());
            item.put("updatedTime", skill.getUpdatedTime());
            // 不暴露 promptTemplate 给列表查询，只在详情或使用时注入
            list.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("list", list);
        result.put("total", skillPage.getTotalElements());
        result.put("page", fixedPage);
        result.put("size", fixedSize);
        return result;
    }

    @Override
    public Skill getSkill(Long id, Integer userId) {
        if (id == null) {
            throw new RuntimeException("技能ID不能为空");
        }
        Skill skill = skillRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("技能不存在"));
        if (!Boolean.TRUE.equals(skill.getIsPublic())
                && (skill.getCreatedBy() == null || !skill.getCreatedBy().equals(userId))) {
            throw new RuntimeException("无权访问该技能");
        }
        return skill;
    }

    @Override
    @Transactional
    public Skill createSkill(Skill skill) {
        if (skill == null) {
            throw new RuntimeException("技能信息不能为空");
        }
        if (skill.getName() == null || skill.getName().trim().isEmpty()) {
            throw new RuntimeException("技能名称不能为空");
        }
        if (skill.getPromptTemplate() == null || skill.getPromptTemplate().trim().isEmpty()) {
            throw new RuntimeException("提示词模板不能为空");
        }
        if (skill.getIsPublic() == null) {
            skill.setIsPublic(false);
        }
        return skillRepository.save(skill);
    }

    @Override
    @Transactional
    public Skill updateSkill(Long id, Skill skill, Integer userId) {
        if (id == null) {
            throw new RuntimeException("技能ID不能为空");
        }
        Skill existing = skillRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("技能不存在"));
        if (existing.getCreatedBy() == null || !existing.getCreatedBy().equals(userId)) {
            throw new RuntimeException("无权修改该技能");
        }

        if (skill.getName() != null) {
            existing.setName(skill.getName());
        }
        if (skill.getDescription() != null) {
            existing.setDescription(skill.getDescription());
        }
        if (skill.getPromptTemplate() != null) {
            existing.setPromptTemplate(skill.getPromptTemplate());
        }
        if (skill.getCategory() != null) {
            existing.setCategory(skill.getCategory());
        }
        if (skill.getIsPublic() != null) {
            existing.setIsPublic(skill.getIsPublic());
        }
        existing.setUpdatedTime(new Date());
        return skillRepository.save(existing);
    }

    @Override
    @Transactional
    public void deleteSkill(Long id, Integer userId) {
        if (id == null) {
            throw new RuntimeException("技能ID不能为空");
        }
        Skill existing = skillRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("技能不存在"));
        if (existing.getCreatedBy() == null || !existing.getCreatedBy().equals(userId)) {
            throw new RuntimeException("无权删除该技能");
        }
        // 级联删除所有关联的 plan_skills
        List<PlanSkill> associations = planSkillRepository.findBySkillId(id);
        for (PlanSkill ps : associations) {
            planSkillRepository.delete(ps);
        }
        for (ConversationSkill cs : conversationSkillRepository.findBySkillId(id)) {
            conversationSkillRepository.delete(cs);
        }
        skillRepository.delete(existing);
    }

    @Override
    @Transactional
    public PlanSkill attachSkill(String taskId, Long skillId, Integer userId) {
        if (taskId == null || taskId.trim().isEmpty()) {
            throw new RuntimeException("任务ID不能为空");
        }
        if (skillId == null) {
            throw new RuntimeException("技能ID不能为空");
        }
        PlanTask task = planTaskRepository.findById(taskId)
                .orElseThrow(() -> new RuntimeException("任务不存在"));
        if (!task.getUserId().equals(userId)) {
            throw new RuntimeException("无权修改该任务");
        }
        getSkill(skillId, userId);

        // 检查是否已关联
        List<PlanSkill> existing = planSkillRepository.findByTaskId(taskId);
        for (PlanSkill ps : existing) {
            if (ps.getSkillId().equals(skillId)) {
                return ps;
            }
        }

        PlanSkill planSkill = new PlanSkill();
        planSkill.setTaskId(taskId);
        planSkill.setSkillId(skillId);
        return planSkillRepository.save(planSkill);
    }

    @Override
    @Transactional
    public void detachSkill(String taskId, Long skillId) {
        if (taskId == null || taskId.trim().isEmpty()) {
            throw new RuntimeException("任务ID不能为空");
        }
        if (skillId == null) {
            throw new RuntimeException("技能ID不能为空");
        }
        planSkillRepository.deleteByTaskIdAndSkillId(taskId, skillId);
    }

    @Override
    public List<Long> getSessionSkillIds(String sessionId, Integer userId) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        List<Long> ids = new ArrayList<>();
        for (ConversationSkill cs : conversationSkillRepository.findByUserIdAndSessionId(userId, sessionId.trim())) {
            ids.add(cs.getSkillId());
        }
        return ids;
    }

    @Override
    @Transactional
    public List<Long> saveSessionSkillIds(String sessionId, List<Long> skillIds, Integer userId) {
        if (userId == null) {
            throw new RuntimeException("用户ID不能为空");
        }
        if (sessionId == null || sessionId.trim().isEmpty()) {
            throw new RuntimeException("会话ID不能为空");
        }
        String sid = sessionId.trim();

        Set<Long> validIds = new LinkedHashSet<>();
        if (skillIds != null) {
            for (Long skillId : skillIds) {
                if (skillId == null) {
                    continue;
                }
                getSkill(skillId, userId);
                validIds.add(skillId);
            }
        }

        List<ConversationSkill> existingRows = conversationSkillRepository.findByUserIdAndSessionId(userId, sid);
        Set<Long> existingIds = new LinkedHashSet<>();
        for (ConversationSkill row : existingRows) {
            existingIds.add(row.getSkillId());
            if (!validIds.contains(row.getSkillId())) {
                conversationSkillRepository.delete(row);
            }
        }

        for (Long skillId : validIds) {
            if (existingIds.contains(skillId)) {
                continue;
            }
            ConversationSkill cs = new ConversationSkill();
            cs.setUserId(userId);
            cs.setSessionId(sid);
            cs.setSkillId(skillId);
            conversationSkillRepository.save(cs);
        }
        return new ArrayList<>(validIds);
    }

    @Override
    public List<Skill> getSkillsByTaskId(String taskId) {
        if (taskId == null || taskId.trim().isEmpty()) {
            return new ArrayList<>();
        }
        List<PlanSkill> planSkills = planSkillRepository.findByTaskId(taskId);
        List<Skill> skills = new ArrayList<>();
        for (PlanSkill ps : planSkills) {
            skillRepository.findById(ps.getSkillId()).ifPresent(skills::add);
        }
        return skills;
    }

    @Override
    public String buildSkillPrompt(String taskId) {
        List<Skill> skills = getSkillsByTaskId(taskId);
        if (skills.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("## 附加技能指令\n");
        sb.append("以下是你需要额外遵循的用户自定义技能指令，请注意遵守：\n\n");
        for (int i = 0; i < skills.size(); i++) {
            Skill skill = skills.get(i);
            sb.append("### ").append(i + 1).append(". ").append(skill.getName()).append("\n");
            sb.append(skill.getPromptTemplate()).append("\n\n");
        }
        return sb.toString();
    }

    private String usernameOf(Integer userId) {
        if (userId == null) {
            return null;
        }
        return userRepository.findById(userId)
                .map(User::getUsername)
                .orElse("用户#" + userId);
    }
}
