package com.project.platform.controller;

import com.project.platform.config.Result;
import com.project.platform.dto.GroupOrderRequest;
import com.project.platform.entity.User;
import com.project.platform.mapper.UserMapper;
import com.project.platform.service.GroupOrderService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/member/group-orders")
public class GroupOrderController {
    private final GroupOrderService service;
    private final UserMapper users;

    public GroupOrderController(GroupOrderService service, UserMapper users) {
        this.service = service;
        this.users = users;
    }

    @GetMapping
    public Result list(@RequestParam(defaultValue = "pool") String scope, HttpServletRequest request) {
        if (!"pool".equals(scope) && !"mine".equals(scope)) throw new IllegalArgumentException("列表范围无效");
        return Result.success(service.list(userId(request), "mine".equals(scope)));
    }

    @PostMapping
    public Result create(@RequestBody GroupOrderRequest.Create body, HttpServletRequest request) {
        return Result.success(service.create(userId(request), body));
    }

    @GetMapping("/{id}")
    public Result detail(@PathVariable String id, HttpServletRequest request) {
        return Result.success(service.detail(id, userId(request)));
    }

    @PostMapping("/{id}/join")
    public Result join(@PathVariable String id, HttpServletRequest request) {
        return Result.success(service.join(id, userId(request)));
    }

    @PostMapping("/{id}/ready")
    public Result ready(@PathVariable String id, HttpServletRequest request) {
        return Result.success(service.ready(id, userId(request)));
    }

    @PutMapping("/{id}/checkout")
    public Result checkout(@PathVariable String id, @RequestBody GroupOrderRequest.Checkout body,
                           HttpServletRequest request) {
        return Result.success(service.checkout(id, userId(request), body));
    }

    @PostMapping("/{id}/ordered")
    public Result ordered(@PathVariable String id, @RequestBody GroupOrderRequest.Ordered body,
                          HttpServletRequest request) {
        return Result.success(service.ordered(id, userId(request), body));
    }

    // 新模块使用422表示业务校验失败，避免旧客户端把业务错误当作登录失效。
    @ExceptionHandler(IllegalArgumentException.class)
    public Result invalid(IllegalArgumentException error) { return Result.error("422", error.getMessage()); }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public Result malformed() { return Result.error("422", "发布数据格式有误，请检查截止日期和时间"); }

    private Integer userId(HttpServletRequest request) {
        Integer id = (Integer) request.getAttribute("adminId");
        User user = id == null ? null : users.selectById(id);
        if (user == null || !user.getUsername().equals(request.getAttribute("username"))
                || "禁用".equals(user.getStatus())) {
            throw new IllegalArgumentException("请使用有效的用户账号登录");
        }
        return id;
    }
}
