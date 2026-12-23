package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.CaptchaService;
import jakarta.servlet.http.HttpServletRequest;
import org.examplexxx.trainlog.vo.CaptchaVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "图形验证码")
@RestController
@RequestMapping("/api")
public class CaptchaController {

    private final CaptchaService captchaService;

    public CaptchaController(CaptchaService captchaService) {
        this.captchaService = captchaService;
    }

    @Operation(summary = "获取登录或注册验证码", description = "返回验证码编号、图片和有效秒数。登录或注册时填写 captchaId 和 captchaCode。")
    @GetMapping("/captcha")
    public Result<CaptchaVO> captcha(HttpServletRequest request) {
        return Result.success(captchaService.create());
    }
}
