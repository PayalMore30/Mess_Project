
package com.mess.Controller;

import java.util.Optional;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import com.mess.Entity.MealOrder;
import com.mess.Repository.MealOrderRepository;

@Controller
@RequestMapping("/orders")
public class OrderReceiptController {

    private final MealOrderRepository mealOrderRepository;

    public OrderReceiptController(MealOrderRepository mealOrderRepository) {
        this.mealOrderRepository = mealOrderRepository;
    }

    @GetMapping("/{id}/receipt")
    @Transactional(readOnly = true)
    public String viewReceipt(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails,
            Model model) {

        if (userDetails == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }

        String username = userDetails.getUsername();

        Optional<MealOrder> optionalOrder =
                mealOrderRepository.findByIdAndUsername(id, username);

        MealOrder order = optionalOrder.orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Order not found"));

        // Receipt is available only for delivered orders
        if (order.getOrderStatus() == null ||
                !order.getOrderStatus().equalsIgnoreCase("DELIVERED")) {

            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Receipt is available only after order delivery.");
        }

        model.addAttribute("order", order);

        return "receipt";
    }
}
