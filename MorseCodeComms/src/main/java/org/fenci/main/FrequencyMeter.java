package org.fenci.main;

import javax.sound.sampled.*;

/**
 * Live frequency meter. Prints the loudest frequency the microphone hears,
 * plus a volume bar, updating about 20 times per second.
 *
 * Usage:
 *   FrequencyMeter                -> default microphone
 *   FrequencyMeter --list         -> list input devices
 *   FrequencyMeter <number>       -> use input device with that number
 *   FrequencyMeter --lines        -> print a new line each update (use this if your
 *                                    console/IDE doesn't overwrite the line properly)
 */
public class FrequencyMeter {

    private static final float SAMPLE_RATE = 44100f;
    private static final int FFT_SIZE = 4096;        // ~10.8 Hz per bin before interpolation
    private static final int HOP = 2048;             // new samples per update (~46 ms)
    private static final double MIN_HZ = 50;
    private static final double MAX_HZ = 5000;
    private static final double MIN_PEAK_AMPLITUDE = 3;   // below this, show "no tone"

    public static void main(String[] args) throws LineUnavailableException {
        boolean lines = false;
        int mixerIndex = -1;
        for (String arg : args) {
            if (arg.equals("--list")) {
                listInputs();
                return;
            } else if (arg.equals("--lines")) {
                lines = true;
            } else {
                try { mixerIndex = Integer.parseInt(arg); } catch (NumberFormatException ignored) { }
            }
        }

        AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
        TargetDataLine line = openLine(format, mixerIndex);
        line.open(format);
        line.start();

        System.out.println("Listening... play a tone near your microphone. (Ctrl+C to quit)");

        double[] window = new double[FFT_SIZE];
        double[] hann = new double[FFT_SIZE];
        double hannSum = 0;
        for (int i = 0; i < FFT_SIZE; i++) {
            hann[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (FFT_SIZE - 1));
            hannSum += hann[i];
        }

        byte[] bytes = new byte[HOP * 2];
        double[] re = new double[FFT_SIZE];
        double[] im = new double[FFT_SIZE];
        int silentUpdates = 0;

        while (true) {
            readFully(line, bytes);

            // Slide the window left and append the new samples.
            System.arraycopy(window, HOP, window, 0, FFT_SIZE - HOP);
            double sumSquares = 0;
            for (int i = 0; i < HOP; i++) {
                int lo = bytes[2 * i] & 0xFF;
                int hi = bytes[2 * i + 1];
                double s = (short) ((hi << 8) | lo);
                window[FFT_SIZE - HOP + i] = s;
                sumSquares += s * s;
            }
            double rms = Math.sqrt(sumSquares / HOP);

            // FFT of the windowed signal.
            for (int i = 0; i < FFT_SIZE; i++) {
                re[i] = window[i] * hann[i];
                im[i] = 0;
            }
            fft(re, im);

            // Find the strongest bin in the allowed range.
            int minBin = (int) Math.ceil(MIN_HZ * FFT_SIZE / SAMPLE_RATE);
            int maxBin = (int) Math.floor(MAX_HZ * FFT_SIZE / SAMPLE_RATE);
            double[] mag = new double[maxBin + 2];
            int peakBin = minBin;
            for (int k = minBin - 1; k <= maxBin + 1; k++) {
                mag[k] = Math.sqrt(re[k] * re[k] + im[k] * im[k]);
                if (k >= minBin && k <= maxBin && mag[k] > mag[peakBin]) {
                    peakBin = k;
                }
            }

            // Parabolic interpolation for a more precise frequency.
            double a = mag[peakBin - 1], b = mag[peakBin], c = mag[peakBin + 1];
            double denom = a - 2 * b + c;
            double delta = denom == 0 ? 0 : 0.5 * (a - c) / denom;
            double frequency = (peakBin + delta) * SAMPLE_RATE / FFT_SIZE;
            double peakAmplitude = 2 * b / hannSum;

            // Volume bar (-80 dBFS .. 0 dBFS).
            double dbfs = rms > 0 ? 20 * Math.log10(rms / 32768.0) : -120;
            int barLength = (int) Math.max(0, Math.min(30, (dbfs + 80) / 80 * 30));
            String bar = "#".repeat(barLength) + "-".repeat(30 - barLength);

            String freqText = peakAmplitude >= MIN_PEAK_AMPLITUDE
                    ? String.format("%7.1f Hz", frequency)
                    : "   ---  Hz";

            String output = String.format("Frequency: %s | Volume: [%s] %6.1f dBFS | Peak amp: %6.1f",
                    freqText, bar, dbfs, peakAmplitude);

            if (lines) {
                System.out.println(output);
            } else {
                System.out.print("\r" + output + "   ");
                System.out.flush();
            }

            // Warn if the input is completely dead (wrong device or blocked permission).
            if (rms == 0) {
                silentUpdates++;
                if (silentUpdates == 40) {
                    System.out.println();
                    System.out.println("WARNING: the microphone is returning pure silence (exactly zero).");
                    System.out.println("  - Try another device: run with --list, then pass its number.");
                    System.out.println("  - On macOS/Windows, allow microphone access for your terminal or IDE.");
                }
            } else {
                silentUpdates = 0;
            }
        }
    }

    /** In-place iterative radix-2 FFT. Array length must be a power of two. */
    private static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double tr = re[i]; re[i] = re[j]; re[j] = tr;
                double ti = im[i]; im[i] = im[j]; im[j] = ti;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2 * Math.PI / len;
            double wlr = Math.cos(ang), wli = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double wr = 1, wi = 0;
                for (int j = 0; j < len / 2; j++) {
                    int p = i + j, q = i + j + len / 2;
                    double ur = re[p], ui = im[p];
                    double vr = re[q] * wr - im[q] * wi;
                    double vi = re[q] * wi + im[q] * wr;
                    re[p] = ur + vr; im[p] = ui + vi;
                    re[q] = ur - vr; im[q] = ui - vi;
                    double nwr = wr * wlr - wi * wli;
                    wi = wr * wli + wi * wlr;
                    wr = nwr;
                }
            }
        }
    }

    private static TargetDataLine openLine(AudioFormat format, int mixerIndex) throws LineUnavailableException {
        if (mixerIndex < 0) {
            return AudioSystem.getTargetDataLine(format);
        }
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
        int count = 0;
        for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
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
