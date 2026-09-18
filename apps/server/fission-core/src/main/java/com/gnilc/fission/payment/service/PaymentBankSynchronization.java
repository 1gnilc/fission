package com.gnilc.fission.payment.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class PaymentBankSynchronization {
    private final PaymentBankService paymentBankService;

    public PaymentBankSynchronization(PaymentBankService paymentBankService) {
        this.paymentBankService = paymentBankService;
    }

    @Scheduled(fixedDelayString = "PT45M", initialDelayString = "PT45M")
    public void synchronize() {
        paymentBankService.synchronizeBanks();
    }
}
