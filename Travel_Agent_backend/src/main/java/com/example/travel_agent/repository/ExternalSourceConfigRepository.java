package com.example.travel_agent.repository;

import com.example.travel_agent.po.ExternalSourceConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExternalSourceConfigRepository extends JpaRepository<ExternalSourceConfig, Long> {
    List<ExternalSourceConfig> findByEnabledTrue();
}
