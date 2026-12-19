package fr.dzx.audiosource;

import android.media.AudioRecord;

import java.io.IOException;
import java.io.OutputStream;

class Streamer {
    private static final int SAMPLE_RATE = 44100;
    private static final int CHANNELS = 1;

    private final RecordService service;
    private final AudioRecord recorder;

    Streamer(RecordService service, AudioRecord recorder) {
        this.service = service;
        this.recorder = recorder;
    }

    // Only one client can record at a time; others wait for the lock.
    synchronized void stream(OutputStream out) throws IOException {
        service.showNotificationEstablished();
        recorder.startRecording();

        try {
            int BUFFER_MS = 15; // Do not buffer more than BUFFER_MS milliseconds
            byte[] buf = new byte[SAMPLE_RATE * CHANNELS * BUFFER_MS / 1000];

            while (!Thread.currentThread().isInterrupted()) {
                int r = recorder.read(buf, 0, buf.length);

                if (r < 0) {
                    break;
                }

                out.write(buf, 0, r);
            }
        } finally {
            recorder.stop();
            service.showNotificationListening();
        }
    }
}
