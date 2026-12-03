package com.project.platform.controller;

import com.project.platform.config.Result;
import com.project.platform.dto.GroupSelectionRequest;
import com.project.platform.mapper.UserMapper;
import com.project.platform.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

@RestController
@RequestMapping("/member/group-orders/{id}/items")
public class GroupSelectionController {
    private final GroupSelectionService service;
    private final UserMapper users;
    private final BillOcrService ocr;
    public GroupSelectionController(GroupSelectionService service, UserMapper users, BillOcrService ocr) { this.service = service; this.users = users; this.ocr = ocr; }

    @PostMapping public Result create(@PathVariable String id, @RequestBody GroupSelectionRequest.Item body, HttpServletRequest request) {
        return Result.success(service.save(id, userId(request), null, body));
    }
    @PutMapping("/{itemId}") public Result update(@PathVariable String id, @PathVariable String itemId, @RequestBody GroupSelectionRequest.Item body, HttpServletRequest request) {
        return Result.success(service.save(id, userId(request), itemId, body));
    }
    @DeleteMapping("/{itemId}") public Result delete(@PathVariable String id, @PathVariable String itemId, @RequestParam Integer version, HttpServletRequest request) {
        return Result.success(service.delete(id, userId(request), itemId, version));
    }
    @PostMapping("/recognize") public Result recognize(@PathVariable String id, @RequestParam("file") MultipartFile file, HttpServletRequest request) {
        service.requireEditable(id, userId(request));
        var result = ocr.recognize(file);
        return Result.success(Map.of("items", result.items(), "warnings", java.util.List.of(
                "识别金额暂按1份参考单价填写；如果截图是多份小计，请换算单价，再填写数量。",
                "请核对餐品名称，并补充规格、口味和数量。提交后只代表选餐意向，不是支付。")));
    }
    @ExceptionHandler(IllegalArgumentException.class) public Result invalid(IllegalArgumentException error) { return Result.error("422", error.getMessage()); }
    @ExceptionHandler(HttpMessageNotReadableException.class) public Result malformed() { return Result.error("422", "餐品数据格式有误，请检查数量和单价"); }
    private Integer userId(HttpServletRequest request) {
        Integer id = (Integer) request.getAttribute("adminId");
        var user = id == null ? null : users.selectById(id);
        if (user == null || !user.getUsername().equals(request.getAttribute("username")) || "禁用".equals(user.getStatus())) throw new IllegalArgumentException("请使用有效的用户账号登录");
        return id;
    }
}
