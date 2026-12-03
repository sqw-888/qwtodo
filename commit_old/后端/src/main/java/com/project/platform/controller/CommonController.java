package com.project.platform.controller;

import com.project.platform.config.JwtUtil;
import com.project.platform.config.Result;

import com.project.platform.entity.Admin;
import com.project.platform.service.AdminService;



import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
public class CommonController {
    @Resource
    private JwtUtil jwtUtil;
    @Resource
    private AdminService adminService;

    /**
     * 登录
     */
    @PostMapping("login")
    public Result login(@RequestBody Admin admin) {
        Admin dbadmin = adminService.login(admin);
        // 1. 生成token
        String token = jwtUtil.generateToken(dbadmin.getId(), dbadmin.getUsername(), "ADMIN");

        // 2. 把用户信息和token一起返回给前端
        Map<String, Object> result = new HashMap<>();
        result.put("admin", dbadmin);
        result.put("token", token);
        return Result.success(result);
    }

    /**
     * 注册
     *
     */
    @PostMapping("register")
    public Result register(@RequestBody Admin admin) {
        return Result.error("422", "管理员账号由现有平台管理员创建，不开放公众注册");
    }

}
