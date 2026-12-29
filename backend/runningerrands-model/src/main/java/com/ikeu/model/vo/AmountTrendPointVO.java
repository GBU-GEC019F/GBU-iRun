package com.ikeu.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 金额趋势数据点 VO，value 使用 BigDecimal 保留分精度。
 *
 * <p>用于交易额、平台服务费等金额类趋势，避免 {@link TrendPointVO}
 * 的 Long 类型在统计小额服务费时丢失小数。
 *
 * @author ikeu
 * @since 2026/12/11
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "金额趋势数据点VO")
public class AmountTrendPointVO implements Serializable {

    @Schema(description = "日期")
    private String date;

    @Schema(description = "金额")
    private BigDecimal value;
}
