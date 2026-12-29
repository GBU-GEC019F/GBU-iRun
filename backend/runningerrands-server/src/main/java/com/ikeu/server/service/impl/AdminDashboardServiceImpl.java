package com.ikeu.server.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ikeu.common.constant.RedisConstant;
import com.ikeu.common.constant.StatusConstant;
import com.ikeu.common.exception.ParamErrorException;
import com.ikeu.model.entity.RunnerProfile;
import com.ikeu.model.entity.SystemConfig;
import com.ikeu.model.entity.Task;
import com.ikeu.model.entity.TaskOrder;
import com.ikeu.model.entity.User;
import com.ikeu.model.vo.AmountTrendPointVO;
import com.ikeu.model.vo.CategoryPieVO;
import com.ikeu.model.vo.DashboardRangeVO;
import com.ikeu.model.vo.DashboardVO;
import com.ikeu.model.vo.MetricCompareVO;
import com.ikeu.model.vo.TrendPointVO;
import com.ikeu.server.mapper.PlatformRevenueMapper;
import com.ikeu.server.mapper.RunnerProfileMapper;
import com.ikeu.server.mapper.SystemConfigMapper;
import com.ikeu.server.mapper.TaskMapper;
import com.ikeu.server.mapper.TaskOrderMapper;
import com.ikeu.server.mapper.UserMapper;
import com.ikeu.server.service.AdminDashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 管理端仪表盘服务实现，按统计维度拆分为独立缓存方法。
 * @author ikeu
 * @since 2026/06/11
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminDashboardServiceImpl implements AdminDashboardService {

    private final UserMapper userMapper;
    private final TaskMapper taskMapper;
    private final TaskOrderMapper taskOrderMapper;
    private final RunnerProfileMapper runnerProfileMapper;
    private final PlatformRevenueMapper platformRevenueMapper;
    private final SystemConfigMapper systemConfigMapper;

    private static final String CONFIG_KEY_FEE_RATE = "platform.fee_rate";
    private static final BigDecimal DEFAULT_FEE_RATE = new BigDecimal("5.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private static final Map<String, String> TYPE_LABEL_MAP = Map.ofEntries(
            Map.entry("代取快递", "代取快递"), Map.entry("daiqukuaidi", "代取快递"),
            Map.entry("代拿餐食", "代拿餐食"), Map.entry("dana canshi", "代拿餐食"),
            Map.entry("校内代办", "校内代办"), Map.entry("xiaonei daiban", "校内代办"),
            Map.entry("代购物品", "代购物品"), Map.entry("daigou wupin", "代购物品"),
            Map.entry("通用代办", "通用代办"), Map.entry("tongyong daiban", "通用代办"));

    /**
     * 统计卡片摘要：用户/任务/订单总数、认证/在线跑腿员数、今日新增/完成量、今日交易额。
     *
     * <p>全部从数据库 COUNT 或 SUM 查询，今日维度以当天 00:00 为起始；已完成订单的
     * 交易额汇总自 {@code taskMapper.sumRewardByStatusSince()}。结果缓存 3 分钟，
     * 涉及写操作（订单/任务/用户/跑腿员变更）通过 {@code @CacheEvict(allEntries = true)} 清除。
     *
     * @return 仪表盘统计摘要 VO，含 10 项统计指标
     */
    @Override
    @Cacheable(value = RedisConstant.CACHE_DASHBOARD, key = "'summary'")
    public DashboardVO getDashboardSummary() {
        Long userCount = userMapper.selectCount(null);
        Long taskCount = taskMapper.selectCount(null);
        Long orderCount = taskOrderMapper.selectCount(null);
        Long runnerCount = runnerProfileMapper.selectCount(
                new LambdaQueryWrapper<RunnerProfile>().eq(RunnerProfile::getVerifyStatus, StatusConstant.CERTIFY_APPROVED));
        Long onlineRunnerCount = runnerProfileMapper.selectCount(
                new LambdaQueryWrapper<RunnerProfile>().eq(RunnerProfile::getIsOnline, 1));

        LocalDateTime todayStart = LocalDateTime.of(LocalDate.now(), LocalTime.MIN);

        Long todayNewUsers = userMapper.selectCount(
                new LambdaQueryWrapper<User>().ge(User::getCreatedAt, todayStart));
        Long todayNewTasks = taskMapper.selectCount(
                new LambdaQueryWrapper<Task>().ge(Task::getCreatedAt, todayStart));
        Long todayCompletedOrders = taskOrderMapper.selectCount(
                new LambdaQueryWrapper<TaskOrder>().eq(TaskOrder::getStatus, StatusConstant.ORDER_COMPLETED)
                        .ge(TaskOrder::getConfirmTime, todayStart));

        BigDecimal todayRevenue = taskMapper.sumRewardByStatusSince(StatusConstant.TASK_COMPLETED, todayStart);
        BigDecimal todayPlatformIncome = nvl(platformRevenueMapper.sumAmountBetween(
                todayStart, todayStart.plusDays(1)));

        return DashboardVO.builder()
                .userCount(userCount).taskCount(taskCount)
                .orderCount(orderCount).runnerCount(runnerCount)
                .onlineRunnerCount(onlineRunnerCount)
                .todayRevenue(todayRevenue).todayNewUsers(todayNewUsers)
                .todayNewTasks(todayNewTasks).todayCompletedOrders(todayCompletedOrders)
                .platformFeeRate(loadFeeRate()).todayPlatformIncome(todayPlatformIncome)
                .build();
    }

    /**
     * 近 7 天新增用户趋势，逐日统计 {@code created_at} 落入当天的用户数，补零填充无数据日期。
     *
     * <p>从当天往前推 6 天共 7 天，每一天独立 COUNT；无新增的日期返回 0。
     * 日期格式为 "MM-dd"。结果单独缓存 3 分钟。
     *
     * @return 包含 7 个日期-数量点的趋势列表
     */
    @Override
    @Cacheable(value = RedisConstant.CACHE_DASHBOARD, key = "'userTrend'")
    public List<TrendPointVO> getUserTrend() {
        LocalDateTime sevenDaysAgo = LocalDateTime.of(LocalDate.now().minusDays(6), LocalTime.MIN);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        List<TrendPointVO> result = new ArrayList<>();
        LocalDate cursor = sevenDaysAgo.toLocalDate();
        LocalDate today = LocalDate.now();
        while (!cursor.isAfter(today)) {
            LocalDateTime dayStart = cursor.atStartOfDay();
            LocalDateTime dayEnd = cursor.plusDays(1).atStartOfDay();
            Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .ge(User::getCreatedAt, dayStart).lt(User::getCreatedAt, dayEnd));
            result.add(TrendPointVO.builder().date(cursor.format(fmt)).value(count).build());
            cursor = cursor.plusDays(1);
        }
        return result;
    }

    /**
     * 近 7 天收入趋势，调用 {@code taskMapper.sumRewardPerDay()} 聚合已完成任务报酬，补零填充。
     *
     * <p>从当天往前推 6 天共 7 天，按日分组 SUM {@code reward}；无收入的日期返回 0。
     * 日期格式为 "MM-dd"。结果单独缓存 3 分钟。
     *
     * @return 包含 7 个日期-金额点的趋势列表
     */
    @Override
    @Cacheable(value = RedisConstant.CACHE_DASHBOARD, key = "'revenueTrend'")
    public List<TrendPointVO> getRevenueTrend() {
        LocalDateTime sevenDaysAgo = LocalDateTime.of(LocalDate.now().minusDays(6), LocalTime.MIN);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        List<Map<String, Object>> rows = taskMapper.sumRewardPerDay(StatusConstant.TASK_COMPLETED, sevenDaysAgo);
        Map<String, BigDecimal> dateSum = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            String date = row.get("date").toString();
            BigDecimal val = row.get("value") != null ? new BigDecimal(row.get("value").toString()) : BigDecimal.ZERO;
            dateSum.put(date, val);
        }
        List<TrendPointVO> result = new ArrayList<>();
        LocalDate cursor = sevenDaysAgo.toLocalDate();
        LocalDate today = LocalDate.now();
        while (!cursor.isAfter(today)) {
            String key = cursor.toString();
            Long value = dateSum.containsKey(key) ? dateSum.get(key).longValue() : 0L;
            result.add(TrendPointVO.builder().date(cursor.format(fmt)).value(value).build());
            cursor = cursor.plusDays(1);
        }
        return result;
    }

    /**
     * 任务分类占比，调用 {@code taskMapper.countTasksByType()} 按类型分组统计。
     *
     * <p>统计所有任务（不区分状态）按 {@code type} 字段分组 COUNT，
     * 用于管理端饼图展示任务分布情况。结果单独缓存 3 分钟。
     *
     * @return 任务类型-数量列表，每项包含分类名称和数量
     */
    @Override
    @Cacheable(value = RedisConstant.CACHE_DASHBOARD, key = "'taskCategories'")
    public List<CategoryPieVO> getTaskCategories() {
        List<Map<String, Object>> rows = taskMapper.countTasksByType();
        // 按中文标签聚合，兜底未识别 type 避免英文 code 暴露到前端
        Map<String, Long> grouped = new LinkedHashMap<>();
        for (String label : List.of("代取快递", "代拿餐食", "校内代办", "代购物品", "通用代办")) {
            grouped.put(label, 0L);
        }
        for (Map<String, Object> row : rows) {
            String raw = row.get("name") != null ? row.get("name").toString() : "";
            Long value = row.get("value") != null ? Long.parseLong(row.get("value").toString()) : 0L;
            String label = TYPE_LABEL_MAP.getOrDefault(raw, raw);
            grouped.merge(label, value, Long::sum);
        }
        return grouped.entrySet().stream()
                .map(e -> CategoryPieVO.builder().name(e.getKey()).value(e.getValue()).build())
                .collect(Collectors.toList());
    }

    /**
     * 订单状态分布，遍历 1~5 状态值统计各状态未删除订单数。
     *
     * <p>固化的状态标签依次为：待取货、配送中、待确认、已完成、已取消。
     * 仅统计 {@code is_deleted = 0} 的有效订单，用于管理端饼图展示。
     * 结果单独缓存 3 分钟。
     *
     * @return 订单状态-数量列表，每项包含状态名称和数量
     */
    @Override
    @Cacheable(value = RedisConstant.CACHE_DASHBOARD, key = "'orderStatusDistribution'")
    public List<CategoryPieVO> getOrderStatusDistribution() {
        String[] labels = {"待取货", "配送中", "待确认", "已完成", "已取消"};
        List<CategoryPieVO> result = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            Long count = taskOrderMapper.selectCount(
                    new LambdaQueryWrapper<TaskOrder>().eq(TaskOrder::getStatus, i)
                            .eq(TaskOrder::getIsDeleted, 0));
            result.add(CategoryPieVO.builder().name(labels[i - 1]).value(count).build());
        }
        return result;
    }

    /**
     * 按自定义日期区间统计运营指标。
     *
     * <p>区间长度上限 366 天。交易额与完成订单按订单确认时间归属，
     * 新增用户/任务按创建时间归属；环比对比上一个等长区间，
     * 同比对比去年同期；平台净收入来自 platform_revenue 结算记录。
     *
     * @param start 开始日期（含）
     * @param end   结束日期（含）
     * @return 区间统计 VO
     */
    @Override
    public DashboardRangeVO getDashboardRange(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            throw new ParamErrorException("请选择统计日期范围");
        }
        if (start.isAfter(end)) {
            throw new ParamErrorException("开始日期不能晚于结束日期");
        }
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > 366) {
            throw new ParamErrorException("统计区间不能超过 366 天");
        }

        LocalDateTime startTime = start.atStartOfDay();
        LocalDateTime endTime = end.plusDays(1).atStartOfDay();
        LocalDate prevStart = start.minusDays(days);
        LocalDate prevEnd = start.minusDays(1);
        LocalDate lastYearStart = start.minusYears(1);
        LocalDate lastYearEnd = end.minusYears(1);

        BigDecimal periodRevenue = nvl(taskMapper.sumRewardBetween(
                StatusConstant.TASK_COMPLETED, startTime, endTime));
        BigDecimal platformNetIncome = nvl(platformRevenueMapper.sumAmountBetween(startTime, endTime));

        MetricCompareVO revenueCompare = buildCompare(
                periodRevenue,
                nvl(taskMapper.sumRewardBetween(StatusConstant.TASK_COMPLETED,
                        prevStart.atStartOfDay(), prevEnd.plusDays(1).atStartOfDay())),
                nvl(taskMapper.sumRewardBetween(StatusConstant.TASK_COMPLETED,
                        lastYearStart.atStartOfDay(), lastYearEnd.plusDays(1).atStartOfDay())));

        MetricCompareVO userCompare = buildCompare(
                countUsers(startTime, endTime),
                countUsers(prevStart.atStartOfDay(), prevEnd.plusDays(1).atStartOfDay()),
                countUsers(lastYearStart.atStartOfDay(), lastYearEnd.plusDays(1).atStartOfDay()));

        MetricCompareVO taskCompare = buildCompare(
                countTasks(startTime, endTime),
                countTasks(prevStart.atStartOfDay(), prevEnd.plusDays(1).atStartOfDay()),
                countTasks(lastYearStart.atStartOfDay(), lastYearEnd.plusDays(1).atStartOfDay()));

        MetricCompareVO orderCompare = buildCompare(
                countCompletedOrders(startTime, endTime),
                countCompletedOrders(prevStart.atStartOfDay(), prevEnd.plusDays(1).atStartOfDay()),
                countCompletedOrders(lastYearStart.atStartOfDay(), lastYearEnd.plusDays(1).atStartOfDay()));

        return DashboardRangeVO.builder()
                .startDate(start.toString()).endDate(end.toString())
                .periodRevenue(periodRevenue)
                .platformFeeRate(loadFeeRate()).platformNetIncome(platformNetIncome)
                .revenueCompare(revenueCompare).userCompare(userCompare)
                .taskCompare(taskCompare).orderCompare(orderCompare)
                .revenueTrend(buildAmountTrend(start, end, taskMapper.sumRewardPerDayBetween(
                        StatusConstant.TASK_COMPLETED, startTime, endTime)))
                .platformIncomeTrend(buildAmountTrend(start, end,
                        platformRevenueMapper.sumAmountPerDayBetween(startTime, endTime)))
                .build();
    }

    /** 统计区间内新增用户数。 */
    private BigDecimal countUsers(LocalDateTime start, LocalDateTime end) {
        return BigDecimal.valueOf(userMapper.selectCount(
                new LambdaQueryWrapper<User>().ge(User::getCreatedAt, start).lt(User::getCreatedAt, end)));
    }

    /** 统计区间内新增任务数。 */
    private BigDecimal countTasks(LocalDateTime start, LocalDateTime end) {
        return BigDecimal.valueOf(taskMapper.selectCount(
                new LambdaQueryWrapper<Task>().ge(Task::getCreatedAt, start).lt(Task::getCreatedAt, end)));
    }

    /** 统计区间内完成订单数（按确认时间归属）。 */
    private BigDecimal countCompletedOrders(LocalDateTime start, LocalDateTime end) {
        return BigDecimal.valueOf(taskOrderMapper.selectCount(
                new LambdaQueryWrapper<TaskOrder>()
                        .eq(TaskOrder::getStatus, StatusConstant.ORDER_COMPLETED)
                        .ge(TaskOrder::getConfirmTime, start).lt(TaskOrder::getConfirmTime, end)));
    }

    /**
     * 构建同环比对比对象，基数为 0 时增长率返回 null，避免除零或无意义百分比。
     */
    private MetricCompareVO buildCompare(BigDecimal current, BigDecimal previous, BigDecimal lastYear) {
        return MetricCompareVO.builder()
                .current(current).previous(previous).lastYear(lastYear)
                .chainRate(growthRate(current, previous))
                .yearRate(growthRate(current, lastYear))
                .build();
    }

    /** 计算增长率（%），保留两位小数；基数为 0 时返回 null。 */
    private BigDecimal growthRate(BigDecimal current, BigDecimal base) {
        if (base == null || base.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return current.subtract(base).multiply(HUNDRED).divide(base, 2, RoundingMode.HALF_UP);
    }

    /** 将按日聚合结果补零填充为连续日期序列。 */
    private List<AmountTrendPointVO> buildAmountTrend(LocalDate start, LocalDate end,
                                                      List<Map<String, Object>> rows) {
        Map<String, BigDecimal> dateSum = new HashMap<>();
        for (Map<String, Object> row : rows) {
            if (row.get("date") == null) continue;
            BigDecimal value = row.get("value") != null
                    ? new BigDecimal(row.get("value").toString()) : BigDecimal.ZERO;
            dateSum.put(row.get("date").toString(), value);
        }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM-dd");
        List<AmountTrendPointVO> result = new ArrayList<>();
        LocalDate cursor = start;
        while (!cursor.isAfter(end)) {
            result.add(AmountTrendPointVO.builder()
                    .date(cursor.format(fmt))
                    .value(dateSum.getOrDefault(cursor.toString(), BigDecimal.ZERO))
                    .build());
            cursor = cursor.plusDays(1);
        }
        return result;
    }

    /** 金额空值兜底为 0。 */
    private BigDecimal nvl(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }

    /**
     * 读取平台服务费抽成比例（%），配置缺失或越界时使用默认 5%。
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
}
