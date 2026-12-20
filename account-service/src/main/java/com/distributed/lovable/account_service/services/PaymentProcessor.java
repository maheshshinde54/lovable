package com.distributed.lovable.account_service.services;


import com.distributed.lovable.account_service.dto.subscription.CheckoutRequest;
import com.distributed.lovable.account_service.dto.subscription.CheckoutResponse;
import com.distributed.lovable.account_service.dto.subscription.PortalResponse;
import com.stripe.model.StripeObject;

import java.util.Map;

public interface PaymentProcessor {
    CheckoutResponse createCheckoutSessionUrl(CheckoutRequest request);

    PortalResponse openCustomerPortal();

    void handleWebhookEvent(String type, StripeObject stripeObject, Map<String, String> metadata);
}

