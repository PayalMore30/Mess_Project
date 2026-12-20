package com.mess.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {


    @GetMapping("/")
    public String home(Model model) {

        model.addAttribute(
            "activePage",
            "home"
        );

        return "index";
    }


    @GetMapping("/menu")
    public String menu(Model model) {

        model.addAttribute(
            "activePage",
            "menu"
        );

        return "menu";
    }


    @GetMapping("/plans")
    public String plans(Model model) {

        model.addAttribute(
            "activePage",
            "plans"
        );

        return "plans";
    }
    
   

    @GetMapping("/about")
    public String about(Model model) {

        model.addAttribute(
            "activePage",
            "about"
        );

        return "about";
    }


    @GetMapping("/contact")
    public String contact(Model model) {

        model.addAttribute(
            "activePage",
            "contact"
        );

        return "contact";
    }
    
    @GetMapping("/dashboard")
    public String dashboard() {
        return "dashboard";
    }
    
    

}