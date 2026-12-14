package org.fenci.main;

import javax.sound.sampled.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Listens to a microphone, detects the 800 Hz beeps produced by Speaker,
 * and prints whether each one is a DOT or a DASH.
 *
 * Usage:
 *   Listener                 -> use default microphone
 *   Listener --list          -> list available input devices
 *   Listener <number>        -> use input device with that number
 *   Listener [<number>] --debug -> also print live signal levels
 *   Listener --threshold 200    -> beeps this many ms or longer count as dashes (default 240)
 */
public class Listener {

    // Finished messages go here; the translating thread takes them off. Thread-safe.
    public static final List<String> patternsToTranslate = new ArrayList<>();

    private static final float SAMPLE_RATE = 44100f;
    private static final double TARGET_FREQUENCY = 800.0;   // must match Speaker
    private static final int BLOCK_MS = 10;
    private static final int BLOCK_SAMPLES = (int) (SAMPLE_RATE * BLOCK_MS / 1000);

    private static final int CALIBRATION_BLOCKS = 30;        // ~300 ms of "quiet" at startup
    private static final double ABSOLUTE_MIN_AMPLITUDE = 8;  // tiny floor so digital silence never triggers
    private static final double NOISE_MULTIPLIER = 5;        // tone must be 5x the background level
    private static final double MIN_TONE_RATIO = 0.3;        // tone share of total signal energy
    private static final int OFF_BLOCKS_TO_END = 2;          // 2 quiet blocks (~20 ms) end a beep
    private static final double END_FRACTION = 0.5;      // a beep ends when it drops below 50% of its own peak

    private static final int DASH_THRESHOLD_MS = 240;

    private static final int END_OF_MESSAGE_MS = 2500;      // this much silence after the last beep finishes a message
    private static final int MIN_BEEP_MS = 90;               // anything shorter is an echo ghost, not a real dot
    private static final double START_FRACTION = 0.35;       // right after a beep, a new one must be >= 35% as loud
    private static final int RECENT_BLOCKS = 50;             // ...for this many blocks (~500 ms)

    // Speaker sleeps 120 ms between elements and 480 ms between letters (120 + 360), but opening a
    // new audio line for each beep adds ~200 ms of extra silence. Measured: elements ~310-360 ms,
    // letters ~690 ms. A silence at or above this value (between those) ends a letter and adds a '#'.
    private static final int LETTER_GAP_MS = 520;

    // Between words Speaker sleeps 120 + 360 + 840 + 360 = 1680 ms (the '#' space adds its own
    // 840 ms plus a 360 ms letter pause), so ~1880 ms measured. A silence at or above this value
    // (between ~690 ms for letters and ~1880 ms for words) ends a word and adds a '/'.
    private static final int WORD_GAP_MS = 1250;

