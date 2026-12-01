package com.quanta_ljz.labborrow.controller;

import com.quanta_ljz.labborrow.common.Result;
import com.quanta_ljz.labborrow.dto.ReviewRequest;
import com.quanta_ljz.labborrow.entity.BorrowRequest;
import com.quanta_ljz.labborrow.entity.Equipment;
import com.quanta_ljz.labborrow.exception.BusinessException;
import com.quanta_ljz.labborrow.mapper.BorrowRequestMapper;
import com.quanta_ljz.labborrow.mapper.EquipmentMapper;
import com.quanta_ljz.labborrow.util.UserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/borrow-requests")
public class BorrowRequestController {

    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        BorrowRequest br = borrowRequestMapper.selectById(id);
        if (br == null) throw new BusinessException("RESOURCE_NOT_FOUND", "申请不存在");

        // 状态机校验：只有待审批或已通过的才能取消
        if (!"PENDING".equals(br.getState()) && !"APPROVED".equals(br.getState())) {
            throw new BusinessException("INVALID_STATE_TRANSITION", "当前状态不允许取消");
        }

        borrowRequestMapper.cancelRequest(id);
        return Result.success(null);
    }

    @GetMapping
    public Result<java.util.Map<String, Object>> getAdminRequests(
            @RequestParam(required = false) String state,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {

        int offset = (page - 1) * size;
        List<BorrowRequest> list = borrowRequestMapper.selectAdminList(state, offset, size);
        long total = borrowRequestMapper.countAdminList(state);

        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("list", list);
        data.put("total", total);
        data.put("page", page);
        data.put("size", size);

        return Result.success(data);
    }

    @GetMapping("/me")
    public Result<java.util.Map<String, Object>> getMyRequests(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {

        // 假设当前登录的用户ID是 1
        Long currentUserId = UserContext.getUserId();

        int offset = (page - 1) * size;
        List<BorrowRequest> list = borrowRequestMapper.selectMyList(currentUserId, offset, size);
        long total = borrowRequestMapper.countMyList(currentUserId);

        java.util.Map<String, Object> data = new java.util.HashMap<>();
        data.put("list", list);
        data.put("total", total);
        data.put("page", page);
        data.put("size", size);

        for (BorrowRequest br : list) {
            boolean isOverdue = false;
            int days = 0;

            java.time.LocalDateTime now = java.time.LocalDateTime.now();
            java.time.LocalDateTime deadline = br.getEndTime();

            if ("BORROWED".equals(br.getState()) && now.isAfter(deadline)) {
                // 还在借着，且超时了
                isOverdue = true;
                days = (int) Math.ceil((double) java.time.Duration.between(deadline, now).toMinutes() / (24 * 60));
            } else if ("RETURNED".equals(br.getState()) && br.getReturnTime() != null && br.getReturnTime().isAfter(deadline)) {
                // 已经还了，但还晚了
                isOverdue = true;
                days = (int) Math.ceil((double) java.time.Duration.between(deadline, br.getReturnTime()).toMinutes() / (24 * 60));
            }

            br.setOverdue(isOverdue);
            br.setOverdueDays(days > 0 ? days : 0);
        }

        return Result.success(data);
    }


    @PostMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @RequestBody ReviewRequest req) {
        // 1. 查当前申请
        BorrowRequest br = borrowRequestMapper.selectById(id);
        if (br == null) {
            throw new BusinessException("RESOURCE_NOT_FOUND", "申请不存在");
        }

        // 2. 状态机校验：必须是 PENDING 才能审批
        if (!"PENDING".equals(br.getState())) {
            throw new BusinessException("INVALID_STATE_TRANSITION", "当前状态不允许审批");
        }

        // 3. 如果是驳回，必须填理由
        if ("REJECTED".equals(req.getDecision()) && (req.getReason() == null || req.getReason().trim().isEmpty())) {
            throw new BusinessException("VALIDATION_FAILED", "驳回必须填写理由");
        }

        // 4. 执行更新（这里把管理员写死为 id=3, name=admin）
        borrowRequestMapper.updateReviewStatus(id, req.getDecision(), 3L, "admin", req.getReason());
        return Result.success(null);
    }

    @PostMapping("/{id}/pickup")
    public Result<Void> pickup(@PathVariable Long id) {
        BorrowRequest br = borrowRequestMapper.selectById(id);
        if (br == null) throw new BusinessException("RESOURCE_NOT_FOUND", "申请不存在");

        // 状态机校验：必须是 APPROVED 才能领取
        if (!"APPROVED".equals(br.getState())) {
            throw new BusinessException("INVALID_STATE_TRANSITION", "当前状态不允许领取");
        }

        borrowRequestMapper.updateActionStatus(id, "BORROWED", java.time.LocalDateTime.now(), null);
        return Result.success(null);
    }

    @PostMapping("/{id}/return")
    public Result<Void> returnEquipment(@PathVariable Long id) {
        BorrowRequest br = borrowRequestMapper.selectById(id);
        if (br == null) throw new BusinessException("RESOURCE_NOT_FOUND", "申请不存在");

        // 状态机校验：必须是 BORROWED 才能归还
        if (!"BORROWED".equals(br.getState())) {
            throw new BusinessException("INVALID_STATE_TRANSITION", "当前状态不允许归还");
        }

        borrowRequestMapper.updateActionStatus(id, "RETURNED", br.getPickupTime(), java.time.LocalDateTime.now());
        return Result.success(null);
    }

    @Autowired
    private BorrowRequestMapper borrowRequestMapper;

    @Autowired
    private EquipmentMapper equipmentMapper;

    @PostMapping
    public Result<Void> create(@RequestBody BorrowRequest request) {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.LocalDateTime start = request.getStartTime();
        java.time.LocalDateTime end = request.getEndTime();

        // 1. 校验结束时间必须晚于开始时间
        if (end.isBefore(start) || end.isEqual(start)) {
            throw new BusinessException("INVALID_TIME_RANGE", "结束时间必须晚于开始时间");
        }

        // 2. 校验开始时间不得早于当前时间-5分钟
        if (start.isBefore(now.minusMinutes(5))) {
            throw new BusinessException("INVALID_TIME_RANGE", "开始时间不能早于当前时间");
        }

        // 3. 校验时间跨度不能超过7天
        if (java.time.Duration.between(start, end).toDays() > 7) {
            throw new BusinessException("INVALID_TIME_RANGE", "单次借用时间跨度不能超过7天");
        }


        // 1. 查设备
        Equipment equipment = equipmentMapper.selectById(request.getEquipmentId());
        if (equipment == null) {
            throw new BusinessException("RESOURCE_NOT_FOUND", "设备不存在");
        }

        // 2. 检查设备状态
        if (!"AVAILABLE".equals(equipment.getStatus())) {
            throw new BusinessException("EQUIPMENT_UNAVAILABLE", "设备维修中或已报废");
        }

        // 3. 核心：检查时间冲突（文档 2.2）
        Integer occupied = borrowRequestMapper.getOccupiedQuantity(
                request.getEquipmentId(), request.getStartTime(), request.getEndTime());
        int available = equipment.getTotalQuantity() - occupied;

        if (available < request.getQuantity()) {
            throw new BusinessException("INSUFFICIENT_AVAILABILITY", "该时段可用数量不足");
        }

        // 4. 补充冗余字段并插入
        request.setEquipmentName(equipment.getName());
        request.setEquipmentModel(equipment.getModel());
        request.setState("PENDING");

        // TODO: 暂时写死用户ID，等后面做了 Token 拦截器，再从 Token 里取真实用户
        request.setUserId(1L);
        request.setUsername("stu_a");

        borrowRequestMapper.insert(request);
        return Result.success(null);
    }
}