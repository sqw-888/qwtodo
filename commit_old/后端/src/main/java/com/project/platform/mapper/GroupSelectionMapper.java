package com.project.platform.mapper;

import com.project.platform.entity.GroupSelection;
import org.apache.ibatis.annotations.*;
import java.util.List;

public interface GroupSelectionMapper {
    @Select("""
        SELECT s.*, COALESCE(NULLIF(u.nickname, ''), CONCAT('同学', s.user_id)) display_name
        FROM campus_group_selection s LEFT JOIN user u ON u.id = s.user_id
        WHERE s.group_id = #{id} ORDER BY s.created_at, s.id
        """)
    List<GroupSelection> list(String id);

    @Select("SELECT * FROM campus_group_selection WHERE id = #{id} AND group_id = #{groupId}")
    GroupSelection find(@Param("groupId") String groupId, @Param("id") String id);

    @Insert("""
        INSERT INTO campus_group_selection (id, group_id, user_id, name, specification, quantity, unit_price, version)
        VALUES (#{id}, #{groupId}, #{userId}, #{name}, #{specification}, #{quantity}, #{unitPrice}, 1)
        """)
    void insert(GroupSelection item);

    @Update("""
        UPDATE campus_group_selection SET name = #{name}, specification = #{specification},
          quantity = #{quantity}, unit_price = #{unitPrice}, version = version + 1
        WHERE id = #{id} AND group_id = #{groupId}
        """)
    void update(GroupSelection item);

    @Delete("DELETE FROM campus_group_selection WHERE id = #{id} AND group_id = #{groupId}")
    void delete(@Param("groupId") String groupId, @Param("id") String id);
}
