package com.quanta_ljz.labborrow.mapper;

import com.quanta_ljz.labborrow.entity.Equipment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface EquipmentMapper {

    @Select("SELECT * FROM equipment WHERE id = #{id}")
    Equipment selectById(Long id);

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