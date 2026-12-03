package com.project.platform.controller;

import com.project.platform.config.Result;
import com.project.platform.dto.GroupBillRequest;
import com.project.platform.mapper.UserMapper;
import com.project.platform.mapper.GroupSelectionMapper;
import com.project.platform.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/member/group-orders/{id}/bill")
public class GroupBillController {
    private final GroupBillService service;
    private final BillOcrService ocr;
    private final UserMapper users;
    private final GroupSelectionMapper selections;
    public GroupBillController(GroupBillService service, BillOcrService ocr, UserMapper users, GroupSelectionMapper selections) { this.service = service; this.ocr = ocr; this.users = users; this.selections = selections; }

    @GetMapping public Result detail(@PathVariable String id, HttpServletRequest request) { return Result.success(service.detail(id, userId(request))); }
    @PostMapping public Result publish(@PathVariable String id, @RequestBody GroupBillRequest.Publish body, HttpServletRequest request) { return Result.success(service.publish(id, userId(request), body)); }
    @PostMapping("/recognize") public Result recognize(@PathVariable String id, @RequestParam("file") MultipartFile file, HttpServletRequest request) {
        service.requireRecognizeAccess(id, userId(request));
        return Result.success(BillSelectionMatcher.attach(ocr.recognize(file), selections.list(id)));
    }
    @PostMapping("/confirm") public Result confirm(@PathVariable String id, @RequestBody GroupBillRequest.Action body, HttpServletRequest request) { return Result.success(service.confirm(id, userId(request), body)); }
    @PostMapping("/dispute") public Result dispute(@PathVariable String id, @RequestBody GroupBillRequest.Action body, HttpServletRequest request) { return Result.success(service.dispute(id, userId(request), body)); }
    @PostMapping("/transfer") public Result transfer(@PathVariable String id, @RequestBody GroupBillRequest.Action body, HttpServletRequest request) { return Result.success(service.transfer(id, userId(request), body)); }
    @PostMapping("/receipt") public Result receipt(@PathVariable String id, @RequestBody GroupBillRequest.Receipt body, HttpServletRequest request) { return Result.success(service.receipt(id, userId(request), body, true)); }
    @PostMapping("/receipt-reject") public Result reject(@PathVariable String id, @RequestBody GroupBillRequest.Receipt body, HttpServletRequest request) { return Result.success(service.receipt(id, userId(request), body, false)); }
    @PostMapping("/complete") public Result complete(@PathVariable String id, @RequestBody GroupBillRequest.Action body, HttpServletRequest request) { return Result.success(service.complete(id, userId(request), body)); }

    @ExceptionHandler(IllegalArgumentException.class) public Result invalid(IllegalArgumentException error) { return Result.error("422", error.getMessage()); }
    @ExceptionHandler(HttpMessageNotReadableException.class) public Result malformed() { return Result.error("422", "账单数据格式有误，请检查金额和成员后重试"); }
    private Integer userId(HttpServletRequest request) {
        Integer id = (Integer) request.getAttribute("adminId");
        var user = id == null ? null : users.selectById(id);
        if (user == null || !user.getUsername().equals(request.getAttribute("username")) || "禁用".equals(user.getStatus())) throw new IllegalArgumentException("请使用有效的用户账号登录");
        return id;
    }
}
