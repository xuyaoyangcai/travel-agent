package com.example.travel_agent.dto;
import javax.validation.constraints.NotBlank;

import lombok.*;

@Data
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class UpdateUserRequest {

    @NotBlank(message = "用户名不能为空")
    private String username; // 必须字段，用于识别当前用户

    private String password;
    private String oldPassword;
    private String name;
    private String avatar;
    private String telephone;
    private String email;
    private String role;
    private String location;


}

