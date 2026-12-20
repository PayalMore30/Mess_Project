
package com.mess.Service;

import com.mess.Entity.Subscription;
import com.mess.Repository.SubscriptionRepository;
import com.razorpay.Order;
import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

@Service
public class RazorpayPaymentService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionService subscriptionService;
    private final RazorpayClient razorpayClient;

    @Value("${razorpay.key.id}")
    private String keyId;

    @Value("${razorpay.key.secret}")
    private String keySecret;

    public RazorpayPaymentService(
            SubscriptionRepository subscriptionRepository,
            SubscriptionService subscriptionService,
            @Value("${razorpay.key.id}") String keyId,
            @Value("${razorpay.key.secret}") String keySecret
    ) throws RazorpayException {

        this.subscriptionRepository = subscriptionRepository;
        this.subscriptionService = subscriptionService;
        this.keyId = keyId;
        this.keySecret = keySecret;
        this.razorpayClient = new RazorpayClient(keyId, keySecret);
    }


public JSONObject createOrder(String subscriptionCode, String email)
        throws RazorpayException {

    Subscription subscription = getSubscription(subscriptionCode, email);

    if ("PAID".equalsIgnoreCase(subscription.getPaymentStatus())) {
        throw new IllegalStateException("Subscription is already paid.");
    }

    BigDecimal totalPrice = subscription.getTotalPrice();

    if (totalPrice == null ||
            totalPrice.compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalStateException("Invalid subscription amount.");
    }

    long amountInPaise = totalPrice
            .multiply(BigDecimal.valueOf(100))
            .longValueExact();

    JSONObject orderRequest = new JSONObject();

    orderRequest.put("amount", (Object) Long.valueOf(amountInPaise));
    orderRequest.put("currency", (Object) "INR");
    orderRequest.put("receipt", (Object) subscriptionCode);

    JSONObject notes = new JSONObject();

    notes.put("subscriptionCode", (Object) subscriptionCode);
    notes.put("customerEmail", (Object) email);

    orderRequest.put("notes", (Object) notes);

    Order order = razorpayClient.orders.create(orderRequest);

    JSONObject response = new JSONObject();

    response.put("key", (Object) keyId);
    response.put("orderId", (Object) order.get("id"));
    response.put("amount", (Object) order.get("amount"));
    response.put("currency", (Object) order.get("currency"));
    response.put("subscriptionCode", (Object) subscriptionCode);

    response.put("customerName",
            (Object) subscription.getCustomerName());

    // Use the actual getter names from your Subscription entity.
    response.put("customerEmail",
            (Object) subscription.getEmail());

    response.put("customerMobile",
            (Object) subscription.getMobile());

    return response;
}


    @Transactional
    public void verifyPayment(
            String subscriptionCode,
            String email,
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature
    ) throws RazorpayException {

        Subscription subscription = getSubscription(subscriptionCode, email);

        // If already paid, don't activate it again or process another payment.
        if ("PAID".equalsIgnoreCase(subscription.getPaymentStatus())) {
            return;
        }

        // Verify the signature returned by Razorpay Checkout.
        JSONObject signatureData = new JSONObject();
        signatureData.put("razorpay_order_id", razorpayOrderId);
        signatureData.put("razorpay_payment_id", razorpayPaymentId);
        signatureData.put("razorpay_signature", razorpaySignature);

        boolean signatureValid =
                Utils.verifyPaymentSignature(signatureData, keySecret);

        if (!signatureValid) {
            throw new IllegalArgumentException("Invalid Razorpay payment signature.");
        }

        // Fetch order directly from Razorpay.

     // Fetch order directly from Razorpay.
     Order order = razorpayClient.orders.fetch(razorpayOrderId);

     // Convert Razorpay Order into JSONObject.
     JSONObject orderJson = order.toJson();

     long expectedAmount = subscription.getTotalPrice()
             .multiply(BigDecimal.valueOf(100))
             .longValueExact();

     // Verify order receipt.
     if (!subscriptionCode.equals(orderJson.getString("receipt"))) {
         throw new IllegalArgumentException(
                 "Razorpay order does not belong to this subscription.");
     }

     // Verify order amount.
     if (orderJson.getLong("amount") != expectedAmount) {
         throw new IllegalArgumentException(
                 "Razorpay order amount does not match subscription amount.");
     }

     // Verify currency.
     if (!"INR".equalsIgnoreCase(orderJson.getString("currency"))) {
         throw new IllegalArgumentException("Invalid payment currency.");
     }

     // Verify subscription notes.
     JSONObject notes = orderJson.optJSONObject("notes");

     if (notes == null) {
         throw new IllegalArgumentException("Order notes are missing.");
     }

     if (!subscriptionCode.equals(notes.optString("subscriptionCode"))) {
         throw new IllegalArgumentException("Subscription reference mismatch.");
     }

     if (!email.equalsIgnoreCase(notes.optString("customerEmail"))) {
         throw new IllegalArgumentException("Customer email mismatch.");
     }

     // Fetch payment directly from Razorpay.
     Payment payment = razorpayClient.payments.fetch(razorpayPaymentId);

     // Convert Razorpay Payment into JSONObject.
     JSONObject paymentJson = payment.toJson();

     // Verify payment belongs to the order.
     if (!razorpayOrderId.equals(paymentJson.getString("order_id"))) {
         throw new IllegalArgumentException(
                 "Payment does not belong to the Razorpay order.");
     }

     // Verify payment amount.
     if (paymentJson.getLong("amount") != expectedAmount) {
         throw new IllegalArgumentException(
                 "Payment amount does not match subscription amount.");
     }

     // Verify currency.
     if (!"INR".equalsIgnoreCase(paymentJson.getString("currency"))) {
         throw new IllegalArgumentException("Invalid payment currency.");
     }

     // Only captured payments activate the subscription.
     if (!"captured".equalsIgnoreCase(paymentJson.getString("status"))) {
         throw new IllegalStateException(
                 "Payment has not been captured successfully.");
     }

     // Reuse existing subscription business logic.
     subscriptionService.completeDemoPayment(subscriptionCode, email);

    }

    private Subscription getSubscription(String subscriptionCode, String email) {

        Optional<Subscription> result =
                subscriptionRepository.findBySubscriptionCodeAndUser_Email(
                        subscriptionCode, email);

        return result.orElseThrow(() ->
                new IllegalArgumentException("Subscription not found."));
    }
}
