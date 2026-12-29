package com.ikeu.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 指标对比 VO，承载当前周期、上一周期、去年同期及同环比增长率。
 *
 * <p>链式增长率（chainRate）= (本期 - 上期) / 上期 × 100%；
 * 同比率（yearRate）= (本期 - 去年同期) / 去年同期 × 100%。
 * 基数为 0 且本期非 0 时增长率无意义，返回 null，前端显示为“--”。
 *
 * @author ikeu
 * @since 2026/12/11
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "指标对比VO")
public class MetricCompareVO implements Serializable {

    @Schema(description = "本期值")
    private BigDecimal current;

    @Schema(description = "上一周期值")
    private BigDecimal previous;

    @Schema(description = "去年同期值")
    private BigDecimal lastYear;

    @Schema(description = "环比增长率（%），基数为0时为null")
    private BigDecimal chainRate;

    @Schema(description = "同比增长率（%），基数为0时为null")
    private BigDecimal yearRate;
}
