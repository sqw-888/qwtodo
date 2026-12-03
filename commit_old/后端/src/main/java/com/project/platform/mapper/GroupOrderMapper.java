package com.project.platform.mapper;

import com.project.platform.entity.GroupOrder;
import com.project.platform.vo.GroupOrderView;
import org.apache.ibatis.annotations.*;
import java.util.List;

public interface GroupOrderMapper {
    @Insert("""
        INSERT INTO campus_group_order
          (id, owner_id, shop_name, demand, pickup_point, status, meituan_url, taobao_url)
        VALUES (#{id}, #{ownerId}, #{shopName}, #{demand}, #{pickupPoint}, 'OPEN', #{meituanUrl}, #{taobaoUrl})
        """)
    void insert(GroupOrder order);

    @Insert("INSERT INTO campus_group_plan (group_id, deadline) VALUES (#{id}, #{deadline})")
    void insertPlan(GroupOrder order);

    @Select("SELECT g.*, p.deadline FROM campus_group_order g LEFT JOIN campus_group_plan p ON p.group_id = g.id WHERE g.id = #{id}")
    GroupOrder find(String id);

    @Select("SELECT g.*, p.deadline FROM campus_group_order g LEFT JOIN campus_group_plan p ON p.group_id = g.id WHERE g.id = #{id} FOR UPDATE")
    GroupOrder lock(String id);

    @Select("""
        <script>
        SELECT g.id, g.owner_id, COALESCE(NULLIF(u.nickname, ''), CONCAT('同学', g.owner_id)) owner_name,
          g.shop_name, g.demand, g.pickup_point, g.status,
          (SELECT COUNT(*) FROM campus_group_member m WHERE m.group_id = g.id) member_count, g.created_at, p.deadline
        FROM campus_group_order g LEFT JOIN user u ON u.id = g.owner_id
        LEFT JOIN campus_group_plan p ON p.group_id = g.id
        WHERE
        <choose>
          <when test="mine">EXISTS (SELECT 1 FROM campus_group_member mine
            WHERE mine.group_id = g.id AND mine.user_id = #{userId})</when>
          <otherwise>g.status = 'OPEN' AND (p.deadline IS NULL OR p.deadline &gt; CURRENT_TIMESTAMP)</otherwise>
        </choose>
        ORDER BY g.created_at DESC, g.id DESC LIMIT 100
        </script>
        """)
    List<GroupOrderView.Summary> list(@Param("userId") Integer userId, @Param("mine") boolean mine);

    @Select("""
        SELECT m.user_id, COALESCE(NULLIF(u.nickname, ''), CONCAT('同学', m.user_id)) display_name,
          m.joined_at FROM campus_group_member m LEFT JOIN user u ON u.id = m.user_id
        WHERE m.group_id = #{id} ORDER BY m.joined_at, m.user_id
        """)
    List<GroupOrderView.Member> members(String id);

    @Select("SELECT COUNT(*) FROM campus_group_member WHERE group_id = #{id} AND user_id = #{userId}")
    int isMember(@Param("id") String id, @Param("userId") Integer userId);

    @Insert("INSERT INTO campus_group_member (group_id, user_id) VALUES (#{id}, #{userId})")
    void join(@Param("id") String id, @Param("userId") Integer userId);

    @Update("""
        UPDATE campus_group_order SET status = #{status}, meituan_url = #{meituanUrl},
          taobao_url = #{taobaoUrl}, draft_actual_amount = #{draftActualAmount},
          draft_order_tail = #{draftOrderTail}, ordered_platform = #{orderedPlatform},
          actual_amount = #{actualAmount}, order_tail = #{orderTail}, updated_at = CURRENT_TIMESTAMP
        WHERE id = #{id}
        """)
    void update(GroupOrder order);
}
