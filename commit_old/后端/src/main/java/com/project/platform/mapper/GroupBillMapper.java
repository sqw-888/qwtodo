package com.project.platform.mapper;

import com.project.platform.entity.*;
import org.apache.ibatis.annotations.*;
import java.util.List;

public interface GroupBillMapper {
    @Select("SELECT * FROM campus_group_bill WHERE group_id = #{id} ORDER BY version DESC LIMIT 1")
    GroupBill latest(String id);

    @Insert("""
        INSERT INTO campus_group_bill (id, group_id, version, status, actual_amount,
          discount_amount, delivery_fee, receiving_instructions, reconciliation_started)
        VALUES (#{id}, #{groupId}, #{version}, #{status}, #{actualAmount}, #{discountAmount},
          #{deliveryFee}, #{receivingInstructions}, FALSE)
        """)
    void insert(GroupBill bill);

    @Update("UPDATE campus_group_bill SET status = #{status}, reconciliation_started = #{reconciliationStarted} WHERE id = #{id}")
    void update(GroupBill bill);

    @Select("SELECT * FROM campus_group_bill_share WHERE bill_id = #{id} ORDER BY user_id")
    List<GroupBillShare> shares(String id);

    @Insert("""
        INSERT INTO campus_group_bill_share (bill_id, user_id, display_name, items_text, food_amount,
          packaging_amount, discount_share, delivery_share, payable_amount)
        VALUES (#{billId}, #{userId}, #{displayName}, #{itemsText}, #{foodAmount}, #{packagingAmount},
          #{discountShare}, #{deliveryShare}, #{payableAmount})
        """)
    void insertShare(GroupBillShare share);

    @Update("""
        UPDATE campus_group_bill_share SET confirmed_at = #{confirmedAt}, dispute_note = #{disputeNote},
          transfer_marked_at = #{transferMarkedAt}, transfer_note = #{transferNote}, received_at = #{receivedAt}
        WHERE bill_id = #{billId} AND user_id = #{userId}
        """)
    void updateShare(GroupBillShare share);

    @Insert("""
        INSERT INTO campus_group_bill_event (bill_id, bill_version, actor_id, actor_name, target_id, action, note)
        VALUES (#{billId}, #{billVersion}, #{actorId}, #{actorName}, #{targetId}, #{action}, #{note})
        """)
    void insertEvent(GroupBillEvent event);

    @Select("""
        SELECT e.* FROM campus_group_bill_event e JOIN campus_group_bill b ON b.id = e.bill_id
        WHERE b.group_id = #{id} ORDER BY e.id DESC LIMIT 200
        """)
    List<GroupBillEvent> events(String id);
}
