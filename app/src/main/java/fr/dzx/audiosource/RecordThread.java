package fr.dzx.audiosource;

import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.Build;
import android.system.Os;
import android.util.Log;

import java.io.IOException;

// Serves audio on an abstract local socket, reachable through `adb forward`.
public class RecordThread extends Thread {
    private static final String SOCKET_NAME = "audiosource";

    private final Streamer streamer;

    private volatile LocalServerSocket serverSocket;

    RecordThread(Streamer streamer) {
        this.streamer = streamer;
    }

    @Override
    public void run() {
        try {
            serverSocket = new LocalServerSocket(SOCKET_NAME);
        } catch (IOException e) {
            Log.e(App.TAG, "LocalServerSocket (bind)", e);
            return;
        }

        while (!Thread.currentThread().isInterrupted()) {
            try (LocalSocket socket = serverSocket.accept()) {
                if (Thread.currentThread().isInterrupted()) {
                    break;
                }

                streamer.stream(socket.getOutputStream());
            } catch (IOException e) {
                Log.e(App.TAG, "LocalSocket", e);
            }
        }

        try {
            serverSocket.close();
        } catch (IOException e) {
            Log.e(App.TAG, "LocalServerSocket (close)", e);
        }
    }

    public void interrupt() {
        super.interrupt();

        if (serverSocket == null) {
            return;
        }

        if (Build.VERSION.SDK_INT >= 21) {
            // Manually shutdown the FD to interrupt accept
            try {
                Os.shutdown(serverSocket.getFileDescriptor(), 0);
            } catch (Exception e) {
                Log.e(App.TAG, "os.shutdown", e);
            }
        } else {
            // Connect back to interrupt accept
            try (LocalSocket socket = new LocalSocket()) {
                socket.connect(new LocalSocketAddress(SOCKET_NAME));
            } catch (IOException e) {
                Log.e(App.TAG, "LocalSocket (connect back)", e);
            }
        }
    }
}
