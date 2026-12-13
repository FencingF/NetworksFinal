package org.fenci.main;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.TargetDataLine;

public class MorseListener {

    public static void main(String[] args) throws Exception {
        AudioFormat format = new AudioFormat(
                44100,  // Sample rate
                16,     // Bits per sample
                1,      // Mono
                true,   // Signed
                false   // Little endian
        );

        TargetDataLine microphone = AudioSystem.getTargetDataLine(format);
        microphone.open(format);
        microphone.start();

        byte[] buffer = new byte[512];
        boolean soundDetected = false;

        double threshold = 0.002;

        long soundStartTime = 0;

        int quietBuffers = 0;
        long firstQuietTime = 0;

        System.out.println("Listening...");

        while (true) {
            int bytesRead = microphone.read(buffer, 0, buffer.length);

            // Calculate the volume of the incoming audio
            double sum = 0;

            for (int i = 0; i < bytesRead - 1; i += 2) {
                // Convert two bytes into one audio sample
                short sample = (short) ((buffer[i + 1] << 8) | (buffer[i] & 0xFF));

                sum += sample * (double) sample;
            }

            int sampleCount = bytesRead / 2;
            double rms = Math.sqrt(sum / sampleCount) / 32768.0;
//            System.out.println(rms);

            long currentTime = System.currentTimeMillis();

            // Detect sound
            if (!soundDetected && rms > threshold) {
                soundDetected = true;
                soundStartTime = currentTime;
                quietBuffers = 0;
                System.out.println("SOUND DETECTED");
            }

            // Detect silence
            if (soundDetected) {
                if (rms < threshold * 0.6) {
                    if (quietBuffers == 0) {
                        firstQuietTime = currentTime;
                    }
                    quietBuffers++;
                    // Require two consecutive quiet buffers
                    if (quietBuffers >= 2) {
                        soundDetected = false;
                        long duration = firstQuietTime - soundStartTime;
                        System.out.println("Sound lasted: " + duration + " ms");
                        System.out.println("SILENCE");
                        quietBuffers = 0;
                    }
                } else {
                    quietBuffers = 0;
                }
            }
        }
    }
}
