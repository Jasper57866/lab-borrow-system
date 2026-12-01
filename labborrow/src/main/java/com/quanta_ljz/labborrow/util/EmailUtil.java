package com.quanta_ljz.labborrow.util;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class EmailUtil {

    @Autowired
    private JavaMailSender mailSender;

    // 用一个并发安全的 Map 来存 邮箱->验证码，防止多个人同时登录时串号
    public static final Map<String, String> CODE_MAP = new ConcurrentHashMap<>();

    // 核心方法：生成 6 位验证码，存起来，并发出去
    public void sendCodeToEmail(String email) {
        // 1. 生成 6 位随机验证码
        String code = String.valueOf((int)((Math.random() * 9 + 1) * 100000));

        // 2. 存入缓存（保留你原本的逻辑）
        CODE_MAP.put(email, code);

        // 3. 使用 MimeMessage 构建邮件（比 SimpleMailMessage 更稳定）
        try {
            jakarta.mail.internet.MimeMessage message = mailSender.createMimeMessage();
            org.springframework.mail.javamail.MimeMessageHelper helper = new org.springframework.mail.javamail.MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom("liujinze0228@qq.com"); // 必须与配置文件一致
            helper.setTo(email);
            helper.setSubject("【实验设备借用系统】登录验证码");
            helper.setText("您的验证码是：" + code + "，5分钟内有效。请勿泄露给他人。", false); // false 代表纯文本

            // 发送
            mailSender.send(message);

            // 在控制台大声喊出验证码，方便你直接测试登录！
            System.out.println("========================================");
            System.out.println("【邮件发送成功】给 " + email + " 的验证码是: " + code);
            System.out.println("========================================");

        } catch (Exception e) {
            System.out.println("====== 邮件发送失败，报错如下 ======");
            e.printStackTrace();
            throw new RuntimeException("发送邮件失败");
        }
    }
}