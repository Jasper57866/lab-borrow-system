package com.quanta_ljz.labborrow.mapper;

import com.quanta_ljz.labborrow.entity.Equipment;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface EquipmentMapper {

    // 插入新设备
    @Insert("INSERT INTO equipment (name, model, category, status, total_quantity, remark, created_at, updated_at) " +
            "VALUES (#{name}, #{model}, #{category}, #{status}, #{totalQuantity}, #{remark}, NOW(), NOW())")
    void insert(Equipment equipment);

    // 检查名字+型号是否已存在
    @Select("SELECT COUNT(*) FROM equipment WHERE name = #{name} AND model = #{model}")
    int countByNameAndModel(@Param("name") String name, @Param("model") String model);

    @Select("SELECT * FROM equipment WHERE id = #{id}")
    Equipment selectById(Long id);

    // 动态更新设备（传了什么就改什么，没传的保持不变）
    @Update("<script>" +
            "UPDATE equipment " +
            "<set>" +
            "  <if test='name != null'>name = #{name},</if>" +
            "  <if test='model != null'>model = #{model},</if>" +
            "  <if test='category != null'>category = #{category},</if>" +
            "  <if test='status != null'>status = #{status},</if>" +
            "  <if test='totalQuantity != null'>total_quantity = #{totalQuantity},</if>" +
            "  <if test='remark != null'>remark = #{remark},</if>" +
            "  updated_at = NOW()" +
            "</set>" +
            "WHERE id = #{id}" +
            "</script>")
    void update(Equipment equipment);

    @Select("<script>" +
            "SELECT * FROM equipment " +
            "<where>" +
            "  <if test='keyword != null and keyword != \"\"'>" +
            "    AND (name LIKE CONCAT('%', #{keyword}, '%') OR model LIKE CONCAT('%', #{keyword}, '%')) " +
            "  </if>" +
            "  <if test='status != null and status != \"\"'>" +
            "    AND status = #{status} " +
            "  </if>" +
            "</where>" +
            "ORDER BY id ASC " +
            "LIMIT #{offset}, #{size}" +
            "</script>")
    List<Equipment> selectByPage(@Param("keyword") String keyword,
                                 @Param("status") String status,
                                 @Param("offset") Integer offset,
                                 @Param("size") Integer size);

    @Select("<script>" +
            "SELECT COUNT(*) FROM equipment " +
            "<where>" +
            "  <if test='keyword != null and keyword != \"\"'>" +
            "    AND (name LIKE CONCAT('%', #{keyword}, '%') OR model LIKE CONCAT('%', #{keyword}, '%')) " +
            "  </if>" +
            "  <if test='status != null and status != \"\"'>" +
            "    AND status = #{status} " +
            "  </if>" +
            "</where>" +
            "</script>")
    long countByPage(@Param("keyword") String keyword, @Param("status") String status);
}