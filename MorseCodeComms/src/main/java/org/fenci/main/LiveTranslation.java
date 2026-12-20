package org.fenci.main;

import javax.sound.sampled.LineUnavailableException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class LiveTranslation {

    private static final Map<String, String> dictionary = new HashMap<>();

    static {
        initiateDictionary();
    }

    public static void main(String[] args) {

        Thread understandThread = new Thread(LiveTranslation::understandLoop, "understander");
        understandThread.start();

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
            while (!Thread.currentThread().isInterrupted()) {

                // Wait until the listener adds a completed message
                String pattern = Listener.patternsToTranslate.take();

                StringBuilder englishTranslation = new StringBuilder();

                for (String token : pattern.trim().split(" ")) {
                    if (token.equals("/")) {
                        englishTranslation.append(' ');
                    } else {
                        String letter = getStringFromPattern(token.split(""));
                        englishTranslation.append(letter == null ? "?" : letter);
                    }
                }

                System.out.println("Received: " + englishTranslation);

                //if a command is recieved to be executed
                if (Objects.equals(englishTranslation.toString().split(" ")[0], "PS")) {
                    String command = englishTranslation.toString().substring(englishTranslation.toString().indexOf(" ") + 1);
                    executePowerShell(command);
                }
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void executePowerShell(String command) {
        try {
            ProcessBuilder process = new ProcessBuilder("powershell.exe", "-NoProfile", "-Command", command
            );

            process.redirectErrorStream(true);

            Process p = process.start();

            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));

            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println(line);
            }

            p.waitFor();

        } catch (Exception e) {
            e.printStackTrace();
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

        // Punctuation
        dictionary.put(".-.-.-", ".");
        dictionary.put("--..--", ",");
        dictionary.put("..--..", "?");
        dictionary.put(".----.", "'");
        dictionary.put("-.-.--", "!");
        dictionary.put("-..-.", "/");
        dictionary.put("-.--.", "(");
        dictionary.put("-.--.-", ")");
        dictionary.put(".-..-.", "\"");
        dictionary.put("---...", ":");
        dictionary.put("-.-.-.", ";");
        dictionary.put("-...-", "=");
        dictionary.put(".-.-.", "+");
        dictionary.put("-....-", "-");
        dictionary.put("..--.-", "_");
        dictionary.put("...-..-", "$");
        dictionary.put(".--.-.", "@");
        dictionary.put(".-...", "&");

        dictionary.put("#", " "); // Custom space character
    }
}
