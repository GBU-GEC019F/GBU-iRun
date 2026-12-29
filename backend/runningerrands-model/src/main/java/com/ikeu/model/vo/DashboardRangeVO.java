package com.ikeu.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 管理端仪表盘区间统计 VO。
 *
 * <p>支持自定义日期范围查询，返回交易额、平台净收入、核心指标同环比
 * 以及区间内的每日趋势，用于运营分析与报表导出前的数据核对。
 *
 * @author ikeu
 * @since 2026/12/11
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "管理端仪表盘区间统计VO")
public class DashboardRangeVO implements Serializable {

    @Schema(description = "统计开始日期 yyyy-MM-dd")
    private String startDate;

    @Schema(description = "统计结束日期 yyyy-MM-dd")
    private String endDate;

    @Schema(description = "区间交易额（已完成任务报酬合计）")
    private BigDecimal periodRevenue;

    @Schema(description = "当前平台服务费抽成比例（%）")
    private BigDecimal platformFeeRate;

    @Schema(description = "区间平台服务费净收入")
    private BigDecimal platformNetIncome;

    @Schema(description = "交易额同环比")
    private MetricCompareVO revenueCompare;

    @Schema(description = "新增用户同环比")
    private MetricCompareVO userCompare;

    @Schema(description = "新增任务同环比")
    private MetricCompareVO taskCompare;

    @Schema(description = "完成订单同环比")
    private MetricCompareVO orderCompare;

    @Schema(description = "区间每日交易额趋势")
    private List<AmountTrendPointVO> revenueTrend;

    @Schema(description = "区间每日平台净收入趋势")
    private List<AmountTrendPointVO> platformIncomeTrend;
}
