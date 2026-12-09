package client.network;

import protocol.Message;

import java.io.IOException;
import java.util.function.Consumer;

/** Transport-neutral interface consumed by the shared Swing GUI. */
public interface ClientTransport extends AutoCloseable {
    void connect(String host, int port,
                 Consumer<Message> onMessage,
                 Consumer<Throwable> onDisconnect) throws IOException;

    void send(Message message) throws IOException;

    @Override
    void close();
}
