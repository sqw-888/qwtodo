package com.project.platform.mapper;

import com.project.platform.entity.GroupCollection;
import org.apache.ibatis.annotations.*;

public interface GroupCollectionMapper {
    @Select("SELECT group_id, image_png, updated_at FROM campus_group_collection WHERE group_id = #{id}") GroupCollection find(String id);
    @Insert("INSERT INTO campus_group_collection (group_id, image_png) VALUES (#{groupId}, #{imagePng}) ON DUPLICATE KEY UPDATE image_png = VALUES(image_png), updated_at = CURRENT_TIMESTAMP")
    void save(GroupCollection collection);
    @Delete("DELETE FROM campus_group_collection WHERE group_id = #{id}") void delete(String id);
}
