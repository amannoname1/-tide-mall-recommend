package com.tide.recommend.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import java.util.Set;

public interface RecommendationFeedbackMapper {
    @Insert("INSERT IGNORE INTO t_recommend_dismissal (user_id, product_id) VALUES (#{userId}, #{productId})")
    void dismiss(Long userId, Long productId);

    @Select("SELECT product_id FROM t_recommend_dismissal WHERE user_id=#{userId}")
    Set<Long> dismissed(Long userId);
}
