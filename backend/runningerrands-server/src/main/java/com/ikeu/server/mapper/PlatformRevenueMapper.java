package com.ikeu.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ikeu.model.entity.PlatformRevenue;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 平台服务费收入 Mapper，提供基础 CRUD 与按时间区间聚合查询。
 *
 * @author ikeu
 * @since 2026/12/11
 */
@Mapper
public interface PlatformRevenueMapper extends BaseMapper<PlatformRevenue> {

    /**
     * 统计指定时间区间内的平台服务费收入总额。
     *
     * @param start 起始时间（含）
     * @param end   结束时间（不含）
     * @return 服务费总额，无记录时返回 0
     */
    @Select("SELECT COALESCE(SUM(amount), 0) FROM platform_revenue " +
            "WHERE created_at >= #{start} AND created_at < #{end}")
    BigDecimal sumAmountBetween(@Param("start") LocalDateTime start,
                                @Param("end") LocalDateTime end);

    /**
     * 按日统计指定时间区间内的平台服务费收入。
     *
     * @param start 起始时间（含）
     * @param end   结束时间（不含）
     * @return 每行包含 date（日期）和 value（金额）的 Map 列表
     */
    @Select("SELECT DATE(created_at) AS date, COALESCE(SUM(amount), 0) AS value " +
            "FROM platform_revenue WHERE created_at >= #{start} AND created_at < #{end} " +
            "GROUP BY DATE(created_at) ORDER BY date")
    List<Map<String, Object>> sumAmountPerDayBetween(@Param("start") LocalDateTime start,
                                                     @Param("end") LocalDateTime end);
}
