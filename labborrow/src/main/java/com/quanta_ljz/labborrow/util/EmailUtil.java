package com.quanta_ljz.labborrow.util;

import com.quanta_ljz.labborrow.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class EmailUtil {

    @Autowired
    private JavaMailSender mailSender;

    // 用一个并发安全的 Map 来存 邮箱->验证码，防止多个人同时登录时串号
    public static final Map<String, String> CODE_MAP = new ConcurrentHashMap<>();

    // 记录每个邮箱上次发送时间，做 60 秒冷却，避免触发 QQ 邮箱的频率限制
    private static final Map<String, Long> LAST_SENT = new ConcurrentHashMap<>();
    private static final long COOLDOWN_MS = 60_000L;

    // 核心方法：生成 6 位验证码，存起来，并发出去
    public void sendCodeToEmail(String email) {
        // 0. 频率保护：60 秒内同一个邮箱只发一次（否则腾讯 SMTP 会拒收）
        long now = System.currentTimeMillis();
        Long last = LAST_SENT.get(email);
        if (last != null && now - last < COOLDOWN_MS) {
            long waitSeconds = (COOLDOWN_MS - (now - last)) / 1000 + 1;
            throw new BusinessException("TOO_FREQUENT", "验证码刚刚发过啦，" + waitSeconds + " 秒后再试");
        }
        LAST_SENT.put(email, now);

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
            // 发送失败了就放开冷却，让用户能立刻重试
            LAST_SENT.remove(email);
            // 把真实原因写进日志，同时给前端一个能看懂的提示（而不是笼统的“服务器内部错误”）
            log.warn("邮件发送失败 to={}：{}", email, e.getMessage(), e);
            throw new BusinessException("MAIL_SEND_FAILED",
                    "验证码发送失败，请稍后重试（QQ 邮箱限制发送频率，建议间隔 1 分钟再发）");
        }
    }
}