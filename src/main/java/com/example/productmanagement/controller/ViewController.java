package com.example.productmanagement.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;

@Controller
public class ViewController {

    @GetMapping({"/", "/products"})
    public String products(Model model, Principal principal) {
        model.addAttribute("username", principal.getName());
        return "products";
    }

    @GetMapping("/login")
    public String login(Principal principal) {
        return principal == null ? "login" : "redirect:/products";
    }

    @GetMapping("/register")
    public String register(Principal principal) {
        return principal == null ? "register" : "redirect:/products";
    }
}
