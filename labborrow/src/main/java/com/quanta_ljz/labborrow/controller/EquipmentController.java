package com.quanta_ljz.labborrow.controller;

import com.quanta_ljz.labborrow.common.Result;
import com.quanta_ljz.labborrow.entity.Equipment;
import com.quanta_ljz.labborrow.mapper.EquipmentMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/equipments")
public class EquipmentController {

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