package com.quanta_ljz.labborrow.dto;

import lombok.Data;

@Data
public class ReviewRequest {
    private String decision; // APPROVED 或 REJECTED
    private String reason;   // 驳回理由
}