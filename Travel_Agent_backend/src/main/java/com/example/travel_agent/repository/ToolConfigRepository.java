package com.example.travel_agent.repository;

import com.example.travel_agent.po.ToolConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ToolConfigRepository extends JpaRepository<ToolConfig, Long> {
    Optional<ToolConfig> findByToolName(String toolName);

    List<ToolConfig> findByEnabledTrue();

    List<ToolConfig> findByOrderByIsBuiltinDescToolNameAsc();

    List<ToolConfig> findByCreatedByOrderByCreatedTimeDesc(Integer userId);
}
