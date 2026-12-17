package com.fashionstore.controller;

import com.fashionstore.model.User;
import com.fashionstore.service.PasswordService;
import com.fashionstore.service.RateLimitService;
import com.fashionstore.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

@Controller
public class LoginController {

    private final UserService userService;
    private final RateLimitService rateLimitService;
    private final PasswordService passwordService;

    public LoginController(UserService userService,
                           RateLimitService rateLimitService,
                           PasswordService passwordService) {
        this.userService = userService;
        this.rateLimitService = rateLimitService;
        this.passwordService = passwordService;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @PostMapping("/login")
    public String login(@RequestParam("email") String email,
                        @RequestParam("password") String password,
                        HttpServletRequest request,
                        HttpServletResponse response,
                        HttpSession session,
                        Model model) {

        boolean allowed = rateLimitService.allowRequest(request.getRemoteAddr());
        if (!allowed) {
            response.setStatus(429);
            model.addAttribute("error", "ログイン試行が多すぎます。少し待ってから再度お試しください。");
            return "login";
        }

        Optional<User> optionalUser = userService.findByEmail(email.trim());
        if (optionalUser.isEmpty()) {
            model.addAttribute("error", "メールアドレスまたはパスワードが正しくありません。");
            return "login";
        }

        User user = optionalUser.get();
        if (!passwordService.matches(password, user.getPassword())) {
            model.addAttribute("error", "メールアドレスまたはパスワードが正しくありません。");
            return "login";
        }

        if (!passwordService.isHashed(user.getPassword())) {
            user.setPassword(passwordService.hash(password));
            userService.save(user);
        }

        request.changeSessionId();
        session.setAttribute("loginUser", user);
        session.setAttribute("role", user.getRole());

        switch (user.getRole()) {
            case ADMIN:
                return "redirect:/admin";
            case STAFF:
                return "redirect:/staff";
            case USER:
            default:
                return "redirect:/home";
        }
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }
}
