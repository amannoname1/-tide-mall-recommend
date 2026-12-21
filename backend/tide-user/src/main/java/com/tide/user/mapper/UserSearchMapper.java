package com.tide.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户搜索 Mapper。
 *
 * <p>用于"添加好友"场景：按用户名 / 昵称模糊搜索其他用户。
 * 出于隐私与性能考虑：
 * <ul>
 *   <li>只返回 id / username / nickname / avatar 等非敏感字段，
 *       不返回 password、phone、balance；</li>
 *   <li>排除自己；</li>
 *   <li>限制返回条数（默认 10）。</li>
 * </ul>
 */
@Mapper
public interface UserSearchMapper extends BaseMapper<User> {

    /**
     * 按关键字搜索用户（用户名或昵称包含关键字）
     */
    @Select("""
            SELECT id, username, nickname, avatar, role
            FROM t_user
            WHERE id <> #{excludeUserId}
              AND (username LIKE CONCAT('%', #{keyword}, '%')
                OR nickname LIKE CONCAT('%', #{keyword}, '%'))
            ORDER BY
              -- 精确匹配用户名排最前，其次前缀匹配，最后模糊匹配
              CASE WHEN username = #{keyword} THEN 0
                   WHEN username LIKE CONCAT(#{keyword}, '%') THEN 1
                   ELSE 2 END,
              id
            LIMIT #{limit}
            """)
    List<User> searchUsers(@Param("excludeUserId") Long excludeUserId,
                           @Param("keyword") String keyword,
                           @Param("limit") int limit);
}