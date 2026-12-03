package com.project.platform.controller;

import com.project.platform.config.Result;
import com.project.platform.dto.GroupReportRequest;
import com.project.platform.mapper.*;
import com.project.platform.service.GroupReportService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

@RestController
public class GroupReportController {
    private final GroupReportService service;
    private final UserMapper users;
    private final AdminMapper admins;
    public GroupReportController(GroupReportService service, UserMapper users, AdminMapper admins) { this.service = service; this.users = users; this.admins = admins; }
    @GetMapping("/member/group-orders/{id}/reports") public Result list(@PathVariable String id, HttpServletRequest request) { return Result.success(service.memberList(id, userId(request))); }
    @PostMapping("/member/group-orders/{id}/reports") public Result create(@PathVariable String id, @RequestBody GroupReportRequest.Create body, HttpServletRequest request) { return Result.success(service.create(id, userId(request), body)); }
    @PostMapping("/member/group-orders/{id}/reports/{reportId}/statement") public Result statement(@PathVariable String id, @PathVariable String reportId, @RequestBody GroupReportRequest.Action body, HttpServletRequest request) { return Result.success(service.memberAction(id, reportId, userId(request), body, false)); }
    @PostMapping("/member/group-orders/{id}/reports/{reportId}/withdraw") public Result withdraw(@PathVariable String id, @PathVariable String reportId, @RequestBody GroupReportRequest.Action body, HttpServletRequest request) { return Result.success(service.memberAction(id, reportId, userId(request), body, true)); }
    @GetMapping("/platform/group-reports") public Result adminList(@RequestParam(defaultValue = "") String status, HttpServletRequest request) { admin(request); return Result.success(service.adminList(status)); }
    @GetMapping("/platform/group-reports/{id}") public Result adminDetail(@PathVariable String id, HttpServletRequest request) { admin(request); return Result.success(service.adminDetail(id)); }
    @PostMapping("/platform/group-reports/{id}/review") public Result review(@PathVariable String id, @RequestBody GroupReportRequest.Review body, HttpServletRequest request) { return Result.success(service.review(id, admin(request), body)); }
    @ExceptionHandler(IllegalArgumentException.class) public Result invalid(IllegalArgumentException error) { return Result.error("422", error.getMessage()); }
    @ExceptionHandler(HttpMessageNotReadableException.class) public Result malformed() { return Result.error("422", "举报请求格式有误，请刷新后重试"); }
    private Integer userId(HttpServletRequest request) {
        Integer id = (Integer) request.getAttribute("adminId"); var user = id == null ? null : users.selectById(id);
        if (!"USER".equals(request.getAttribute("role")) || user == null || !user.getUsername().equals(request.getAttribute("username")) || "禁用".equals(user.getStatus())) throw new IllegalArgumentException("请使用有效用户账号登录");
        return id;
    }
    private com.project.platform.entity.Admin admin(HttpServletRequest request) {
        Integer id = (Integer) request.getAttribute("adminId"); var admin = id == null ? null : admins.selectById(id);
        if (!"ADMIN".equals(request.getAttribute("role")) || admin == null || !admin.getUsername().equals(request.getAttribute("username")) || "禁用".equals(admin.getStatus())) throw new IllegalArgumentException("仅平台管理员可以受理举报，请重新登录管理端");
        return admin;
    }
}
