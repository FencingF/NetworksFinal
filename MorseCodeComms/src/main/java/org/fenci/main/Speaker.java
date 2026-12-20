package org.fenci.main;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import java.util.*;

public class Speaker {

//- 120 ms = Dot (.)
//- 360 ms = Dash (-)
//- 120 ms silence = Between elements of a letter
//- 360 ms silence = Between letters
//- 840 ms silence = Between words

    private static final Map<String, String[]> dictionary = new HashMap<>();

    static {
        initiateDictionary();
    }

    public static void main(String[] args) throws LineUnavailableException, InterruptedException {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println("Enter a string for power shell commands start with \"ps \": ");
            String input = scanner.nextLine();
            sayString(input);
            Thread.sleep(3000); //In order for the speaker to not start again until the translation is done
        }
    }

    public static void sayString(String word) throws LineUnavailableException, InterruptedException {
        List<String[]> wordPattern = getPatternForWord(word.toUpperCase());
        System.out.println(wordPattern.size());
        for (String[] letterPattern : wordPattern) {
            for (int i = 0; i < letterPattern.length; i++) {
                System.out.println(letterPattern[i]);
                if (Objects.equals(letterPattern[i], ".")) {
                    beepDot();
                    Thread.sleep(120); //Between elements of letter
                } else if (Objects.equals(letterPattern[i], "-")) {
                    beepDash();
                    Thread.sleep(120); //Between elements of letter
                } else if (Objects.equals(letterPattern[i], "#")) {
                    Thread.sleep(840); //Between words
                }
            }
            Thread.sleep(360); //Between letters
        }
    }

    private static List<String[]> getPatternForWord(String word) {
        List<String[]> wordPattern = new ArrayList<>();
        char[] individualLetters = word.toCharArray();

        for (char letter : individualLetters) {
            String[] pattern = dictionary.get(String.valueOf(letter));
            wordPattern.add(pattern);
        }
        return wordPattern;
    }

    public static void beepDot() throws LineUnavailableException {
        beep(120);
    }

    public static void beepDash() throws LineUnavailableException {
        beep(360);
    }

    private static void beep(int duration) throws LineUnavailableException {
        float sampleRate = 44100;
        int frequency = 800;

        AudioFormat format = new AudioFormat(sampleRate, 8, 1, true, false);
        SourceDataLine line = AudioSystem.getSourceDataLine(format);
        line.open(format);
        line.start();

        byte[] buffer = new byte[(int) (sampleRate * duration / 1000)];

        for (int i = 0; i < buffer.length; i++) {
            double angle = 2.0 * Math.PI * frequency * i / sampleRate;
            buffer[i] = (byte) (Math.sin(angle) * 100);
        }

        line.write(buffer, 0, buffer.length);
        line.drain();
        line.close();
    }

    private static void initiateDictionary() {
        dictionary.put("A", new String[] {".", "-"});
        dictionary.put("B", new String[] {"-", ".", ".", "."});
        dictionary.put("C", new String[] {"-", ".", "-", "."});
        dictionary.put("D", new String[] {"-", ".", "."});
        dictionary.put("E", new String[] {"."});
        dictionary.put("F", new String[] {".", ".", "-", "."});
        dictionary.put("G", new String[] {"-", "-", "."});
        dictionary.put("H", new String[] {".", ".", ".", "."});
        dictionary.put("I", new String[] {".", "."});
        dictionary.put("J", new String[] {".", "-", "-", "-"});
        dictionary.put("K", new String[] {"-", ".", "-"});
        dictionary.put("L", new String[] {".", "-", ".", "."});
        dictionary.put("M", new String[] {"-", "-"});
        dictionary.put("N", new String[] {"-", "."});
        dictionary.put("O", new String[] {"-", "-", "-"});
        dictionary.put("P", new String[] {".", "-", "-", "."});
        dictionary.put("Q", new String[] {"-", "-", ".", "-"});
        dictionary.put("R", new String[] {".", "-", "."});
        dictionary.put("S", new String[] {".", ".", "."});
        dictionary.put("T", new String[] {"-"});
        dictionary.put("U", new String[] {".", ".", "-"});
        dictionary.put("V", new String[] {".", ".", ".", "-"});
        dictionary.put("W", new String[] {".", "-", "-"});
        dictionary.put("X", new String[] {"-", ".", ".", "-"});
        dictionary.put("Y", new String[] {"-", ".", "-", "-"});
        dictionary.put("Z", new String[] {"-", "-", ".", "."});

        dictionary.put("0", new String[] {"-", "-", "-", "-", "-"});
        dictionary.put("1", new String[] {".", "-", "-", "-", "-"});
        dictionary.put("2", new String[] {".", ".", "-", "-", "-"});
        dictionary.put("3", new String[] {".", ".", ".", "-", "-"});
        dictionary.put("4", new String[] {".", ".", ".", ".", "-"});
        dictionary.put("5", new String[] {".", ".", ".", ".", "."});
        dictionary.put("6", new String[] {"-", ".", ".", ".", "."});
        dictionary.put("7", new String[] {"-", "-", ".", ".", "."});
        dictionary.put("8", new String[] {"-", "-", "-", ".", "."});
        dictionary.put("9", new String[] {"-", "-", "-", "-", "."});

        //Custom Punctuation
        dictionary.put(".", new String[] {".", "-", ".", "-", ".", "-"});
        dictionary.put(",", new String[] {"-", "-", ".", ".", "-", "-"});
        dictionary.put("?", new String[] {".", ".", "-", "-", ".", "."});
        dictionary.put("'", new String[] {".", "-", "-", "-", "-", "."});
        dictionary.put("!", new String[] {"-", ".", "-", ".", "-", "-"});
        dictionary.put("/", new String[] {"-", ".", ".", "-", "."});
        dictionary.put("(", new String[] {"-", ".", "-", "-", "."});
        dictionary.put(")", new String[] {"-", ".", "-", "-", ".", "-"});
        dictionary.put("\"", new String[] {".", "-", ".", ".", "-", "."});
        dictionary.put(":", new String[] {"-", "-", "-", ".", ".", "."});
        dictionary.put(";", new String[] {"-", ".", "-", ".", "-", "."});
        dictionary.put("=", new String[] {"-", ".", ".", ".", "-"});
        dictionary.put("+", new String[] {".", "-", ".", "-", "."});
        dictionary.put("-", new String[] {"-", ".", ".", ".", ".", "-"});
        dictionary.put("_", new String[] {".", ".", "-", "-", ".", "-"});
        dictionary.put("$", new String[] {".", ".", ".", "-", ".", ".", "-"});
        dictionary.put("@", new String[] {".", "-", "-", ".", "-", "."});
        dictionary.put("&", new String[] {".", "-", ".", ".", "."});

        dictionary.put(" ", new String[] {"#"}); //custom space character
    }
}
