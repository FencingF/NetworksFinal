package org.fenci.main;

import javax.sound.sampled.LineUnavailableException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class LiveTranslation {

    private static final BlockingQueue<Long> beepQueue = new LinkedBlockingQueue<>();

    private static final Map<String, String> dictionary = new HashMap<>();

    public static Thread understandThread;

    static {
        initiateDictionary();
    }

    public static void main(String[] args) {

        understandThread = new Thread(LiveTranslation::understandLoop, "understander");

        Thread listenThread = new Thread(LiveTranslation::listenLoop, "listener");
        listenThread.start();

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
            // Sleeps (no CPU use) until the listener finishes a message.
            //                String pattern = Listener.patternsToTranslate.take();
            //                System.out.println(pattern);
//            String pattern = "... -.- .. -... / -.. ..";
            for (String pattern : Listener.patternsToTranslate.stream().toList()) {
                StringBuilder englishTranslation = new StringBuilder();
                for (String token : pattern.trim().split(" ")) {
                    if (token.equals("/")) {
                        englishTranslation.append(' ');          // word break
                    } else {
                        String letter = getStringFromPattern(token.split(""));
                        englishTranslation.append(letter == null ? "?" : letter);   // "?" = unknown pattern
                    }
                }
                Listener.patternsToTranslate.remove(pattern);
                System.out.println(englishTranslation);
            }
        }
        catch (Exception e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String getStringFromPattern(String[] morseCode) {
        return dictionary.get(String.join("", morseCode));
    }

    private static void initiateDictionary() {
        dictionary.put(".-", "A");
        dictionary.put("-...", "B");
        dictionary.put("-.-.", "C");
        dictionary.put("-..", "D");
        dictionary.put(".", "E");
        dictionary.put("..-.", "F");
        dictionary.put("--.", "G");
        dictionary.put("....", "H");
        dictionary.put("..", "I");
        dictionary.put(".---", "J");
        dictionary.put("-.-", "K");
        dictionary.put(".-..", "L");
        dictionary.put("--", "M");
        dictionary.put("-.", "N");
        dictionary.put("---", "O");
        dictionary.put(".--.", "P");
        dictionary.put("--.-", "Q");
        dictionary.put(".-.", "R");
        dictionary.put("...", "S");
        dictionary.put("-", "T");
        dictionary.put("..-", "U");
        dictionary.put("...-", "V");
        dictionary.put(".--", "W");
        dictionary.put("-..-", "X");
        dictionary.put("-.--", "Y");
        dictionary.put("--..", "Z");

        dictionary.put("-----", "0");
        dictionary.put(".----", "1");
        dictionary.put("..---", "2");
        dictionary.put("...--", "3");
        dictionary.put("....-", "4");
        dictionary.put(".....", "5");
        dictionary.put("-....", "6");
        dictionary.put("--...", "7");
        dictionary.put("---..", "8");
        dictionary.put("----.", "9");

        dictionary.put("#", " "); // Custom space character
    }
}
