package com.gnilc.fission.lottery.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class LotteryNumberGenerator {
    private static final String CHARACTERS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    public String generate() {
        while (true) {
            char[] characters = new char[LENGTH];
            boolean hasDigit = false;
            boolean hasLetter = false;
            for (int index = 0; index < LENGTH; index++) {
                char character = CHARACTERS.charAt(RANDOM.nextInt(CHARACTERS.length()));
                characters[index] = character;
                hasDigit |= character <= '9';
                hasLetter |= character >= 'A';
            }
            if (hasDigit && hasLetter) {
                return new String(characters);
            }
        }
    }
}