    public static void activeListening() throws LineUnavailableException {
        boolean debug = false;
        int mixerIndex = -1;
        int dashThresholdMs = DASH_THRESHOLD_MS;

        AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
        TargetDataLine line = openLine(format, mixerIndex);
        line.open(format);
        line.start();

        System.out.println("Calibrating background noise, stay quiet for a moment...");

        byte[] bytes = new byte[BLOCK_SAMPLES * 2];
        double[] samples = new double[BLOCK_SAMPLES];

        long blockIndex = 0;
        boolean inBeep = false;
        long beepStartBlock = 0;
        long lastToneBlock = 0;
        int offCount = 0;
        double noiseFloor = 0;
        double beepPeak = 0;
        boolean announced = false;
        StringBuilder pattern = new StringBuilder();
        double lastBeepPeak = 0;
        long lastBeepEndBlock = -1000;
        long prevToneEndBlock = -1;   // last block of the previous real beep's tone

        while (true) {
            readFully(line, bytes);
            for (int i = 0; i < BLOCK_SAMPLES; i++) {
                int lo = bytes[2 * i] & 0xFF;
                int hi = bytes[2 * i + 1];
                samples[i] = (short) ((hi << 8) | lo);
            }

            double[] m = measure(samples);   // {toneAmplitude, rms, ratio}
            double toneAmp = m[0], rms = m[1], ratio = m[2];

            // Calibration phase: just learn the background level.
            if (blockIndex < CALIBRATION_BLOCKS) {
                noiseFloor = Math.max(noiseFloor, toneAmp);
                blockIndex++;
                if (blockIndex == CALIBRATION_BLOCKS) {
                    System.out.printf("Listening for beeps... (background level %.1f, Ctrl+C to quit)%n", noiseFloor);
                }
                continue;
            }

            double threshold = Math.max(ABSOLUTE_MIN_AMPLITUDE, noiseFloor * NOISE_MULTIPLIER);
            boolean toneDetected = toneAmp > threshold && ratio > MIN_TONE_RATIO;

            if (debug && blockIndex % 10 == 0) {
                System.out.printf("  [debug] tone=%.1f  threshold=%.1f  rms=%.1f  ratio=%.2f%n", toneAmp, threshold, rms, ratio);
            }

            if (!inBeep) {
                boolean recentlyBeeped = blockIndex - lastBeepEndBlock < RECENT_BLOCKS;
                double startThreshold = threshold;
                if (recentlyBeeped) {
                    // Echo tails are much quieter than a real beep, so demand a strong signal here.
                    startThreshold = Math.max(threshold, lastBeepPeak * START_FRACTION);
                }
                if (toneDetected && toneAmp > startThreshold) {
                    inBeep = true;
                    announced = false;
                    beepStartBlock = blockIndex;
                    lastToneBlock = blockIndex;
                    beepPeak = toneAmp;
                    offCount = 0;
                } else if (!recentlyBeeped) {
                    // Slowly track the background level while nothing is playing.
                    noiseFloor = 0.98 * noiseFloor + 0.02 * toneAmp;
                }
            } else {
                beepPeak = Math.max(beepPeak, toneAmp);
                boolean stillOn = toneDetected && toneAmp >= beepPeak * END_FRACTION;
                if (stillOn) {
                    lastToneBlock = blockIndex;
                    offCount = 0;
                    long soFarMs = (lastToneBlock - beepStartBlock + 1) * BLOCK_MS;
                    if (!announced && soFarMs >= MIN_BEEP_MS) {
                        announced = true;
                        System.out.printf("[%6.2fs] Beep heard...%n", beepStartBlock * BLOCK_MS / 1000.0);
                    }
                } else if (++offCount >= OFF_BLOCKS_TO_END) {
                    long durationMs = (lastToneBlock - beepStartBlock + 1) * BLOCK_MS;
                    if (durationMs >= MIN_BEEP_MS) {
                        String type = durationMs >= dashThresholdMs ? "DASH (-)" : "DOT (.)";

                        // Silence between the end of the previous beep and the start of this one.
                        boolean hasPrevious = pattern.length() > 0 && prevToneEndBlock >= 0;
                        long gapMs = hasPrevious ? (beepStartBlock - prevToneEndBlock - 1) * BLOCK_MS : -1;
                        boolean newWord = hasPrevious && gapMs >= WORD_GAP_MS;
                        boolean newLetter = hasPrevious && !newWord && gapMs >= LETTER_GAP_MS;

                        System.out.printf("[%6.2fs] %s  (%d ms)%s%n",
                                beepStartBlock * BLOCK_MS / 1000.0, type, durationMs,
                                hasPrevious ? "  gap before: " + gapMs + " ms" + (newWord ? "  -> new word" : newLetter ? "  -> new letter" : "") : "");

                        if (newWord) {
                            pattern.append(" / ");
                        } else if (newLetter) {
                            pattern.append(' ');
                        }
                        pattern.append(durationMs >= dashThresholdMs ? '-' : '.');

                        prevToneEndBlock = lastToneBlock;
                        lastBeepPeak = beepPeak;
                        lastBeepEndBlock = blockIndex;
                    }
                    // else: too short to be a real beep, so it was an echo ghost; ignore it.
                    inBeep = false;
                    offCount = 0;
                }
            }
            // After enough silence following the last beep, output the whole pattern.
            if (!inBeep && pattern.length() > 0 && (blockIndex - lastBeepEndBlock) * BLOCK_MS >= END_OF_MESSAGE_MS) {
                System.out.println("Result: " + pattern);
                patternsToTranslate.add(pattern.toString());
                LiveTranslation.understandThread.start();
                pattern.setLength(0);
            }

            blockIndex++;
        }
    }

    /** Goertzel algorithm: returns {tone amplitude at 800 Hz, overall RMS, tone/total ratio}. */
    private static double[] measure(double[] samples) {
        int n = samples.length;
        double coeff = 2.0 * Math.cos(2.0 * Math.PI * TARGET_FREQUENCY / SAMPLE_RATE);

        double s1 = 0, s2 = 0, sumSquares = 0;
        for (double x : samples) {
            double s0 = x + coeff * s1 - s2;
            s2 = s1;
            s1 = s0;
            sumSquares += x * x;
        }

        double power = s1 * s1 + s2 * s2 - coeff * s1 * s2;
        double toneAmplitude = 2.0 * Math.sqrt(Math.max(power, 0)) / n;
        double rms = Math.sqrt(sumSquares / n);
        double ratio = rms == 0 ? 0 : toneAmplitude / (rms * Math.sqrt(2));
        return new double[] {toneAmplitude, rms, ratio};
    }

    private static TargetDataLine openLine(AudioFormat format, int mixerIndex) throws LineUnavailableException {
        if (mixerIndex < 0) {
            return AudioSystem.getTargetDataLine(format);
        }
        Mixer.Info[] mixers = AudioSystem.getMixerInfo();
        int count = 0;
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
        for (Mixer.Info mi : mixers) {
            if (AudioSystem.getMixer(mi).isLineSupported(info)) {
                if (count == mixerIndex) {
                    System.out.println("Using input device: " + mi.getName());
                    return AudioSystem.getTargetDataLine(format, mi);
                }
                count++;
            }
        }
        throw new LineUnavailableException("No input device with number " + mixerIndex);
    }

    private static void listInputs() {
        AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
        int count = 0;
        System.out.println("Available input devices:");
        for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
            if (AudioSystem.getMixer(mi).isLineSupported(info)) {
                System.out.println("  " + count++ + ": " + mi.getName());
            }
        }
    }

    private static void readFully(TargetDataLine line, byte[] buffer) {
        int total = 0;
        while (total < buffer.length) {
            int read = line.read(buffer, total, buffer.length - total);
            if (read <= 0) break;
            total += read;
        }
    }
}