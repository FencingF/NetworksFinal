package org.fenci.main;

import javax.sound.sampled.LineUnavailableException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class LiveTranslation {

    private static final BlockingQueue<Long> beepQueue = new LinkedBlockingQueue<>();

    public static void main(String[] args) throws LineUnavailableException {

        Thread listenThread = new Thread(LiveTranslation::listenLoop, "listener");
//        Thread understandThread = new Thread(LiveTranslation::understandLoop, "understander");

        listenThread.start();
//        understandThread.start();

        Listener.activeListening();
    }

    private static void listenLoop() {
        try {
            Listener.activeListening();
        } catch (LineUnavailableException e) {
            Thread.currentThread().interrupt();
        }
    }

//    /** Thread 2: runs at the same time, handling beeps as soon as they arrive. */
//    private static void understandLoop() {
//        StringBuilder pattern = new StringBuilder();
//        try {
//            while (true) {
//                // Waits up to 2.5 s for the next beep. Returns null if none came.
//                Long durationMs = beepQueue.poll(2500, TimeUnit.MILLISECONDS);
//
//                if (durationMs != null) {
//                    pattern.append(durationMs >= 240 ? '-' : '.');
//                } else if (pattern.length() > 0) {
//                    // 2.5 s of silence: the message is finished, so "understand" it here.
//                    System.out.println("Result: " + pattern);
//                    pattern.setLength(0);
//                }
//            }
//        } catch (InterruptedException e) {
//            Thread.currentThread().interrupt();
//        }
//    }
}
