package com.mess.Controller;
import com.mess.Service.RazorpayPaymentService;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;


import java.util.Map;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.mess.Entity.Subscription;
import com.mess.Service.SubscriptionService;

@Controller
public class SubscribeController {

    private final SubscriptionService subscriptionService;

    private final RazorpayPaymentService razorpayPaymentService;

    public SubscribeController(
            SubscriptionService subscriptionService,
            RazorpayPaymentService razorpayPaymentService
    ) {
        this.subscriptionService = subscriptionService;
        this.razorpayPaymentService = razorpayPaymentService;
    }

    @PostMapping("/subscribe")
    public String subscribe(

            @RequestParam String planName,
            @RequestParam String duration,
            @RequestParam String diet,
            @RequestParam String diningType,
            @RequestParam String startDate,

            @RequestParam(required = false) String deliveryAddress,
            @RequestParam(required = false) String specialNotes,

            @AuthenticationPrincipal UserDetails loggedInUser,

            Model model) {

        try {

            // Get email of currently logged-in customer
            String email = loggedInUser.getUsername();

            // Save subscription in database
            Subscription subscription =
                    subscriptionService.createSubscription(
                            email,
                            planName,
                            duration,
                            diet,
                            diningType,
                            LocalDate.parse(startDate),
                            deliveryAddress,
                            specialNotes
                    );

            // Send saved subscription details to confirmation page
            model.addAttribute("subscription", subscription);

            model.addAttribute("planName", subscription.getPlanName());
            model.addAttribute("duration", subscription.getDuration());
            model.addAttribute("diet", subscription.getDiet());
            model.addAttribute("diningType", subscription.getDiningType());

            model.addAttribute("startDate", subscription.getStartDate());
            model.addAttribute("endDate", subscription.getEndDate());

            model.addAttribute("deliveryAddress",
                    subscription.getDeliveryAddress());

            model.addAttribute("specialNotes",
                    subscription.getSpecialNotes());

            model.addAttribute("basePrice", subscription.getBasePrice());
            model.addAttribute("deliveryCharge",
                    subscription.getDeliveryCharge());

            model.addAttribute("totalPrice",
                    subscription.getTotalPrice());

            model.addAttribute("subscriptionCode",
                    subscription.getSubscriptionCode());

            model.addAttribute("paymentStatus",
                    subscription.getPaymentStatus());

            model.addAttribute("subscriptionStatus",
                    subscription.getSubscriptionStatus());

            model.addAttribute("customerName",
                    subscription.getCustomerName());

            return "subscription-confirmation";

        } catch (IllegalArgumentException e) {

            model.addAttribute("errorMessage", e.getMessage());

            return "plans";

        } catch (Exception e) {

            model.addAttribute("errorMessage",
                    "Unable to create subscription. Please try again.");

            return "plans";
        }
    }
    

@PostMapping("/subscribe/demo-payment/process")
public String processDemoPayment(
        @RequestParam String subscriptionCode,
        @RequestParam(value = "paymentMethod", required = false) String paymentMethod,
        @RequestParam(required = false) String upiId,
        @RequestParam(required = false) String cardName,
        @RequestParam(required = false) String cardNumber,
        @RequestParam(required = false) String expiry,
        @RequestParam(required = false) String cvv,
        @AuthenticationPrincipal UserDetails loggedInUser,
        Model model) {

    if (loggedInUser == null) {
        return "redirect:/login";
    }

    try {
        if (paymentMethod == null || paymentMethod.isBlank()) {
            throw new IllegalArgumentException(
                    "Please select a payment method.");
        }

        if ("UPI".equals(paymentMethod)) {

            if (upiId == null ||
                    !upiId.matches("^[a-zA-Z0-9._-]+@[a-zA-Z0-9.-]+$")) {

                throw new IllegalArgumentException(
                        "Please enter a valid demo UPI ID.");
            }

        } else if ("CARD".equals(paymentMethod)) {

            if (cardName == null || cardName.isBlank()
                    || cardNumber == null
                    || !cardNumber.replaceAll("\\s", "").matches("\\d{16}")
                    || expiry == null
                    || !expiry.matches("(0[1-9]|1[0-2])/\\d{2}")
                    || cvv == null
                    || !cvv.matches("\\d{3,4}")) {

                throw new IllegalArgumentException(
                        "Please enter valid demo card details.");
            }

        } else {
            throw new IllegalArgumentException(
                    "Invalid payment method.");
        }

        subscriptionService.completeDemoPayment(
                subscriptionCode,
                loggedInUser.getUsername());

        return "redirect:/subscribe/payment?subscriptionCode="
        + subscriptionCode + "&paymentSuccess=true";

    } catch (IllegalArgumentException e) {

        model.addAttribute("errorMessage", e.getMessage());

        try {
            Subscription subscription =
                    subscriptionService.getSubscriptionForPayment(
                            subscriptionCode,
                            loggedInUser.getUsername());

            model.addAttribute("subscription", subscription);

        } catch (Exception ignored) {
            return "redirect:/plans";
        }

        return "subscription-payment";

    } catch (Exception e) {

        model.addAttribute("errorMessage",
                "Payment could not be processed. Please try again.");
        		e.printStackTrace();

        try {
            Subscription subscription =
                    subscriptionService.getSubscriptionForPayment(
                            subscriptionCode,
                            loggedInUser.getUsername());

            model.addAttribute("subscription", subscription);

        } catch (Exception ignored) {
            return "redirect:/plans";
        }

        return "subscription-payment";
    }
}

    


@GetMapping("/subscribe/payment")
public String showPaymentPage(
        @RequestParam String subscriptionCode,
        @RequestParam(defaultValue = "false") boolean paymentSuccess,
        @AuthenticationPrincipal UserDetails loggedInUser,
        Model model) {

    if (loggedInUser == null) {
        return "redirect:/login";
    }

    try {
        Subscription subscription;

        if (paymentSuccess) {
            // Load the subscription only after verifying payment
            subscription = subscriptionService.getPaidSubscription(
                    subscriptionCode,
                    loggedInUser.getUsername());

            model.addAttribute("paymentSuccess", true);

        } else {
            subscription = subscriptionService.getSubscriptionForPayment(
                    subscriptionCode,
                    loggedInUser.getUsername());

            model.addAttribute("paymentSuccess", false);
        }

        model.addAttribute("subscription", subscription);

        return "subscription-payment";

    } catch (IllegalArgumentException e) {
        return "redirect:/plans";
    }
}


