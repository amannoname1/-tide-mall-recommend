package com.tide.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tide.common.entity.UserBehavior;
import org.apache.ibatis.annotations.Mapper;

/**
 * 用户行为 Mapper。
 *
 * <p>社区互动（发帖/点赞）也写入这张表，作为推荐算法的输入之一，
 * 让"内容互动"能和"浏览/收藏/购买"一起喂给 ItemCF。
 */
@Mapper
public interface UserBehaviorMapper extends BaseMapper<UserBehavior> {
}