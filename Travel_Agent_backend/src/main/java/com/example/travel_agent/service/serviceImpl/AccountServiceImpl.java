package com.example.travel_agent.service.serviceImpl;

import com.example.travel_agent.dto.UpdateUserRequest;
import com.example.travel_agent.po.User;
import com.example.travel_agent.repository.UserRepository;
import com.example.travel_agent.util.TokenUtil;
import com.example.travel_agent.service.AccountService;
import com.example.travel_agent.vo.Response;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AccountServiceImpl implements AccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenUtil tokenUtil;

    @Autowired
    public AccountServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenUtil tokenUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenUtil = tokenUtil;
    }


    @Override
    public User createUser(User user) {
        // 检查用户名是否已存在
        if (userRepository.existsByUsername(user.getUsername())) {
            throw new RuntimeException("用户名已存在");
        }

        // 检查密码是否为空
        if (user.getPassword() == null || user.getPassword().isEmpty()) {
            throw new RuntimeException("密码不能为空");
        }

        //检查用户名是否为空
        if (user.getUsername() == null || user.getUsername().isEmpty()) {
            throw new RuntimeException("用户名不能为空");
        }

        //检查用户身份是否为空
        if (user.getRole() == null || user.getRole().isEmpty()) {
            throw new RuntimeException("用户身份不能为空");
        }
        //检查用户真实姓名是否为空
        if (user.getName()== null || user.getName().isEmpty()) {
            throw new RuntimeException("用户真实姓名不能为空");
        }
        // 对密码进行加密
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        // 保存用户到数据库
        return userRepository.save(user);
    }

    @Override
    public Map<String, Object> login(String username, String password) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new RuntimeException("用户不存在");
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new RuntimeException("密码错误");
        }
        String token = tokenUtil.generateToken(user);

        Map<String, Object> userInfo = new LinkedHashMap<>();
        userInfo.put("id", user.getId());
        userInfo.put("username", user.getUsername());
        userInfo.put("name", user.getName());
        userInfo.put("avatar", user.getAvatar());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("userInfo", userInfo);
        return result;
    }

    @Override
    public Response updateUser(UpdateUserRequest userDto) {
        // 用 username 查找用户
        User existingUser = userRepository.findByUsername(userDto.getUsername());
        if (existingUser == null) {
            return Response.buildFailure("用户不存在", "400");
        }

        // 验证旧密码
//    if (userDto.getOldPassword() != null && !userDto.getOldPassword().isEmpty()) {
//        if (!passwordEncoder.matches(userDto.getOldPassword(), existingUser.getPassword())) {
//            return Response.buildFailure("旧密码不正确", "400");
//         }

        if (userDto.getPassword() != null && !userDto.getPassword().isEmpty()) {
            existingUser.setPassword(passwordEncoder.encode(userDto.getPassword()));
        }
        // }

        // 更新其他字段
        if (userDto.getName() != null) {
            existingUser.setName(userDto.getName());
        }
        if (userDto.getAvatar() != null) {
            existingUser.setAvatar(userDto.getAvatar());
        }
        if (userDto.getTelephone() != null) {
            existingUser.setTelephone(userDto.getTelephone());
        }
        if (userDto.getEmail() != null) {
            existingUser.setEmail(userDto.getEmail());
        }
        if (userDto.getLocation() != null) {
            existingUser.setLocation(userDto.getLocation());
        }

        userRepository.save(existingUser);

        return Response.buildSuccess("更新成功");
    }

}