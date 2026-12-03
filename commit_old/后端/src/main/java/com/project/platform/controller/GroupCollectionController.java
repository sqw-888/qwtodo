package com.project.platform.controller;

import com.project.platform.config.Result;
import com.project.platform.mapper.UserMapper;
import com.project.platform.service.GroupCollectionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/member/group-orders/{id}/collection")
public class GroupCollectionController {
    private final GroupCollectionService service;
    private final UserMapper users;
    public GroupCollectionController(GroupCollectionService service, UserMapper users) { this.service = service; this.users = users; }
    @GetMapping public Result get(@PathVariable String id, HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store"); return Result.success(service.get(id, userId(request)));
    }
    @PostMapping public Result save(@PathVariable String id, @RequestParam("file") MultipartFile file, HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store"); return Result.success(service.save(id, userId(request), file));
    }
    @DeleteMapping public Result delete(@PathVariable String id, HttpServletRequest request) { return Result.success(service.delete(id, userId(request))); }
    @ExceptionHandler(IllegalArgumentException.class) public Result invalid(IllegalArgumentException error) { return Result.error("422", error.getMessage()); }
    private Integer userId(HttpServletRequest request) {
        Integer id = (Integer) request.getAttribute("adminId"); var user = id == null ? null : users.selectById(id);
        if (user == null || !user.getUsername().equals(request.getAttribute("username")) || "禁用".equals(user.getStatus())) throw new IllegalArgumentException("请使用有效的用户账号登录");
        return id;
    }
}
