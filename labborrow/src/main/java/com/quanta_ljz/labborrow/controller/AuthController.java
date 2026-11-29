package com.quanta_ljz.labborrow.controller;

import com.quanta_ljz.labborrow.common.Result;
import com.quanta_ljz.labborrow.dto.LoginRequest;
import com.quanta_ljz.labborrow.dto.LoginResponse;
import com.quanta_ljz.labborrow.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @PostMapping("/logout")
    public Result<Void> logout() {
        // JWT是无状态的，退出只需前端删除本地Token即可，后端只需返回成功
        return Result.success(null);
    }

    @Autowired
    private JwtUtil jwtUtil;

    @PostMapping("/login")
    public Result<LoginResponse> login(@RequestBody LoginRequest request) {
        if ("stu_a".equals(request.getUsername()) && "StuA@12345".equals(request.getPassword())) {
            String token = jwtUtil.generateToken(1L, "stu_a", "STUDENT");
            LoginResponse response = new LoginResponse(token, "Bearer", 7200);
            return Result.success(response);
        }
        return Result.error("UNAUTHORIZED", "用户名或密码错误");
    }
}