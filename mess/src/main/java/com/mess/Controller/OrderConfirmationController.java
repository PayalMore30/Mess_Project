
package com.mess.Controller;

import com.mess.Entity.MealOrder;
import com.mess.Repository.MealOrderRepository;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/orders")
public class OrderConfirmationController {

    private final MealOrderRepository mealOrderRepository;

    public OrderConfirmationController(
            MealOrderRepository mealOrderRepository) {
        this.mealOrderRepository = mealOrderRepository;
    }

    @PostMapping("/{id}/confirm-received")
    @Transactional
    public String confirmOrderReceived(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails,
            RedirectAttributes redirectAttributes) {

        if (userDetails == null) {
            return "redirect:/login";
        }

        MealOrder order = mealOrderRepository
                .findByIdAndUsername(id, userDetails.getUsername())
                .orElse(null);

        if (order == null) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Order not found.");

            return "redirect:/profile";
        }

        if (!"OUT_FOR_DELIVERY".equalsIgnoreCase(
                order.getOrderStatus())) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This order cannot be confirmed at its current status.");

            return "redirect:/profile";
        }

        // Update status only after customer confirmation.
        order.setOrderStatus("DELIVERED");

        mealOrderRepository.save(order);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Thank you! You have successfully confirmed your order receipt.");

        return "redirect:/profile";
    }
}
