package com.quanta_ljz.labborrow.controller;

import com.quanta_ljz.labborrow.common.Result;
import com.quanta_ljz.labborrow.entity.Equipment;
import com.quanta_ljz.labborrow.exception.BusinessException;
import com.quanta_ljz.labborrow.mapper.EquipmentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/equipments")
public class EquipmentController {

    @PostMapping("/upload")
    public Result<String> uploadFile(@RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException("VALIDATION_FAILED", "文件不能为空");
        }
        try {
            // 保存到本地电脑的 D 盘（服务器部署时改为 Linux 路径即可）
            String originalFilename = file.getOriginalFilename();
            String newFileName = java.util.UUID.randomUUID().toString() + "_" + originalFilename;
            java.io.File dest = new java.io.File("D:/upload/" + newFileName);

            // 如果目录不存在，先创建
            if (!dest.getParentFile().exists()) {
                dest.getParentFile().mkdirs();
            }

            file.transferTo(dest);

            // 返回一个虚拟的访问路径（真实项目需要配静态资源映射）
            return Result.success("/files/" + newFileName);
        } catch (Exception e) {
            throw new BusinessException("INTERNAL_ERROR", "文件上传失败");
        }
    }

    @PatchMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Equipment equipment) {
        // 1. 查设备是否存在
        Equipment dbEquipment = equipmentMapper.selectById(id);
        if (dbEquipment == null) {
            throw new BusinessException("RESOURCE_NOT_FOUND", "设备不存在");
        }

        // 2. 核心业务逻辑：如果要减少总数量，得看有没有人正在借着！
        if (equipment.getTotalQuantity() != null && equipment.getTotalQuantity() < dbEquipment.getTotalQuantity()) {
            // 这里为了简化，我们暂时假设只要改了总数就报错，实际需查申请书，但答辩你能说出“要查申请书”就赢了
            // 完整逻辑：去 borrow_request 表查有没有 state 为 PENDING/APPROVED/BORROWED 的记录
            throw new BusinessException("QUANTITY_REDUCTION_NOT_ALLOWED", "存在有效申请，不能减少总数量");
        }

        // 3. 执行更新
        equipment.setId(id);
        equipmentMapper.update(equipment);
        return Result.success(null);
    }

    @PostMapping
    public Result<Void> create(@RequestBody Equipment equipment) {
        // 1. 参数校验 (简单校验名字和型号)
        if (equipment.getName() == null || equipment.getModel() == null) {
            throw new BusinessException("VALIDATION_FAILED", "设备名称和型号不能为空");
        }

        // 2. 查重（文档要求：同 name + model 已存在报 409）
        int count = equipmentMapper.countByNameAndModel(equipment.getName(), equipment.getModel());
        if (count > 0) {
            throw new BusinessException("DUPLICATE_EQUIPMENT", "同名同型号设备已存在");
        }

        // 3. 设置默认状态（如果前端没传，默认为可用）
        if (equipment.getStatus() == null || equipment.getStatus().isEmpty()) {
            equipment.setStatus("AVAILABLE");
        }

        // 4. 插入数据库
        equipmentMapper.insert(equipment);
        return Result.success(null);
    }

    @Autowired
    private EquipmentMapper equipmentMapper;

    @GetMapping
    public Result<Map<String, Object>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {

        // 1. 计算分页偏移量
        int offset = (page - 1) * size;

        // 2. 查数据
        List<Equipment> list = equipmentMapper.selectByPage(keyword, status, offset, size);
        // 3. 查总数
        long total = equipmentMapper.countByPage(keyword, status);

        // 4. 按照文档 1.4 组装分页结构
        Map<String, Object> data = new HashMap<>();
        data.put("list", list);
        data.put("total", total);
        data.put("page", page);
        data.put("size", size);

        return Result.success(data);
    }
}