
package com.mess.Controller;

import com.mess.Entity.CartItem;
import com.mess.Entity.FoodItem;
import com.mess.Entity.MealOrder;
import com.mess.Entity.MealOrderItem;
import com.mess.Repository.CartRepository;
import com.mess.Repository.FoodRepository;
import com.mess.Repository.MealOrderRepository;
import com.mess.Service.RazorPayService;

import jakarta.transaction.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments/razorpay")
public class RazorPayPaymentController {

    private final CartRepository cartRepository;
    private final FoodRepository foodRepository;
    private final MealOrderRepository orderRepository;
    private final RazorPayService razorpayService;

    public RazorPayPaymentController(
            CartRepository cartRepository,
            FoodRepository foodRepository,
            MealOrderRepository orderRepository,
            RazorPayService razorpayService) {

        this.cartRepository = cartRepository;
        this.foodRepository = foodRepository;
        this.orderRepository = orderRepository;
        this.razorpayService = razorpayService;
    }

    // ==========================================
    // CREATE RAZORPAY ORDER
    // ==========================================

    @PostMapping("/create-order")
    @Transactional
    public ResponseEntity<?> createOrder(
            @RequestBody CheckoutRequest request,
            Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message", "Please log in to continue."
                    ));
        }

        if (!validRequest(request)) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message", "Please enter valid checkout details."
                    ));
        }

        if (!List.of("UPI", "Card").contains(request.paymentMethod())) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message", "Please select UPI or Card payment."
                    ));
        }

        String username = authentication.getName();

        List<CartItem> cartItems =
                cartRepository.findByUsername(username);

        if (cartItems.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message", "Your cart is empty."
                    ));
        }

        try {

            MealOrder order = new MealOrder();

            order.setUsername(username);
            order.setCustomerName(request.customerName().trim());
            order.setPhone(request.phone().trim());

            order.setEmail(
                    request.email() == null
                            ? ""
                            : request.email().trim()
            );

            order.setAddress(request.address().trim());
            order.setCity(request.city().trim());
            order.setPincode(request.pincode().trim());

            order.setPaymentMethod(request.paymentMethod());
            order.setPaymentStatus("PENDING");
            order.setOrderStatus("PENDING_PAYMENT");

            double subtotal = 0.0;

            for (CartItem cartItem : cartItems) {

                if (cartItem.getQuantity() < 1) {
                    return ResponseEntity.badRequest()
                            .body(Map.of(
                                    "message", "Invalid item quantity."
                            ));
                }

                FoodItem food = foodRepository
                        .findById(cartItem.getFoodId())
                        .orElse(null);

                if (food == null || !food.isAvailable()) {
                    return ResponseEntity.badRequest()
                            .body(Map.of(
                                    "message",
                                    "An item in your cart is unavailable. Please refresh your cart."
                            ));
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

            // Delivery charge calculation
            double deliveryCharge =
                    subtotal > 0 && subtotal < 500 ? 40.0 : 0.0;

            double totalAmount = subtotal + deliveryCharge;

            order.setSubtotal(subtotal);
            order.setDeliveryCharge(deliveryCharge);
            order.setTotalAmount(totalAmount);

            // Convert rupees into paise
            long amountInPaise = BigDecimal.valueOf(totalAmount)
                    .movePointRight(2)
                    .longValueExact();

            String receipt = "mess_" + UUID.randomUUID()
                    .toString()
                    .replace("-", "")
                    .substring(0, 20);

            // Create Razorpay order
            Map<?, ?> razorpayOrder =
                    razorpayService.createRazorpayOrder(
                            amountInPaise,
                            receipt
                    );

            String razorpayOrderId =
                    razorpayOrder.get("id").toString();

            order.setRazorpayOrderId(razorpayOrderId);

            // Save pending order
            MealOrder savedOrder =
                    orderRepository.saveAndFlush(order);

            // Cart is NOT deleted here.
            // It will be deleted after successful payment verification.

            return ResponseEntity.ok(Map.of(
                    "message", "Payment order created.",
                    "localOrderId", savedOrder.getId(),
                    "razorpayOrderId", razorpayOrderId,
                    "keyId", razorpayService.getKeyId(),
                    "amount", amountInPaise,
                    "currency", "INR",
                    "customerName", savedOrder.getCustomerName(),
                    "phone", savedOrder.getPhone(),
                    "email", savedOrder.getEmail(),
                    "paymentMethod", savedOrder.getPaymentMethod()
            ));

        } catch (Exception exception) {

            exception.printStackTrace();

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "message",
                            "Unable to create payment order. Please try again."
                    ));
        }
    }

    // ==========================================
    // VERIFY RAZORPAY PAYMENT
    // ==========================================

    @PostMapping("/verify")
    @Transactional
    public ResponseEntity<?> verifyPayment(
            @RequestBody VerifyPaymentRequest request,
            Authentication authentication) {

        if (!isLoggedIn(authentication)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message", "Please log in to continue."
                    ));
        }

        if (request == null
                || blank(request.razorpayOrderId())
                || blank(request.razorpayPaymentId())
                || blank(request.razorpaySignature())) {

            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "message",
                            "Payment verification details are missing."
                    ));
        }

        String username = authentication.getName();

        try {

            MealOrder order = orderRepository
                    .findByRazorpayOrderIdAndUsername(
                            request.razorpayOrderId(),
                            username
                    )
                    .orElse(null);

            if (order == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .body(Map.of(
                                "message", "Order not found."
                        ));
            }

            // Check whether payment was already verified
            if ("PAID".equalsIgnoreCase(order.getPaymentStatus())) {

                return ResponseEntity.ok(Map.of(
                        "message", "Payment already verified.",
                        "orderId", order.getId(),
                        "paymentStatus", order.getPaymentStatus(),
                        "orderStatus", order.getOrderStatus(),
                        "totalAmount", order.getTotalAmount()
                ));
            }

            // STEP 1: Verify Razorpay signature
            boolean validSignature =
                    razorpayService.verifySignature(
                            request.razorpayOrderId(),
                            request.razorpayPaymentId(),
                            request.razorpaySignature()
                    );

            if (!validSignature) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "message",
                                "Payment signature verification failed."
                        ));
            }

            // ==========================================
            // STEP 2: FETCH PAYMENT DETAILS FROM RAZORPAY
            // ==========================================

            Map<?, ?> payment = razorpayService.fetchPayment(
                    request.razorpayPaymentId()
            );

            // Expected amount from saved database order (in paise)
            long expectedAmount = BigDecimal.valueOf(
                    order.getTotalAmount()
            )
                    .movePointRight(2)
                    .longValueExact();

            // Check payment status, order ID, amount and currency
            boolean validPayment =
                    "captured".equals(payment.get("status"))

                    && request.razorpayOrderId().equals(
                            String.valueOf(payment.get("order_id"))
                    )

                    && payment.get("amount") instanceof Number amount
                    && amount.longValue() == expectedAmount

                    && "INR".equals(payment.get("currency"));

            if (!validPayment) {

                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "message",
                                "Payment is not captured or payment details do not match."
                        ));
            }

            // ==========================================
            // STEP 3: SAVE PAYMENT DETAILS
            // ==========================================

            order.setRazorpayPaymentId(
                    request.razorpayPaymentId()
            );

            order.setRazorpaySignature(
                    request.razorpaySignature()
            );

            // ==========================================
            // STEP 4: CONFIRM ORDER AFTER VERIFICATION
            // ==========================================

            order.setPaymentStatus("PAID");
            order.setOrderStatus("CONFIRMED");

            orderRepository.saveAndFlush(order);

            // ==========================================
            // STEP 5: CLEAR CART AFTER SUCCESSFUL PAYMENT
            // ==========================================

            cartRepository.deleteByUsername(username);

            return ResponseEntity.ok(Map.of(
                    "message", "Payment successful. Order confirmed!",
                    "orderId", order.getId(),
                    "paymentStatus", order.getPaymentStatus(),
                    "orderStatus", order.getOrderStatus(),
                    "totalAmount", order.getTotalAmount()
            ));

        } catch (Exception exception) {

            exception.printStackTrace();

            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of(
                            "message",
                            "Unable to verify payment. Please contact the mess."
                    ));
        }
    }

    // ==========================================
    // VALIDATION HELPERS
    // ==========================================

    private boolean isLoggedIn(Authentication authentication) {

        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private boolean validRequest(CheckoutRequest request) {

        return request != null
                && !blank(request.customerName())
                && !blank(request.phone())
                && request.phone().matches("[0-9]{10}")
                && !blank(request.address())
                && !blank(request.city())
                && !blank(request.pincode())
                && request.pincode().matches("[0-9]{6}")
                && (request.email() == null
                    || request.email().isBlank()
                    || request.email().matches(
                            "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"
                    ));
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    // ==========================================
    // REQUEST RECORDS
    // ==========================================

    public record CheckoutRequest(
            String customerName,
            String phone,
            String email,
            String address,
            String city,
            String pincode,
            String paymentMethod
    ) {}

    public record VerifyPaymentRequest(
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature
    ) {}
}
