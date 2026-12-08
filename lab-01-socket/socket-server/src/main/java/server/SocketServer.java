package server;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

public final class SocketServer implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(SocketServer.class.getName());

    private final int port;
    private final ExecutorService clientPool = Executors.newCachedThreadPool();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ObjectMapper mapper = new ObjectMapper();
    private final GameServer gameServer = new GameServer(mapper);
    private ServerSocket serverSocket;

    public SocketServer(int port) {
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid port");
        this.port = port;
    }

    public void start() throws IOException {
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("Server is already running");
        }
        try (ServerSocket server = new ServerSocket(port)) {
            serverSocket = server;
            LOGGER.info(() -> "Socket server listening on port " + server.getLocalPort());
            while (running.get()) {
                Socket socket = server.accept();
                clientPool.submit(new ClientHandler(socket, mapper, gameServer));
            }
        } catch (IOException exception) {
            if (running.get()) throw exception;
        } finally {
            running.set(false);
            clientPool.shutdownNow();
        }
    }

    public int getPort() {
        return serverSocket == null ? port : serverSocket.getLocalPort();
    }

    @Override
    public void close() {
        running.set(false);
        if (serverSocket != null) {
            try { serverSocket.close(); }
            catch (IOException ignored) { }
        }
        clientPool.shutdownNow();
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 5050;
        try (SocketServer server = new SocketServer(port)) {
            server.start();
        }
    }
}
