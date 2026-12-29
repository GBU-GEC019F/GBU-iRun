package com.ikeu.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 平台服务费收入实体类，映射 platform_revenue 表。
 *
 * <p>订单完成结算时，按系统配置的抽成比例从任务报酬中扣除平台服务费，
 * 每个任务仅生成一条收入记录，用于管理端统计平台净收入。
 *
 * @author ikeu
 * @since 2026/12/11
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("platform_revenue")
public class PlatformRevenue implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联的任务ID（唯一，防止重复入账） */
    @TableField("task_id")
    private Long taskId;

    /** 关联的跑腿员用户ID */
    @TableField("runner_id")
    private Long runnerId;

    /** 计费基数（任务报酬） */
    @TableField("base_amount")
    private BigDecimal baseAmount;

    /** 结算时使用的抽成比例（%） */
    @TableField("fee_rate")
    private BigDecimal feeRate;

    /** 平台服务费金额 */
    @TableField("amount")
    private BigDecimal amount;

    /** 创建时间 */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
