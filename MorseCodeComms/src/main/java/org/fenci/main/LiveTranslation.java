package org.fenci.main;

import javax.sound.sampled.LineUnavailableException;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class LiveTranslation {

    private static final BlockingQueue<Long> beepQueue = new LinkedBlockingQueue<>();

    public static void main(String[] args) {

        Thread listenThread = new Thread(LiveTranslation::listenLoop, "listener");
        Thread understandThread = new Thread(LiveTranslation::understandLoop, "understander");

        listenThread.start();
        understandThread.start();

    }

    private static void listenLoop() {
        try {
            Listener.activeListening();
        } catch (LineUnavailableException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Thread 2: runs at the same time, handling beeps as soon as they arrive. */
    private static void understandLoop() {
        try {
            while (true) {
                // Sleeps (no CPU use) until the listener finishes a message.
                String pattern = Listener.patternsToTranslate.take();

                StringBuilder englishTranslation = new StringBuilder();
                for (String token : pattern.trim().split(" ")) {
                    if (token.equals("/")) {
                        englishTranslation.append(' ');          // word break
                    } else {
                        String letter = getStringFromPattern(token.split(""));
                        englishTranslation.append(letter == null ? "?" : letter);   // "?" = unknown pattern
                    }
                }
                System.out.println(englishTranslation);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String getStringFromPattern(String[] morseCode) {
        for (Map.Entry<String, String[]> entry : Speaker.dictionary.entrySet()) {
            if (Arrays.equals(entry.getValue(), morseCode)) {
                return entry.getKey();
            } else {
                return " "; //Return if it is /
            }
        }
        return null; // No matching Morse code found
    }
}
