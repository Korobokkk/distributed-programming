package client.network;

import protocol.Message;
import protocol.MessageCodec;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** One JSON-Lines TCP connection. Reading runs on a dedicated background thread. */
public final class TcpClient implements AutoCloseable {
    private final MessageCodec codec = new MessageCodec();
    private final AtomicBoolean connected = new AtomicBoolean();
    private Socket socket;
    private BufferedReader reader;
    private BufferedWriter writer;
    private Consumer<Message> messageListener = ignored -> { };
    private Consumer<Throwable> disconnectListener = ignored -> { };

    public synchronized void connect(String host, int port,
                                     Consumer<Message> onMessage,
                                     Consumer<Throwable> onDisconnect) throws IOException {
        if (connected.get()) throw new IllegalStateException("Already connected");
        Socket newSocket = new Socket(host, port);
        BufferedReader newReader = new BufferedReader(new InputStreamReader(
                newSocket.getInputStream(), StandardCharsets.UTF_8));
        BufferedWriter newWriter = new BufferedWriter(new OutputStreamWriter(
                newSocket.getOutputStream(), StandardCharsets.UTF_8));
        socket = newSocket;
        reader = newReader;
        writer = newWriter;
        messageListener = onMessage == null ? ignored -> { } : onMessage;
        disconnectListener = onDisconnect == null ? ignored -> { } : onDisconnect;
        connected.set(true);
        Thread readerThread = new Thread(() -> readLoop(newSocket, newReader), "socket-client-reader");
        readerThread.setDaemon(true);
        readerThread.start();
    }

    public synchronized void send(Message message) throws IOException {
        if (!isConnected()) throw new IOException("Not connected to server");
        writer.write(codec.encode(message));
        writer.newLine();
        writer.flush();
    }

    public boolean isConnected() {
        Socket current = socket;
        return connected.get() && current != null && !current.isClosed();
    }

    private void readLoop(Socket connection, BufferedReader input) {
        Throwable failure = null;
        try {
            String line;
            while (connected.get() && (line = input.readLine()) != null) {
                if (!line.isBlank()) messageListener.accept(codec.decode(line));
            }
        } catch (Throwable exception) {
            if (connected.get()) failure = exception;
        } finally {
            boolean wasConnected;
            synchronized (this) {
                wasConnected = socket == connection && connected.getAndSet(false);
                if (socket == connection) {
                    socket = null;
                    reader = null;
                    writer = null;
                }
            }
            try { connection.close(); } catch (IOException ignored) { }
            if (wasConnected) {
                disconnectListener.accept(failure == null
                        ? new IOException("Server closed the connection") : failure);
            }
        }
    }

    @Override public synchronized void close() {
        connected.set(false);
        if (socket != null) {
            try { socket.close(); } catch (IOException ignored) { }
        }
        socket = null;
        reader = null;
        writer = null;
    }
}
