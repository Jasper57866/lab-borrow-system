package com.quanta_ljz.labborrow.controller;

import com.quanta_ljz.labborrow.common.Result;
import com.quanta_ljz.labborrow.dto.LoginRequest;
import com.quanta_ljz.labborrow.dto.LoginResponse;
import com.quanta_ljz.labborrow.exception.BusinessException;
import com.quanta_ljz.labborrow.util.EmailUtil;
import com.quanta_ljz.labborrow.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @PostMapping("/logout")
    public Result<Void> logout() {
        // JWT是无状态的，退出只需前端删除本地Token即可，后端只需返回成功
        return Result.success(null);
    }
    @Autowired
    private EmailUtil emailUtil;

    @PostMapping("/send-code")
    public Result<Void> sendCode(@RequestParam String email) {
        emailUtil.sendCodeToEmail(email);
        return Result.success(null);
    }

    @Autowired
    private JwtUtil jwtUtil;

    @PostMapping("/login")
    public Result<LoginResponse> login(@RequestBody LoginRequest request) {
        // 1. 校验账号密码
        if ("stu_a".equals(request.getUsername()) && "StuA@12345".equals(request.getPassword())) {

            // 2. 参数兜底：没传邮箱/验证码时下面的 CODE_MAP.get(null) 会直接 NPE，这里先挡掉
            if (request.getEmail() == null || request.getEmail().isBlank()) {
                throw new BusinessException("PARAM_ERROR", "邮箱不能为空");
            }
            if (request.getCode() == null || request.getCode().isBlank()) {
                throw new BusinessException("PARAM_ERROR", "验证码不能为空");
            }
            String email = request.getEmail().trim();

            // 3. 校验验证码（新增）
            String systemCode = EmailUtil.CODE_MAP.get(email);
            if (systemCode == null || !systemCode.equals(request.getCode())) {
                throw new BusinessException("UNAUTHORIZED", "验证码错误或已过期");
            }

            // 4. 验证通过，生成 Token
            String token = jwtUtil.generateToken(1L, "stu_a", "STUDENT");
            LoginResponse response = new LoginResponse(token, "Bearer", 7200);

            // 5. 登录成功，把用过的验证码删掉（防止重复使用）
            EmailUtil.CODE_MAP.remove(email);

            return Result.success(response);
        }
        return Result.error("UNAUTHORIZED", "用户名或密码错误");
    }
}