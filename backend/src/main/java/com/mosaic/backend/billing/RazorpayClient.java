package com.mosaic.backend.billing;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

@Slf4j
@Component
public class RazorpayClient {

    private final RestClient http = RestClient.create("https://api.razorpay.com/v1");
    private final String keyId;
    private final String keySecret;

    public RazorpayClient(@Value("${mosaic.razorpay.key-id:}") String keyId,
                          @Value("${mosaic.razorpay.key-secret:}") String keySecret) {
        this.keyId = keyId;
        this.keySecret = keySecret;
    }

    public String keyId() {
        return keyId;
    }

    // Creates an order at Razorpay and returns its id (order_xxxx). The amount is decided by OUR server.
    public String createOrder(int amountPaise, String receipt, Long companyId) {
        requireConfigured();
        Map<String, Object> body = Map.of(
                "amount", amountPaise,
                "currency", "INR",
                "receipt", receipt,
                "notes", Map.of("companyId", String.valueOf(companyId)));
        try {
            Map<?, ?> res = http.post().uri("/orders")
                    .headers(h -> h.setBasicAuth(keyId, keySecret))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            Object id = res == null ? null : res.get("id");
            if (id == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment provider gave no order id");
            }
            return String.valueOf(id);
        } catch (RestClientResponseException e) {
            log.warn("Razorpay order failed: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment provider rejected the request");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not reach the payment provider");
        }
    }

    // Razorpay signs "orderId|paymentId" with our key secret (HMAC SHA256, hex).
    public boolean validSignature(String orderId, String paymentId, String signature) {
        requireConfigured();
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8));
            String expected = HexFormat.of().formatHex(hash);
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                                         signature.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    private void requireConfigured() {
        if (keyId == null || keyId.isBlank() || keySecret == null || keySecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Billing is not configured");
        }
    }
}