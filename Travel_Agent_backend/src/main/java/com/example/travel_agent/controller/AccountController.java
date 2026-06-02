package com.example.travel_agent.controller;

import com.example.travel_agent.dto.UpdateUserRequest;
import com.example.travel_agent.po.User;
import com.example.travel_agent.util.TokenUtil;
import com.example.travel_agent.service.AccountService;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    @Autowired
    private TokenUtil tokenUtil;

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    public Response<?> createUser(@Valid @RequestBody User user) {
        try {
            User createdUser = accountService.createUser(user);
            return Response.buildSuccess("注册成功");
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @GetMapping("/{username}")
    public Response<?> getUserDetail(@RequestHeader("token") String token,
                                     @PathVariable String username) {
        if (!tokenUtil.verifyToken(token)) {
            return Response.buildFailure("无效的token", "401");
        }

        User currentUser = tokenUtil.getUser(token);
        if (currentUser == null || !currentUser.getUsername().equals(username)) {
            return Response.buildFailure("无权访问该用户信息", "401");
        }

        return Response.buildSuccess(currentUser);
    }



    @PostMapping("/login")
    public Response<?> login(@RequestBody User user) {
        try {
            return Response.buildSuccess(accountService.login(user.getUsername(), user.getPassword()));
        } catch (RuntimeException e) {
            return Response.buildFailure(e.getMessage(), "400");
        }
    }

    @PutMapping
    public Response<?> updateUser(@RequestHeader("token") String token,
                                  @RequestBody UpdateUserRequest userDto) {
        if (!tokenUtil.verifyToken(token)) {
            return Response.buildFailure("无效的token", "401");
        }

        User currentUser = tokenUtil.getUser(token);
        if (currentUser == null) {
            return Response.buildFailure("用户不存在", "400");
        }

        userDto.setUsername(currentUser.getUsername());
        return accountService.updateUser(userDto);
    }





}