package com.ikeu.server.service.impl;

import com.ikeu.common.constant.MessageConstant;
import com.ikeu.common.constant.StatusConstant;
import com.ikeu.common.exception.BusinessException;
import com.ikeu.common.exception.NotFoundException;
import com.ikeu.model.entity.PaymentIdempotent;
import com.ikeu.model.entity.PlatformRevenue;
import com.ikeu.model.entity.SystemConfig;
import com.ikeu.model.entity.User;
import com.ikeu.server.mapper.PaymentIdempotentMapper;
import com.ikeu.server.mapper.PlatformRevenueMapper;
import com.ikeu.server.mapper.SystemConfigMapper;
import com.ikeu.server.mapper.UserMapper;
import com.ikeu.server.service.PaymentService;
import com.ikeu.server.service.TransactionService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 支付服务实现，处理支付密码验证、任务支付退款、报酬结算、充值和提现等资金操作。
 * @author ikeu
 * @since 2026/05/14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private final UserMapper userMapper;
    private final TransactionService transactionService;
    private final PaymentIdempotentMapper paymentIdempotentMapper;
    private final PasswordEncoder passwordEncoder;
    private final SystemConfigMapper systemConfigMapper;
    private final PlatformRevenueMapper platformRevenueMapper;

    private static final String CONFIG_KEY_MIN_WITHDRAWAL = "order.min_withdrawal";
    private static final String CONFIG_KEY_FEE_RATE = "platform.fee_rate";
    private static final BigDecimal DEFAULT_FEE_RATE = new BigDecimal("5.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final String PAY_TASK_KEY_PREFIX = "PAY:task:";
    private static final String REFUND_TASK_KEY_PREFIX = "REFUND:task:";
    private static final String INCOME_TASK_KEY_PREFIX = "INCOME:task:";
    private static final String RECHARGE_USER_KEY_PREFIX = "RECHARGE:user:";
    private static final String WITHDRAW_USER_KEY_PREFIX = "WITHDRAW:user:";

    /**
     * 幂等校验，利用数据库唯一键约束防止重复处理。
     *
     * <p>向 payment_idempotent 表插入幂等键记录，利用 DuplicateKeyException 判断是否重复。
     * 返回 true 表示首次执行，false 表示重复请求已被幂等拦截。
     *
     * @param key 幂等键（由前缀+业务ID组成）
     * @return true 首次执行，false 重复请求
     */
    private boolean checkIdempotent(String key) {
        PaymentIdempotent record = new PaymentIdempotent();
        record.setIdempotentKey(key);
        record.setCreatedAt(LocalDateTime.now());
        try {
            paymentIdempotentMapper.insert(record);
            return true;
        } catch (DuplicateKeyException e) {
            log.warn("幂等拦截: {}", key);
            return false;
        }
    }

    /**
     * 发布任务时扣减用户余额。
     *
     * <p>校验金额 > 0 → 幂等校验（key=PAY:task:{taskId}）→
     * SELECT FOR UPDATE 行锁查询 → 余额充足检查 → 扣减余额并记录支出流水。
     *
     * @param userId 用户ID
     * @param taskId 任务ID
     * @param amount 支付金额
     */
    @Override
    @Transactional
    public void payForTask(Long userId, Long taskId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(MessageConstant.AMOUNT_MUST_GREATER_THAN_ZERO);
        }
        if (!checkIdempotent(PAY_TASK_KEY_PREFIX + taskId)) return;

        User user = userMapper.selectByIdForUpdate(userId);
        if (user == null) throw new NotFoundException(MessageConstant.USER_NOT_EXIST);
        if (user.getBalance().compareTo(amount) < 0) {
            throw new BusinessException(MessageConstant.BALANCE_NOT_ENOUGH);
        }

        BigDecimal before = user.getBalance();
        BigDecimal after = before.subtract(amount);
        user.setBalance(after);
        userMapper.updateById(user);
        transactionService.recordTransaction(userId, taskId, amount.negate(),
                StatusConstant.TRANSACTION_EXPENSE, before, after);
    }

    /**
     * 取消任务时退款给发布者。
     *
     * <p>校验金额 > 0 → 幂等校验（key=REFUND:task:{taskId}）→
     * SELECT FOR UPDATE → 增加余额并记录退款流水。
     *
     * @param userId 用户ID
     * @param taskId 任务ID
     * @param amount 退款金额
     */
    @Override
    @Transactional
    public void refundForTask(Long userId, Long taskId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(MessageConstant.AMOUNT_MUST_GREATER_THAN_ZERO);
        }
        if (!checkIdempotent(REFUND_TASK_KEY_PREFIX + taskId)) return;

        User user = userMapper.selectByIdForUpdate(userId);
        if (user == null) throw new NotFoundException(MessageConstant.USER_NOT_EXIST);

        BigDecimal before = user.getBalance();
        BigDecimal after = before.add(amount);
        user.setBalance(after);
        userMapper.updateById(user);
        transactionService.recordTransaction(userId, taskId, amount,
                StatusConstant.TRANSACTION_REFUND, before, after);
    }

    /**
     * 任务完成时结算报酬给跑腿员，按平台费率扣除服务费后入账。
     *
     * <p>校验金额 > 0 → 幂等校验（key=INCOME:task:{taskId}:runner:{runnerId}）→
     * 读取 {@code platform.fee_rate} 计算服务费（报酬 × 费率，保留两位小数）→
     * SELECT FOR UPDATE → 增加跑腿员净收入余额并记录收入流水 →
     * 服务费大于 0 时写入 platform_revenue 平台收入表 → 返回 true。
     * 幂等拦截时返回 false，调用方据此决定是否更新统计。
     *
     * <p>服务费从跑腿员报酬中扣除，发布者支付与退款金额仍为任务报酬全额，
     * 因此取消/超时退款逻辑无需调整。
     *
     * @param runnerId 跑腿员ID
     * @param taskId 任务ID
     * @param amount 任务报酬总额（计费基数）
     * @return true 首次支付，false 幂等拦截
     */
    @Override
    @Transactional
    public boolean payToRunner(Long runnerId, Long taskId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(MessageConstant.AMOUNT_MUST_GREATER_THAN_ZERO);
        }
        if (!checkIdempotent(INCOME_TASK_KEY_PREFIX + taskId + ":runner:" + runnerId)) return false;

        BigDecimal feeRate = loadFeeRate();
        BigDecimal platformFee = amount.multiply(feeRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        if (platformFee.compareTo(amount) > 0) {
            platformFee = amount;
        }
        BigDecimal netIncome = amount.subtract(platformFee);

        User runner = userMapper.selectByIdForUpdate(runnerId);
        if (runner == null) throw new NotFoundException(MessageConstant.USER_NOT_EXIST);

        BigDecimal before = runner.getBalance();
        BigDecimal after = before.add(netIncome);
        runner.setBalance(after);
        userMapper.updateById(runner);
        transactionService.recordTransaction(runnerId, taskId, netIncome,
                StatusConstant.TRANSACTION_INCOME, before, after);

        if (platformFee.compareTo(BigDecimal.ZERO) > 0) {
            PlatformRevenue revenue = PlatformRevenue.builder()
                    .taskId(taskId).runnerId(runnerId)
                    .baseAmount(amount).feeRate(feeRate).amount(platformFee)
                    .createdAt(LocalDateTime.now()).build();
            platformRevenueMapper.insert(revenue);
        }
        log.info("配送员 {} 完成任务 {}，报酬 {} 元，平台服务费 {} 元，实际入账 {} 元",
                runnerId, taskId, amount, platformFee, netIncome);
        return true;
    }

    /**
     * 用户充值，使用1秒窗口幂等 + SELECT FOR UPDATE 防止重复提交。
     *
     * <p>幂等键格式为 {@code RECHARGE:user:{userId}:{unixTimestampSecond}}，
     * 利用当前秒级时间戳作为窗口，同一秒内的重复请求会被数据库唯一约束拦截。
     * 通过 SELECT FOR UPDATE 行锁读取用户余额，避免并发充值导致数据不一致。
     *
     * @param userId 用户 ID
     * @param amount 充值金额，必须大于 0
     * @throws BusinessException 金额不合法时抛出
     * @throws NotFoundException 用户不存在时抛出
     */
    @Override
    @Transactional
    public void recharge(Long userId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(MessageConstant.AMOUNT_MUST_GREATER_THAN_ZERO);
        }
        if (!checkIdempotent(RECHARGE_USER_KEY_PREFIX + userId + ":" + (System.currentTimeMillis() / 1000))) return;

        User user = userMapper.selectByIdForUpdate(userId);
        if (user == null) throw new NotFoundException(MessageConstant.USER_NOT_EXIST);

        BigDecimal before = user.getBalance();
        BigDecimal after = before.add(amount);
        user.setBalance(after);
        userMapper.updateById(user);
        transactionService.recordTransaction(userId, null, amount,
                StatusConstant.TRANSACTION_RECHARGE, before, after);
        log.info("用户 {} 充值 {} 元", userId, amount);
    }

    /**
     * 用户提现，使用1秒窗口幂等 + SELECT FOR UPDATE，校验余额充足。
     *
     * <p>幂等键格式为 {@code WITHDRAW:user:{userId}:{unixTimestampSecond}}，
     * 利用当前秒级时间戳作为窗口防止重复提交。通过 SELECT FOR UPDATE 行锁读取用户余额，
     * 校验余额充足后扣减并记录提现流水。
     *
     * @param userId 用户 ID
     * @param amount 提现金额，必须大于 0
     * @throws BusinessException 金额不合法或余额不足时抛出
     * @throws NotFoundException 用户不存在时抛出
     */
    @Override
    @Transactional
    public void withdraw(Long userId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(MessageConstant.AMOUNT_MUST_GREATER_THAN_ZERO);
        }
        BigDecimal minWithdrawal = loadMinWithdrawal();
        if (amount.compareTo(minWithdrawal) < 0) {
            throw new BusinessException(MessageConstant.WITHDRAW_AMOUNT_TOO_LOW + "，最低提现" + minWithdrawal + "元");
        }
        if (!checkIdempotent(WITHDRAW_USER_KEY_PREFIX + userId + ":" + (System.currentTimeMillis() / 1000))) return;

        User user = userMapper.selectByIdForUpdate(userId);
        if (user == null) throw new NotFoundException(MessageConstant.USER_NOT_EXIST);
        if (user.getBalance().compareTo(amount) < 0) {
            throw new BusinessException(MessageConstant.BALANCE_NOT_ENOUGH);
        }

        BigDecimal before = user.getBalance();
        BigDecimal after = before.subtract(amount);
        user.setBalance(after);
        userMapper.updateById(user);
        transactionService.recordTransaction(userId, null, amount.negate(),
                StatusConstant.TRANSACTION_WITHDRAW, before, after);
        log.info("用户 {} 提现 {} 元", userId, amount);
    }

    /** 从系统配置表读取最低提现金额，读取失败或值 ≤ 0 时使用默认值 10。 */
    private BigDecimal loadMinWithdrawal() {
        try {
            SystemConfig config = systemConfigMapper.selectOne(
                    new LambdaQueryWrapper<SystemConfig>().eq(SystemConfig::getConfigKey, CONFIG_KEY_MIN_WITHDRAWAL));
            if (config != null && config.getConfigValue() != null) {
                BigDecimal min = new BigDecimal(config.getConfigValue());
                if (min.compareTo(BigDecimal.ZERO) > 0) {
                    return min;
                }
                log.warn("配置 order.min_withdrawal 值 {} 无效（必须 > 0），使用默认值 10 元", min);
            }
        } catch (Exception e) {
            log.warn("读取 order.min_withdrawal 配置失败，使用默认值 10 元", e);
        }
        return BigDecimal.TEN;
    }

    /**
     * 从系统配置表读取平台服务费抽成比例（%）。
     *
     * <p>仅接受 0~100 之间的值，配置缺失、解析失败或越界时使用默认值 5%。
     *
     * @return 抽成比例（百分比）
     */
    private BigDecimal loadFeeRate() {
        try {
            SystemConfig config = systemConfigMapper.selectOne(
                    new LambdaQueryWrapper<SystemConfig>().eq(SystemConfig::getConfigKey, CONFIG_KEY_FEE_RATE));
            if (config != null && config.getConfigValue() != null) {
                BigDecimal rate = new BigDecimal(config.getConfigValue());
                if (rate.compareTo(BigDecimal.ZERO) >= 0 && rate.compareTo(HUNDRED) <= 0) {
                    return rate;
                }
                log.warn("配置 platform.fee_rate 值 {} 无效（必须 0~100），使用默认值 {}%", rate, DEFAULT_FEE_RATE);
            }
        } catch (Exception e) {
            log.warn("读取 platform.fee_rate 配置失败，使用默认值 {}%", DEFAULT_FEE_RATE, e);
        }
        return DEFAULT_FEE_RATE;
    }

    /**
     * 验证支付密码。
     *
     * <p>校验支付密码非空 → 用户存在 → 已设置支付密码 → BCrypt 密码匹配。
     * 任一条件不满足抛出对应的业务异常。此为只读校验，不修改任何数据。
     *
     * @param userId 用户 ID
     * @param rawPassword 原始支付密码（明文）
     * @throws BusinessException 密码为空、未设置支付密码或密码错误时抛出
     * @throws NotFoundException 用户不存在时抛出
     */
    @Override
    public void verifyPayPassword(Long userId, String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new BusinessException(MessageConstant.PAY_PASSWORD_CANNOT_BE_NULL);
        }
        User user = userMapper.selectById(userId);
        if (user == null) throw new NotFoundException(MessageConstant.USER_NOT_EXIST);
        if (user.getPayPassword() == null) {
            throw new BusinessException(MessageConstant.PAY_PASSWORD_NOT_SET);
        }
        if (!passwordEncoder.matches(rawPassword, user.getPayPassword())) {
            throw new BusinessException(MessageConstant.PAY_PASSWORD_ERROR);
        }
    }
}
