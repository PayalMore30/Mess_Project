
package com.mess.Controller;

import com.mess.Entity.User;
import com.mess.Entity.MealOrder;
import com.mess.Entity.Subscription;

import com.mess.Repository.UserRepository;
import com.mess.Repository.MealOrderRepository;
import com.mess.Repository.SubscriptionRepository;
import com.mess.Service.SubscriptionService;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ProfileController {

    private final UserRepository userRepository;
    private final MealOrderRepository mealOrderRepository;
    private final SubscriptionService subscriptionService;
    private final SubscriptionRepository subscriptionRepository;

    public ProfileController(
            UserRepository userRepository,
            MealOrderRepository mealOrderRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionService subscriptionService) {

        this.userRepository = userRepository;
        this.mealOrderRepository = mealOrderRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.subscriptionService = subscriptionService;
    }

    @GetMapping("/profile")
    public String showProfile(
            Principal principal,
            Model model) {

        if (principal == null) {
            return "redirect:/login";
        }

        String username = principal.getName();

        User user = userRepository
                .findByEmail(username)
                .orElse(null);

        if (user == null) {
            model.addAttribute(
                    "profileError",
                    "Unable to find your user profile.");
            return "profile";
        }

        // Retrieve customer orders
        List<MealOrder> orders =
                mealOrderRepository
                        .findByUsernameOrderByCreatedAtDesc(username);

        model.addAttribute("user", user);
        model.addAttribute("orders", orders);
        model.addAttribute("totalOrders", orders.size());

        // Retrieve only visible subscriptions
        List<Subscription> subscriptions =
                subscriptionService.getCustomerSubscriptions(username);

        model.addAttribute("subscriptions", subscriptions);
        model.addAttribute("totalSubscriptions", subscriptions.size());

        // Calculate total spending
        double totalSpent = orders.stream()
                .mapToDouble(MealOrder::getTotalAmount)
                .sum();

        model.addAttribute("totalSpent", totalSpent);

        return "profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            Principal principal,
            @RequestParam String fullName,
            @RequestParam String mobile,
            @RequestParam(required = false, defaultValue = "")
            String address,
            @RequestParam(required = false, defaultValue = "")
            String city,
            @RequestParam(required = false, defaultValue = "")
            String pincode,
            RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }

        User user = userRepository
                .findByEmail(principal.getName())
                .orElse(null);

        if (user == null) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "User profile not found.");
            return "redirect:/profile";
        }

        if (fullName.trim().isEmpty()
                || !mobile.trim().matches("[0-9]{10}")) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Enter your name and a valid 10-digit mobile number.");

            return "redirect:/profile";
        }

        if (!pincode.trim().isEmpty()
                && !pincode.trim().matches("[0-9]{6}")) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "PIN code must contain 6 digits.");

            return "redirect:/profile";
        }

        user.setFullName(fullName.trim());
        user.setMobile(mobile.trim());
        user.setAddress(address.trim());
        user.setCity(city.trim());
        user.setPincode(pincode.trim());

        userRepository.save(user);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Your profile has been updated successfully.");

        return "redirect:/profile";
    }

    @PostMapping("/orders/cancel")
    @Transactional
    public String cancelOrder(
            Principal principal,
            @RequestParam Long orderId,
            @RequestParam String cancellationReason,
            RedirectAttributes redirectAttributes) {

        if (principal == null) {
            return "redirect:/login";
        }

        String username = principal.getName();

        MealOrder order = mealOrderRepository
                .findByIdAndUsername(orderId, username)
                .orElse(null);

        if (order == null) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Order not found or you do not have permission to cancel it.");

            return "redirect:/profile";
        }

        // Only allow cancellation before preparation starts.
        if (!"CONFIRMED".equalsIgnoreCase(order.getOrderStatus())) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "This order can no longer be cancelled online.");

            return "redirect:/profile";
        }

        String reason = cancellationReason.trim();

        if (reason.isEmpty() || reason.length() > 500) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Please select a cancellation reason.");

            return "redirect:/profile";
        }

        order.setOrderStatus("CANCELLED");
        order.setCancellationReason(reason);
        order.setCancelledAt(LocalDateTime.now());

        // Refund processing is handled separately.
        mealOrderRepository.save(order);

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Order #" + order.getId() + " has been cancelled.");

        return "redirect:/profile";
    }
    
    @PostMapping("/subscriptions/renew")
    public String renewSubscription(
            @RequestParam String subscriptionCode,
            @AuthenticationPrincipal UserDetails loggedInUser,
            RedirectAttributes redirectAttributes) {

        try {
            Subscription renewed = subscriptionService.renewSubscription(
                    subscriptionCode,
                    loggedInUser.getUsername());

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Renewal created successfully. Please complete the payment.");

            return "redirect:/subscribe/payment?subscriptionCode="
                    + renewed.getSubscriptionCode();

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());

            return "redirect:/profile";
        }
    }


    @PostMapping("/subscriptions/cancel")
    public String cancelSubscription(
            @RequestParam String subscriptionCode,
            @AuthenticationPrincipal UserDetails loggedInUser,
            RedirectAttributes redirectAttributes) {

        try {
            subscriptionService.cancelSubscription(
                    subscriptionCode,
                    loggedInUser.getUsername());

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Your subscription has been cancelled successfully.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/profile";
    }


    @PostMapping("/subscriptions/delete")
    public String deleteSubscription(
            @RequestParam String subscriptionCode,
            @AuthenticationPrincipal UserDetails loggedInUser,
            RedirectAttributes redirectAttributes) {

        try {
            subscriptionService.deleteSubscription(
                    subscriptionCode,
                    loggedInUser.getUsername());

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Subscription removed from your profile.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage", e.getMessage());
        }

        return "redirect:/profile";
    }
}
