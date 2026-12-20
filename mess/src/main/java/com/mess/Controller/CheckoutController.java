
package com.mess.Controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class CheckoutController {

    @GetMapping("/checkout")
    public String checkout(
            @RequestParam(required = false) String plan,
            @RequestParam(required = false) String duration,
            @RequestParam(required = false) String diet,
            @RequestParam(required = false) String diningType,
            @RequestParam(required = false) String price,
            Model model) {

        model.addAttribute("plan", plan);
        model.addAttribute("duration", duration);
        model.addAttribute("diet", diet);
        model.addAttribute("diningType", diningType);
        model.addAttribute("price", price);

        return "checkout";
    }
}
