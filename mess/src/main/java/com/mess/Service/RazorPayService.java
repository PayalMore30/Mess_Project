package com.mess.Service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

@Service
public class RazorPayService {

    @Value("${razorpay.key.id}")
    private String keyId;

    @Value("${razorpay.key.secret}")
    private String keySecret;

    private final RestClient restClient =
            RestClient.create();

    public String getKeyId() {
        return keyId;
    }

    public Map<?, ?> createRazorpayOrder(
            long amountInPaise,
            String receipt) {

        if (amountInPaise <= 0) {
            throw new IllegalArgumentException(
                    "Invalid payment amount."
            );
        }

        Map<String, Object> request = Map.of(
                "amount", amountInPaise,
                "currency", "INR",
                "receipt", receipt
        );

        try {
            Map<?, ?> response = restClient.post()
                    .uri("https://api.razorpay.com/v1/orders")
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(headers ->
                            headers.setBasicAuth(keyId, keySecret))
                    .body(request)
                    .retrieve()
                    .body(Map.class);

            if (response == null || response.get("id") == null) {
                throw new IllegalStateException(
                        "Razorpay did not return an order ID."
                );
            }

            return response;

        } catch (RestClientResponseException exception) {
            throw new IllegalStateException(
                    "Unable to create Razorpay order: "
                            + exception.getResponseBodyAsString()
            );
        }
    }

    public boolean verifySignature(
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature) {

        try {
            String payload =
                    razorpayOrderId + "|" + razorpayPaymentId;

            Mac mac = Mac.getInstance("HmacSHA256");

            SecretKeySpec secretKey = new SecretKeySpec(
                    keySecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );

            mac.init(secretKey);

            byte[] generatedHash = mac.doFinal(
                    payload.getBytes(StandardCharsets.UTF_8)
            );

            String generatedSignature =
                    HexFormat.of().formatHex(generatedHash);

            return MessageDigest.isEqual(
                    generatedSignature.getBytes(StandardCharsets.UTF_8),
                    razorpaySignature.getBytes(StandardCharsets.UTF_8)
            );

        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Payment signature verification failed.",
                    exception
            );
        }
    }
    
    public Map<?, ?> fetchPayment(String paymentId) {

        try {
            Map<?, ?> response = restClient.get()
                    .uri("https://api.razorpay.com/v1/payments/{id}", paymentId)
                    .headers(headers ->
                            headers.setBasicAuth(keyId, keySecret))
                    .retrieve()
                    .body(Map.class);

            if (response == null) {
                throw new IllegalStateException(
                        "Unable to retrieve payment details."
                );
            }

            return response;

        } catch (RestClientResponseException exception) {
            throw new IllegalStateException(
                    "Unable to verify Razorpay payment status."
            );
        }
    }
}


