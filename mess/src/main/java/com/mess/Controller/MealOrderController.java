
package com.mess.Controller;

import com.mess.Entity.CartItem;
import java.time.LocalDate;
import com.mess.Entity.FoodItem;
import com.mess.Entity.MealOrder;
import com.mess.Entity.MealOrderItem;
import com.mess.Repository.CartRepository;
import com.mess.Repository.FoodRepository;
import com.mess.Repository.MealOrderRepository;

import jakarta.transaction.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class MealOrderController {

	private final CartRepository cartRepository;
	private final FoodRepository foodRepository;
	private final MealOrderRepository orderRepository;
	
    

	public MealOrderController(
	        CartRepository cartRepository,
	        FoodRepository foodRepository,
	        MealOrderRepository orderRepository) {

	    this.cartRepository = cartRepository;
	    this.foodRepository = foodRepository;
	    this.orderRepository = orderRepository;
	    
	}

    @PostMapping("/place")
    @Transactional
    public ResponseEntity<?> placeOrder(
            @RequestBody CheckoutRequest request,
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("message", "Please log in to place an order."));
        }

        if (request == null
                || blank(request.customerName())
                || blank(request.phone())
                || !request.phone().matches("[0-9]{10}")
                || blank(request.address())
                || blank(request.city())
                || blank(request.pincode())
                || !request.pincode().matches("[0-9]{6}")
                || !"Cash".equals(request.paymentMethod())) {

            return ResponseEntity.badRequest()
                    .body(Map.of("message",
                            "Please enter valid checkout details."));
        }

        if (request.email() != null
                && !request.email().isBlank()
                && !request.email().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Please enter a valid email address."));
        }

        String username = authentication.getName();
        List<CartItem> cartItems = cartRepository.findByUsername(username);

        if (cartItems.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Your cart is empty."));
        }

        try {
            MealOrder order = new MealOrder();
            order.setUsername(username);
            order.setCustomerName(request.customerName().trim());
            order.setPhone(request.phone().trim());
            order.setEmail(request.email() == null ? "" : request.email().trim());
            order.setAddress(request.address().trim());
            order.setCity(request.city().trim());
            order.setPincode(request.pincode().trim());
            order.setPaymentMethod(request.paymentMethod());

            // This is a temporary checkout. No money is charged.
            order.setPaymentStatus(
                    "Cash".equals(request.paymentMethod())
                            ? "PAY_AT_MESS"
                            : "PENDING");

            order.setOrderStatus("CONFIRMED");

            double subtotal = 0.0;

            for (CartItem cartItem : cartItems) {
                FoodItem food = foodRepository
                        .findById(cartItem.getFoodId())
                        .orElse(null);

                if (food == null || !food.isAvailable()) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("message",
                                    "An item in your cart is unavailable. Please refresh your cart."));
                }

                if (cartItem.getQuantity() < 1) {
                    return ResponseEntity.badRequest()
                            .body(Map.of("message",
                                    "An item has an invalid quantity."));
                }

                double currentPrice = food.getPrice();
                subtotal += currentPrice * cartItem.getQuantity();

                MealOrderItem item = new MealOrderItem();
                item.setFoodId(food.getId());
                item.setName(food.getName());
                item.setPrice(currentPrice);
                item.setQuantity(cartItem.getQuantity());
                item.setImageUrl(food.getImageUrl());

                order.addItem(item);
            }

            // Delivery is ₹40 below ₹500; free for ₹500 or more.
            double deliveryCharge = subtotal > 0 && subtotal < 500 ? 40.0 : 0.0;

            order.setSubtotal(subtotal);
            order.setDeliveryCharge(deliveryCharge);
            order.setTotalAmount(subtotal + deliveryCharge);

            // Save order and order items together.
            MealOrder savedOrder = orderRepository.saveAndFlush(order);
            
            // Delete the cart only after the order has been saved.
            cartRepository.deleteByUsername(username);

            return ResponseEntity.ok(Map.of(
                    "message", "Order confirmed successfully!",
                    "orderId", savedOrder.getId(),
                    "orderStatus", savedOrder.getOrderStatus(),
                    "paymentStatus", savedOrder.getPaymentStatus(),
                    "totalAmount", savedOrder.getTotalAmount()
            ));

        } catch (Exception exception) {
            // Log the actual exception in your application logs when debugging.
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("message",
                            "We couldn't place your order. Please try again."));
        }
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    public record CheckoutRequest(
            String customerName,
            String phone,
            String email,
            String address,
            String city,
            String pincode,
            String paymentMethod) {
    }
}
