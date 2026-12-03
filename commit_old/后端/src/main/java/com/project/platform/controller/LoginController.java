package com.project.platform.controller;

import cn.hutool.core.util.StrUtil;
import com.project.platform.config.JwtUtil;
import com.project.platform.config.Result;
import com.project.platform.dto.LoginDTO;
import com.project.platform.dto.WxMinLoginDTO;
import com.project.platform.dto.WxMinSimpleLoginDTO;
import com.project.platform.entity.User;
import com.project.platform.service.UserService;
import com.project.platform.vo.LoginVO;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/wx")
public class LoginController {

    @Resource
    private UserService userService;

    @Resource
    private JwtUtil jwtUtil;


    // 账号密码登录
    @PostMapping("/login")
    public Result login(@RequestBody LoginDTO dto) {
        if (StrUtil.isBlank(dto.getAccount()) || StrUtil.isBlank(dto.getPassword())) {
            return Result.error("422", "账号或密码不能为空");
        }

        User user = userService.getByUsername(dto.getAccount());
        if (user == null) {
            return Result.error("422", "用户不存在，请先注册账号");
        }

        if ("禁用".equals(user.getStatus())) return Result.error("422", "账号已被禁用");

        if (!dto.getPassword().equals(user.getPassword())) {
            return Result.error("422", "密码错误");
        }

        LoginVO vo = buildLoginVO(user);
        return Result.success(vo);
    }

    // 小程序模拟快捷登录
    @PostMapping("/login/wxMin/simple")
    public Result wxMinSimple(@RequestBody WxMinSimpleLoginDTO dto) {
        return Result.error("422", "模拟手机号登录已关闭，请使用账号密码登录");
    }

    // 小程序正式登录
    @PostMapping("/login/wxMin")
    public Result wxMin(@RequestBody WxMinLoginDTO dto) {
        return Result.error("422", "原微信占位登录已关闭，请使用账号密码登录");
    }
    //用户注册（账号+密码）
    @PostMapping("/register")
    public Result register(@RequestBody LoginDTO dto) {
        // 1. 校验非空
        if (StrUtil.isBlank(dto.getAccount()) || StrUtil.isBlank(dto.getPassword())) {
            return Result.error("422", "账号和密码不能为空");
        }
        dto.setAccount(dto.getAccount().trim());
        if (!dto.getAccount().matches("[a-zA-Z0-9_]{3,20}")) {
            return Result.error("422", "账号为3至20位字母、数字或下划线");
        }
        if (dto.getPassword().length() < 6 || dto.getPassword().length() > 64) {
            return Result.error("422", "密码需为6至64位");
        }
        if (dto.getNickname() != null && dto.getNickname().trim().length() > 20) {
            return Result.error("422", "昵称最多20个字");
        }

        // 2. 检查用户名是否已存在
        User existUser = userService.getByUsername(dto.getAccount());
        if (existUser != null) {
            return Result.error("422", "账号已存在，请直接登录或换一个账号");
        }

        // 3. 创建用户
        User user = new User();
        user.setUsername(dto.getAccount());  // 用户名
        user.setPassword(dto.getPassword());// 密码
        user.setTel(dto.getAccount());       // 手机号默认账号
        if (StrUtil.isNotBlank(dto.getNickname())) user.setNickname(dto.getNickname().trim());
        userService.insert(user);

        // 4. 注册成功，直接返回登录信息（自动登录）
        LoginVO vo = buildLoginVO(user);
        return Result.success(vo);
    }
    //生成JWT Token
    private LoginVO buildLoginVO(User user) {
        LoginVO vo = new LoginVO();
        vo.setId(user.getId());
        vo.setAvatarUrl(user.getAvatarUrl());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setMobile(user.getTel());
        vo.setToken(jwtUtil.generateToken(user.getId(), user.getUsername()));

        return vo;
    }
}
