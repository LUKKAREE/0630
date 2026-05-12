package com.camppa.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ViewController {
    @GetMapping("/")
    public String home() {
        return "redirect:/pages/customer/Home.html";
    }

    @GetMapping("/Home.html")
    public String legacyHome() { return "redirect:/pages/customer/Home.html"; }

    @GetMapping("/Booking.html")
    public String legacyBooking() { return "redirect:/pages/customer/Booking.html"; }

    @GetMapping("/rental.html")
    public String legacyRental() { return "redirect:/pages/customer/rental.html"; }

    @GetMapping("/login.html")
    public String legacyLogin() { return "redirect:/pages/customer/login.html"; }

    @GetMapping("/Register.html")
    public String legacyRegister() { return "redirect:/pages/customer/Register.html"; }

    @GetMapping("/FQA.html")
    public String legacyFqa() { return "redirect:/pages/customer/FQA.html"; }

    @GetMapping("/policy.html")
    public String legacyPolicy() { return "redirect:/pages/customer/policy.html"; }

    @GetMapping("/Admin.html")
    public String legacyAdmin() { return "redirect:/pages/admin/Admin.html"; }

    @GetMapping("/Staff.html")
    public String legacyStaff() { return "redirect:/pages/staff/Staff.html"; }
}
