package com.ikeu.server.service;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDateTime;

/**
 * 管理端数据导出服务，将任务、订单、资金流水导出为 CSV（Excel 可直接打开）。
 *
 * @author ikeu
 * @since 2026/12/11
 */
public interface AdminExportService {

    /**
     * 导出任务数据，支持按状态、类型、创建时间筛选。
     *
     * @param status 任务状态，可为 null
     * @param type   任务类型，可为 null
     * @param start  创建时间起（含），可为 null
     * @param end    创建时间止（含），可为 null
     * @param out    输出流
     * @throws IOException 写入失败
     */
    void exportTasks(Integer status, String type, LocalDateTime start, LocalDateTime end,
                     OutputStream out) throws IOException;

    /**
     * 导出订单数据，支持按状态、接单时间筛选。
     *
     * @param status 订单状态，可为 null
     * @param start  接单时间起（含），可为 null
     * @param end    接单时间止（含），可为 null
     * @param out    输出流
     * @throws IOException 写入失败
     */
    void exportOrders(Integer status, LocalDateTime start, LocalDateTime end,
                      OutputStream out) throws IOException;

    /**
     * 导出资金流水，支持按类型、用户、时间筛选。
     *
     * @param type   交易类型，可为 null
     * @param userId 用户ID，可为 null
     * @param start  创建时间起（含），可为 null
     * @param end    创建时间止（含），可为 null
     * @param out    输出流
     * @throws IOException 写入失败
     */
    void exportTransactions(Integer type, Long userId, LocalDateTime start, LocalDateTime end,
                            OutputStream out) throws IOException;
}
