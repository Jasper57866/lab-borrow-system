package com.quanta_ljz.labborrow.mapper;

import com.quanta_ljz.labborrow.entity.BorrowRequest;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface BorrowRequestMapper {

    // 取消申请（改状态）
    @Update("UPDATE borrow_request SET state = 'CANCELLED', updated_at = NOW() WHERE id = #{id}")
    void cancelRequest(@Param("id") Long id);

    @Select("<script>" +
            "SELECT * FROM borrow_request " +
            "<where>" +
            "  <if test='state != null and state != \"\"'>" +
            "    AND state = #{state} " +
            "  </if>" +
            "</where>" +
            "ORDER BY created_at DESC, id DESC " +
            "LIMIT #{offset}, #{size}" +
            "</script>")
    List<BorrowRequest> selectAdminList(@Param("state") String state, @Param("offset") Integer offset, @Param("size") Integer size);

    @Select("<script>" +
            "SELECT COUNT(*) FROM borrow_request " +
            "<where>" +
            "  <if test='state != null and state != \"\"'>" +
            "    AND state = #{state} " +
            "  </if>" +
            "</where>" +
            "</script>")
    long countAdminList(@Param("state") String state);

    @Select("SELECT * FROM borrow_request WHERE user_id = #{userId} ORDER BY created_at DESC, id DESC LIMIT #{offset}, #{size}")
    List<BorrowRequest> selectMyList(@Param("userId") Long userId, @Param("offset") Integer offset, @Param("size") Integer size);

    @Select("SELECT COUNT(*) FROM borrow_request WHERE user_id = #{userId}")
    long countMyList(@Param("userId") Long userId);

    // 1. 根据 ID 查申请详情（用于状态校验）
    @Select("SELECT * FROM borrow_request WHERE id = #{id}")
    BorrowRequest selectById(Long id);

    // 2. 审批通过/驳回（修改状态、审批人、审批时间、驳回理由）
    @Update("UPDATE borrow_request SET state = #{state}, reviewer_id = #{reviewerId}, reviewer_name = #{reviewerName}, review_time = NOW(), reject_reason = #{rejectReason}, updated_at = NOW() WHERE id = #{id}")
    void updateReviewStatus(@Param("id") Long id, @Param("state") String state, @Param("reviewerId") Long reviewerId, @Param("reviewerName") String reviewerName, @Param("rejectReason") String rejectReason);

    // 3. 领取和归还（修改状态和时间）
    @Update("UPDATE borrow_request SET state = #{state}, pickup_time = #{pickupTime}, return_time = #{returnTime}, updated_at = NOW() WHERE id = #{id}")
    void updateActionStatus(@Param("id") Long id, @Param("state") String state, @Param("pickupTime") java.time.LocalDateTime pickupTime, @Param("returnTime") java.time.LocalDateTime returnTime);

    // 核心逻辑：查询某设备在指定时间段内，已经被借用的总数量（有效申请）
    @Select("SELECT IFNULL(SUM(quantity), 0) FROM borrow_request " +
            "WHERE equipment_id = #{equipmentId} " +
            "AND state IN ('PENDING', 'APPROVED', 'BORROWED') " +
            "AND start_time < #{endTime} AND end_time > #{startTime}")
    Integer getOccupiedQuantity(@Param("equipmentId") Long equipmentId,
                                @Param("startTime") java.time.LocalDateTime startTime,
                                @Param("endTime") java.time.LocalDateTime endTime);

    @Insert("INSERT INTO borrow_request (equipment_id, equipment_name, equipment_model, user_id, username, quantity, start_time, end_time, purpose, state, created_at, updated_at) " +
            "VALUES (#{equipmentId}, #{equipmentName}, #{equipmentModel}, #{userId}, #{username}, #{quantity}, #{startTime}, #{endTime}, #{purpose}, #{state}, NOW(), NOW())")
    void insert(BorrowRequest request);
}