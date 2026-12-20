
package com.mess.Controller;

import com.mess.Entity.FoodItem;
import com.mess.Entity.MealOrder;
import com.mess.Entity.MealOrderItem;
import com.mess.Repository.FoodRepository;
import com.mess.Repository.MealOrderRepository;

import jakarta.transaction.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class BuyNowController {

    private final FoodRepository foodRepository;
    private final MealOrderRepository orderRepository;

    public BuyNowController(
            FoodRepository foodRepository,
            MealOrderRepository orderRepository) {
        this.foodRepository = foodRepository;
        this.orderRepository = orderRepository;
    }

    public record BuyNowRequest(
            Long foodId,
            Integer quantity,
            String customerName,
            String phone,
            String email,
            String address,
            String city,
            String pincode,
            String paymentMethod) {
    }

    @PostMapping("/buy-now")
    @Transactional
    public ResponseEntity<Map<String, Object>> buyNow(
            @RequestBody BuyNowRequest request,
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return error(HttpStatus.UNAUTHORIZED,
                    "Please log in before placing your order.");
        }

        if (request == null || request.foodId() == null
                || request.quantity() == null
                || request.quantity() < 1
                || request.quantity() > 20) {
            return error(HttpStatus.BAD_REQUEST,
                    "Please select a valid food item and quantity.");
        }

        if (blank(request.customerName())
                || blank(request.phone())
                || blank(request.address())
                || blank(request.city())
                || blank(request.pincode())) {
            return error(HttpStatus.BAD_REQUEST,
                    "Please complete all required checkout fields.");
        }

        if (!request.phone().matches("[0-9]{10}")) {
            return error(HttpStatus.BAD_REQUEST,
                    "Enter a valid 10-digit mobile number.");
        }

        if (!request.pincode().matches("[0-9]{6}")) {
            return error(HttpStatus.BAD_REQUEST,
                    "Enter a valid 6-digit PIN code.");
        }

        if (!blank(request.email())
                && !request.email().matches(
                        "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            return error(HttpStatus.BAD_REQUEST,
                    "Enter a valid email address.");
        }

        if (request.paymentMethod() == null
                || !java.util.Set.of("UPI", "Card", "Cash")
                        .contains(request.paymentMethod())) {
            return error(HttpStatus.BAD_REQUEST,
                    "Please select a valid payment method.");
        }

        FoodItem food = foodRepository.findById(request.foodId())
                .orElse(null);

        if (food == null) {
            return error(HttpStatus.NOT_FOUND,
                    "The selected food item was not found.");
        }

        if (!food.isAvailable()) {
            return error(HttpStatus.BAD_REQUEST,
                    "This food item is currently unavailable.");
        }

        String username = authentication.getName();

        double subtotal = food.getPrice() * request.quantity();
        double deliveryCharge =
                subtotal > 0 && subtotal < 500 ? 40.0 : 0.0;
        double total = subtotal + deliveryCharge;

        MealOrder order = new MealOrder();
        order.setUsername(username);
        order.setCustomerName(request.customerName().trim());
        order.setPhone(request.phone().trim());
        order.setEmail(request.email() == null
                ? "" : request.email().trim());
        order.setAddress(request.address().trim());
        order.setCity(request.city().trim());
        order.setPincode(request.pincode().trim());
        order.setPaymentMethod(request.paymentMethod());
        order.setPaymentStatus(
                "Cash".equals(request.paymentMethod())
                        ? "PAY_AT_MESS" : "PENDING");
        order.setOrderStatus("CONFIRMED");
        order.setSubtotal(subtotal);
        order.setDeliveryCharge(deliveryCharge);
        order.setTotalAmount(total);

        MealOrderItem orderItem = new MealOrderItem();
        orderItem.setFoodId(food.getId());
        orderItem.setName(food.getName());
        orderItem.setPrice(food.getPrice());
        orderItem.setQuantity(request.quantity());
        orderItem.setImageUrl(food.getImageUrl());

        order.addItem(orderItem);

        MealOrder savedOrder = orderRepository.saveAndFlush(order);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("message", "Order placed successfully.");
        result.put("orderId", savedOrder.getId());
        result.put("orderStatus", savedOrder.getOrderStatus());
        result.put("paymentStatus", savedOrder.getPaymentStatus());
        result.put("subtotal", subtotal);
        result.put("deliveryCharge", deliveryCharge);
        result.put("totalAmount", total);

        return ResponseEntity.ok(result);
    }

    private boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private ResponseEntity<Map<String, Object>> error(
            HttpStatus status, String message) {

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", message);

        return ResponseEntity.status(status).body(body);
    }
}
