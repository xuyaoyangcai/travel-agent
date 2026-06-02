package com.example.travel_agent.service;

import com.example.travel_agent.dto.UpdateUserRequest;
import com.example.travel_agent.po.User;
import com.example.travel_agent.vo.Response;

import java.util.Map;

public interface AccountService {
    User createUser(User user);
    Map<String, Object> login(String username, String password);
    Response updateUser(UpdateUserRequest userDto);
}