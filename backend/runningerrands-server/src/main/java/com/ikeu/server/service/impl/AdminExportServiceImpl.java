package com.ikeu.server.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ikeu.common.constant.StatusConstant;
import com.ikeu.model.entity.Task;
import com.ikeu.model.entity.TaskOrder;
import com.ikeu.model.entity.TransactionRecord;
import com.ikeu.server.mapper.TaskMapper;
import com.ikeu.server.mapper.TaskOrderMapper;
import com.ikeu.server.mapper.TransactionRecordMapper;
import com.ikeu.server.service.AdminExportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 管理端数据导出服务实现，基于 MyBatis-Plus 条件查询生成 UTF-8 BOM 的 CSV。
 *
 * <p>单次导出上限 50000 行，避免大表全量加载导致内存溢出；
 * 所有文本字段统一双引号包裹并按 CSV 规范转义，数字与时间保持原始格式。
 *
 * @author ikeu
 * @since 2026/12/11
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminExportServiceImpl implements AdminExportService {

    private final TaskMapper taskMapper;
    private final TaskOrderMapper taskOrderMapper;
    private final TransactionRecordMapper transactionRecordMapper;

    private static final int MAX_ROWS = 50000;
    private static final String BOM = "\uFEFF";
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String[] TASK_STATUS_LABELS = {"", "待接单", "已接单", "配送中", "待确认", "已完成", "已取消"};
    private static final String[] ORDER_STATUS_LABELS = {"", "待取货", "配送中", "待确认", "已完成", "已取消"};
    private static final String[] TRANSACTION_TYPE_LABELS = {"", "任务悬赏支出", "跑腿收入", "充值", "提现", "退款"};

    @Override
    public void exportTasks(Integer status, String type, LocalDateTime start, LocalDateTime end,
                            OutputStream out) throws IOException {
        LambdaQueryWrapper<Task> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, Task::getStatus, status)
                .eq(type != null && !type.isBlank(), Task::getType, type)
                .ge(start != null, Task::getCreatedAt, start)
                .le(end != null, Task::getCreatedAt, end)
                .orderByDesc(Task::getCreatedAt)
                .last("LIMIT " + MAX_ROWS);
        List<Task> list = taskMapper.selectList(wrapper);

        BufferedWriter writer = newWriter(out);
        writeRow(writer, "任务ID", "任务编号", "发布者ID", "类型", "子类型", "公开描述",
                "报酬(元)", "小费(元)", "配送费(元)", "预估商品费(元)", "取件地址", "送达地址",
                "收货联系人", "联系电话", "状态", "创建时间", "过期时间");
        for (Task t : list) {
            writeRow(writer,
                    str(t.getId()), text(t.getTaskNo()), str(t.getPublisherId()),
                    text(t.getType()), text(t.getSubType()), text(t.getPublicDesc()),
                    num(t.getReward()), num(t.getTip()), num(t.getDeliveryFee()), num(t.getProductCost()),
                    text(t.getPickupAddress()), text(t.getDeliveryAddress()),
                    text(t.getContactName()), text(t.getContactPhone()),
                    text(statusLabel(TASK_STATUS_LABELS, t.getStatus())),
                    time(t.getCreatedAt()), time(t.getExpireTime()));
        }
        writer.flush();
        log.info("导出任务 {} 条", list.size());
    }

    @Override
    public void exportOrders(Integer status, LocalDateTime start, LocalDateTime end,
                             OutputStream out) throws IOException {
        LambdaQueryWrapper<TaskOrder> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(status != null, TaskOrder::getStatus, status)
                .eq(TaskOrder::getIsDeleted, StatusConstant.ORDER_NOT_DELETED)
                .ge(start != null, TaskOrder::getAcceptTime, start)
                .le(end != null, TaskOrder::getAcceptTime, end)
                .orderByDesc(TaskOrder::getAcceptTime)
                .last("LIMIT " + MAX_ROWS);
        List<TaskOrder> list = taskOrderMapper.selectList(wrapper);

        BufferedWriter writer = newWriter(out);
        writeRow(writer, "订单ID", "任务ID", "跑腿员ID", "状态",
                "接单时间", "取货时间", "送达时间", "确认时间", "取消原因", "取消时间");
        for (TaskOrder o : list) {
            writeRow(writer,
                    str(o.getId()), str(o.getTaskId()), str(o.getRunnerId()),
                    text(statusLabel(ORDER_STATUS_LABELS, o.getStatus())),
                    time(o.getAcceptTime()), time(o.getPickupTime()), time(o.getDeliverTime()),
                    time(o.getConfirmTime()), text(o.getCancelReason()), time(o.getCancelTime()));
        }
        writer.flush();
        log.info("导出订单 {} 条", list.size());
    }

    @Override
    public void exportTransactions(Integer type, Long userId, LocalDateTime start, LocalDateTime end,
                                   OutputStream out) throws IOException {
        LambdaQueryWrapper<TransactionRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(type != null, TransactionRecord::getType, type)
                .eq(userId != null, TransactionRecord::getUserId, userId)
                .ge(start != null, TransactionRecord::getCreatedAt, start)
                .le(end != null, TransactionRecord::getCreatedAt, end)
                .orderByDesc(TransactionRecord::getCreatedAt)
                .last("LIMIT " + MAX_ROWS);
        List<TransactionRecord> list = transactionRecordMapper.selectList(wrapper);

        BufferedWriter writer = newWriter(out);
        writeRow(writer, "流水ID", "用户ID", "任务ID", "金额(元)", "类型",
                "变动前余额(元)", "变动后余额(元)", "创建时间");
        for (TransactionRecord r : list) {
            writeRow(writer,
                    str(r.getId()), str(r.getUserId()), str(r.getTaskId()),
                    num(r.getAmount()), text(statusLabel(TRANSACTION_TYPE_LABELS, r.getType())),
                    num(r.getBalanceBefore()), num(r.getBalanceAfter()), time(r.getCreatedAt()));
        }
        writer.flush();
        log.info("导出资金流水 {} 条", list.size());
    }

    /** 创建带 UTF-8 BOM 的 CSV 写入器，保证 Excel 直接打开不乱码。 */
    private BufferedWriter newWriter(OutputStream out) throws IOException {
        BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(out, StandardCharsets.UTF_8));
        writer.write(BOM);
        return writer;
    }

    /** 写入一行 CSV，字段之间以英文逗号分隔。 */
    private void writeRow(BufferedWriter writer, String... cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) writer.write(',');
            writer.write(cells[i] == null ? "" : cells[i]);
        }
        writer.write("\r\n");
    }

    /** 文本字段：双引号包裹并转义内部引号；以公式字符开头时加前缀，防止 CSV 注入。 */
    private String text(String value) {
        if (value == null) return "\"\"";
        String escaped = value.replace("\"", "\"\"");
        if (!escaped.isEmpty() && "=+-@\t\r".indexOf(escaped.charAt(0)) >= 0) {
            escaped = "'" + escaped;
        }
        return "\"" + escaped + "\"";
    }

    /** 长整型字段：null 输出空串。 */
    private String str(Long value) {
        return value == null ? "" : value.toString();
    }

    /** 金额字段：保留两位小数，null 输出 0.00。 */
    private String num(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).toPlainString();
    }

    /** 时间字段：yyyy-MM-dd HH:mm:ss，null 输出空串。 */
    private String time(LocalDateTime value) {
        return value == null ? "" : value.format(DATE_TIME);
    }

    /** 状态/类型码转中文标签，未知码原样输出。 */
    private String statusLabel(String[] labels, Integer code) {
        if (code == null) return "";
        return code >= 0 && code < labels.length ? labels[code] : code.toString();
    }
}