    @PostMapping("/subscribe/custom")
    public String createCustomSubscription(
            @RequestParam(value = "selectedMeals", required = false)
            List<String> selectedMeals,

            @RequestParam("startDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam("endDate")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @RequestParam("diet")
            String diet,

            @RequestParam("diningType")
            String diningType,

            @RequestParam(value = "deliveryAddress", required = false)
            String deliveryAddress,

            @RequestParam(value = "specialNotes", required = false)
            String specialNotes,

            @AuthenticationPrincipal UserDetails loggedInUser,
            Model model) {

        try {
            String email = loggedInUser.getUsername();

            Subscription subscription = subscriptionService.createCustomSubscription(
                    email,
                    selectedMeals,
                    startDate,
                    endDate,
                    diet,
                    diningType,
                    deliveryAddress,
                    specialNotes
            );

            model.addAttribute("subscription", subscription);

            // These attributes also make the details available
            // if your confirmation page uses individual model values.
            model.addAttribute("subscriptionCode", subscription.getSubscriptionCode());
            model.addAttribute("customerName", subscription.getCustomerName());
            model.addAttribute("planName", subscription.getPlanName());
            model.addAttribute("selectedMeals", subscription.getSelectedMeals());
            model.addAttribute("startDate", subscription.getStartDate());
            model.addAttribute("endDate", subscription.getEndDate());
            model.addAttribute("diet", subscription.getDiet());
            model.addAttribute("diningType", subscription.getDiningType());
            model.addAttribute("basePrice", subscription.getBasePrice());
            model.addAttribute("deliveryCharge", subscription.getDeliveryCharge());
            model.addAttribute("totalPrice", subscription.getTotalPrice());
            model.addAttribute("paymentStatus", subscription.getPaymentStatus());
            model.addAttribute("subscriptionStatus", subscription.getSubscriptionStatus());

            return "subscription-confirmation";

        } catch (IllegalArgumentException e) {
            model.addAttribute("errorMessage", e.getMessage());
            return "plans";

        } catch (Exception e) {
            model.addAttribute("errorMessage",
                    "Unable to create your custom subscription. Please try again.");
            return "plans";
        }
    }
    
    @GetMapping("/subscribe/payment/success")
    public String showPaymentSuccess(
            @RequestParam("subscriptionCode") String subscriptionCode,
            @AuthenticationPrincipal UserDetails loggedInUser,
            Model model) {

        try {
            String email = loggedInUser.getUsername();

            Subscription subscription =
                    subscriptionService.getPaidSubscription(subscriptionCode, email);

            model.addAttribute("subscription", subscription);

            return "subscription-payment-success";

        } catch (Exception e) {
            return "redirect:/plans";
        }
    }
    
    @PostMapping("/subscribe/razorpay/create-order")
    @ResponseBody
    public ResponseEntity<?> createRazorpayOrder(
            @RequestParam String subscriptionCode,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        try {
            JSONObject order = razorpayPaymentService.createOrder(
                    subscriptionCode,
                    userDetails.getUsername()
            );

            return ResponseEntity.ok(order.toMap());

        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }
    
    @PostMapping("/subscribe/razorpay/verify")
    @ResponseBody
    public ResponseEntity<?> verifyRazorpayPayment(
            @RequestParam String subscriptionCode,
            @RequestBody Map<String, String> paymentData,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        try {
            razorpayPaymentService.verifyPayment(
                    subscriptionCode,
                    userDetails.getUsername(),
                    paymentData.get("razorpay_order_id"),
                    paymentData.get("razorpay_payment_id"),
                    paymentData.get("razorpay_signature")
            );

            return ResponseEntity.ok(
                    Map.of("success", true)
            );

        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "error", e.getMessage()));
        }
    }
}
