package com.mess.Controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.mess.Entity.User;
import com.mess.Service.UserService;

@Controller
public class UserController {

    @Autowired
    private UserService userService;

    // Open registration page
    @GetMapping("/register")
    public String showRegisterPage(Model model) {

        model.addAttribute("user", new User());

        return "register";
    }

    // Process registration form
    @PostMapping("/register")
    public String registerUser(
            @ModelAttribute("user") User user,
            Model model) {

        // Check whether email already exists
        if (userService.emailExists(user.getEmail())) {

            model.addAttribute("error",
                    "Email address is already registered!");

            return "register";
        }

        // Save user
        userService.registerUser(user);

        model.addAttribute("success",
                "Registration successful! You can now login.");

        return "register";
    }
}