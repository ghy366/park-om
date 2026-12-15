package com.park.om.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.park.om.entity.NotificationMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface NotificationMapper extends BaseMapper<NotificationMessage> {

    @Select("SELECT COUNT(*) FROM notification_message WHERE user_id = #{userId} AND is_read = 0 AND deleted = 0")
    int countUnread(@Param("userId") Long userId);

    /** 条件更新：只能把「自己的未读消息」标为已读 */
    @Update("UPDATE notification_message SET is_read = 1, read_time = NOW() "
            + "WHERE id = #{id} AND user_id = #{userId} AND is_read = 0 AND deleted = 0")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE notification_message SET is_read = 1, read_time = NOW() "
            + "WHERE user_id = #{userId} AND is_read = 0 AND deleted = 0")
    int markAllRead(@Param("userId") Long userId);

    /** 断线重连补拉：按 ID 增量取未读消息 */
    @Select("SELECT * FROM notification_message WHERE user_id = #{userId} AND deleted = 0 "
            + "AND id > #{lastId} ORDER BY id LIMIT 100")
    List<NotificationMessage> selectAfter(@Param("userId") Long userId, @Param("lastId") Long lastId);
}
