package com.quanta_ljz.labborrow.entity;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class Equipment {
    private Long id;
    private String name;
    private String model;
    private String category;
    private String status;
    private Integer totalQuantity;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}