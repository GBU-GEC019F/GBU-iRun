package com.ikeu.server.controller.admin;

import com.ikeu.server.annotation.RequireRole;
import com.ikeu.server.service.AdminExportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 管理端数据导出接口，将任务、订单、资金流水导出为 CSV（Excel 可直接打开）。
 *
 * <p>导出接口直接写入响应流，不经过统一 Result 包装
 * （{@code GlobalResponseHandler} 已排除 /admin/export 路径）。
 *
 * @author ikeu
 * @since 2026/12/11
 */
@Slf4j
@Tag(name = "管理端-数据导出接口")
@RestController
@RequestMapping("/admin/export")
@RequiredArgsConstructor
public class AdminExportController {

    private final AdminExportService adminExportService;

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    @RequireRole({1, 2})
    @Operation(summary = "导出任务 CSV")
    @GetMapping("/tasks")
    public void exportTasks(@RequestParam(required = false) Integer status,
                            @RequestParam(required = false) String type,
                            @RequestParam(required = false) LocalDateTime start,
                            @RequestParam(required = false) LocalDateTime end,
                            HttpServletResponse response) throws IOException {
        prepare(response, "tasks");
        adminExportService.exportTasks(status, type, start, end, response.getOutputStream());
    }

    @RequireRole({1, 2})
    @Operation(summary = "导出订单 CSV")
    @GetMapping("/orders")
    public void exportOrders(@RequestParam(required = false) Integer status,
                             @RequestParam(required = false) LocalDateTime start,
                             @RequestParam(required = false) LocalDateTime end,
                             HttpServletResponse response) throws IOException {
        prepare(response, "orders");
        adminExportService.exportOrders(status, start, end, response.getOutputStream());
    }

    @RequireRole({1, 2})
    @Operation(summary = "导出资金流水 CSV")
    @GetMapping("/transactions")
    public void exportTransactions(@RequestParam(required = false) Integer type,
                                   @RequestParam(required = false) Long userId,
                                   @RequestParam(required = false) LocalDateTime start,
                                   @RequestParam(required = false) LocalDateTime end,
                                   HttpServletResponse response) throws IOException {
        prepare(response, "transactions");
        adminExportService.exportTransactions(type, userId, start, end, response.getOutputStream());
    }

    /** 设置下载响应头：CSV 类型、UTF-8 编码、附件文件名。 */
    private void prepare(HttpServletResponse response, String prefix) {
        String filename = prefix + "_" + LocalDateTime.now().format(FILE_TIME) + ".csv";
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        response.setHeader("Cache-Control", "no-store");
    }
}
