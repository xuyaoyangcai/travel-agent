package com.example.travel_agent.service;

import com.example.travel_agent.po.Conversation;

import java.util.Map;

public interface ConversationService {
    Conversation getOrCreateConversation(Integer userId, String sessionId, String name);

    Map<String, Object> getUserConversations(Integer userId, int page, int size, String keyword);

    Map<String, Object> getConversationDetail(String sessionId, Integer userId);

    Conversation renameConversation(String sessionId, Integer userId, String newName);

    void deleteConversation(String sessionId, Integer userId);
}
