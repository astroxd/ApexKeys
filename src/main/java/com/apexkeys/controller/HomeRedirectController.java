package com.apexkeys.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeRedirectController {

    @GetMapping("/")
    public String home() {
        return "forward:/pages/home.html";
    }

    @GetMapping("/cart")
    public String cart() {
        return "forward:/pages/cart.html";
    }

    @GetMapping("/history")
    public String history() {
        return "forward:/pages/history.html";
    }

    @GetMapping("/order-confirmation")
    public String orderConfirmation() {
        return "forward:/pages/order-confirmation.html";
    }
}
