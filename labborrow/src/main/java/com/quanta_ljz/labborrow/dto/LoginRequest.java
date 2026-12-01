package com.quanta_ljz.labborrow.dto;

import lombok.Data;

@Data
public class LoginRequest {
    private String username;
    private String password;
    private String code;     // 👈 新增：前端传过来的验证码
    private String email;    // 👈 新增：为了简单测试，让前端把邮箱也传过来
}