package com.project.platform.mapper;

import com.project.platform.entity.*;
import org.apache.ibatis.annotations.*;
import java.util.List;

public interface GroupReportMapper {
    @Select("SELECT COUNT(*) FROM campus_group_report WHERE group_id = #{id} AND status IN ('PENDING', 'PROCESSING')")
    int activeCount(String id);
    @Select("SELECT * FROM campus_group_report WHERE bill_id = #{billId} AND target_id = #{targetId} AND status IN ('PENDING', 'PROCESSING') ORDER BY created_at DESC LIMIT 1")
    GroupReport activeTarget(@Param("billId") String billId, @Param("targetId") Integer targetId);
    @Insert("""
        INSERT INTO campus_group_report (id, group_id, shop_name, bill_id, bill_version, reporter_id, reporter_name,
          target_id, target_name, amount, reason, status, version)
        VALUES (#{id}, #{groupId}, #{shopName}, #{billId}, #{billVersion}, #{reporterId}, #{reporterName},
          #{targetId}, #{targetName}, #{amount}, #{reason}, 'PENDING', 1)
        """) void insert(GroupReport report);
    @Select("SELECT * FROM campus_group_report WHERE id = #{id}") GroupReport find(String id);
    @Select("SELECT * FROM campus_group_report WHERE group_id = #{id} AND (reporter_id = #{userId} OR target_id = #{userId}) ORDER BY created_at DESC, id LIMIT 100")
    List<GroupReport> memberList(@Param("id") String id, @Param("userId") Integer userId);
    @Select("""
        <script>SELECT * FROM campus_group_report
        <if test="status != null and status != ''">WHERE status = #{status}</if>
        ORDER BY updated_at DESC, id DESC LIMIT 200</script>
        """) List<GroupReport> adminList(String status);
    @Update("""
        UPDATE campus_group_report SET status = #{status}, resolution = #{resolution}, operator_id = #{operatorId},
          operator_name = #{operatorName}, version = version + 1, updated_at = CURRENT_TIMESTAMP WHERE id = #{id}
        """) void update(GroupReport report);
    @Insert("INSERT INTO campus_group_report_event (report_id, actor_id, actor_name, actor_role, action, note) VALUES (#{reportId}, #{actorId}, #{actorName}, #{actorRole}, #{action}, #{note})")
    void insertEvent(GroupReportEvent event);
    @Select("SELECT * FROM campus_group_report_event WHERE report_id = #{id} ORDER BY id") List<GroupReportEvent> events(String id);
}
