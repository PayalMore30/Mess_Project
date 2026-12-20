package com.mess.Controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.mess.Entity.Subscription;
import com.mess.Repository.SubscriptionRepository;

@Controller
@RequestMapping("/admin/subscriptions")
public class AdminSubscriptionController {

    private final SubscriptionRepository subscriptionRepository;

    public AdminSubscriptionController(
            SubscriptionRepository subscriptionRepository) {

        this.subscriptionRepository = subscriptionRepository;
    }

    @GetMapping
    public String showSubscriptions(Model model) {

        List<Subscription> subscriptions =
                subscriptionRepository.findAllByOrderByCreatedAtDesc();

        model.addAttribute("subscriptions", subscriptions);
        model.addAttribute("totalSubscriptions", subscriptions.size());
        model.addAttribute("active", "subscriptions");

        return "admin/subscriptions";
    }
}