package com.quanta_ljz.labborrow.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class BorrowRequest {
    private Boolean overdue;
    private Integer overdueDays;
    private Long id;
    private Long equipmentId;
    private String equipmentName;
    private String equipmentModel;
    private Long userId;
    private String username;
    private Integer quantity;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String purpose;
    private String state;
    private Long reviewerId;
    private String reviewerName;
    private LocalDateTime reviewTime;
    private String rejectReason;
    private LocalDateTime pickupTime;
    private LocalDateTime returnTime;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}