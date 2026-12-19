package fr.dzx.audiosource;

import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;

// Serves audio over TCP (Wi-Fi or hotspot), no ADB needed. The client must
// first send the pairing code followed by '\n', so nobody else on the network
// can listen to the microphone.
public class TcpRecordThread extends Thread {
    static final int PORT = 8379;

    private static final int HANDSHAKE_TIMEOUT_MS = 5000;
    private static final int MAX_HANDSHAKE_LEN = 32;

    private final Streamer streamer;
    private final String code;

    private volatile ServerSocket serverSocket;

    TcpRecordThread(Streamer streamer, String code) {
        this.streamer = streamer;
        this.code = code;
    }

    @Override
    public void run() {
        try {
            serverSocket = new ServerSocket(PORT);
        } catch (IOException e) {
            Log.e(App.TAG, "ServerSocket (bind)", e);
            return;
        }

        while (!Thread.currentThread().isInterrupted()) {
            try (Socket socket = serverSocket.accept()) {
                if (Thread.currentThread().isInterrupted()) {
                    break;
                }

                if (!checkCode(socket)) {
                    Log.w(App.TAG, "Rejected " + socket.getInetAddress() + ": bad pairing code");
                    continue;
                }

                socket.setSoTimeout(0);
                socket.setTcpNoDelay(true);
                streamer.stream(socket.getOutputStream());
            } catch (SocketException e) {
                if (serverSocket.isClosed()) {
                    break;
                }
                Log.e(App.TAG, "Socket", e);
            } catch (IOException e) {
                Log.e(App.TAG, "Socket", e);
            }
        }

        stopServer();
    }

    private boolean checkCode(Socket socket) throws IOException {
        socket.setSoTimeout(HANDSHAKE_TIMEOUT_MS);
        InputStream in = socket.getInputStream();
        byte[] buf = new byte[MAX_HANDSHAKE_LEN];
        int n = 0;

        while (n < buf.length) {
            int c = in.read();
            if (c < 0) {
                return false;
            }
            if (c == '\n') {
                String got = new String(buf, 0, n, StandardCharsets.US_ASCII).trim();
                return got.equals(code);
            }
            buf[n++] = (byte) c;
        }

        return false;
    }

    private void stopServer() {
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException e) {
            Log.e(App.TAG, "ServerSocket (close)", e);
        }
    }

    public void interrupt() {
        super.interrupt();
        // Closing the server socket unblocks accept()
        stopServer();
    }
}
