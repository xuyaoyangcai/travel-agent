package com.example.travel_agent.repository;

import com.example.travel_agent.po.ToolUserPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ToolUserPreferenceRepository extends JpaRepository<ToolUserPreference, Long> {
    Optional<ToolUserPreference> findByUserIdAndToolName(Integer userId, String toolName);

    List<ToolUserPreference> findByUserId(Integer userId);
}
