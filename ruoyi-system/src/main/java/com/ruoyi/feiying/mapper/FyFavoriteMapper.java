package com.ruoyi.feiying.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.ruoyi.feiying.domain.FyFavorite;

/**
 * 收藏Mapper接口
 *
 * @author feiying
 */
public interface FyFavoriteMapper
{
    /**
     * 查询会员某一类型的收藏目标ID
     */
    public List<Long> selectTargetIds(@Param("memberId") Long memberId, @Param("targetType") String targetType);

    /**
     * 查询单条收藏
     */
    public FyFavorite selectFavorite(@Param("memberId") Long memberId, @Param("targetType") String targetType,
            @Param("targetId") Long targetId);

    /**
     * 新增收藏
     */
    public int insertFavorite(FyFavorite favorite);

    /**
     * 取消收藏
     */
    public int deleteFavorite(@Param("memberId") Long memberId, @Param("targetType") String targetType,
            @Param("targetId") Long targetId);
}
