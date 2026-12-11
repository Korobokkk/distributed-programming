package soap.server;

import com.sun.net.httpserver.HttpServer;
import soap.contract.SoapContract;
import soap.server.domain.SoapGameService;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

/** Standalone HTTP/SOAP server for the Corridors game. */
public final class SoapServer implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(SoapServer.class.getName());

    private final HttpServer server;
    private final CountDownLatch stopped = new CountDownLatch(1);
    private final AtomicBoolean closed = new AtomicBoolean();

    public SoapServer(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext(SoapContract.ENDPOINT_PATH, new SoapEndpoint(new SoapGameService()));
        server.setExecutor(Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "soap-http-worker");
            thread.setDaemon(true);
            return thread;
        }));
    }

    public void start() {
        server.start();
        LOGGER.info(() -> "SOAP server listening at http://localhost:"
                + server.getAddress().getPort() + SoapContract.ENDPOINT_PATH);
        LOGGER.info(() -> "WSDL: http://localhost:" + server.getAddress().getPort()
                + SoapContract.ENDPOINT_PATH + "?wsdl");
    }

    public void await() throws InterruptedException {
        stopped.await();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) return;
        server.stop(1);
        stopped.countDown();
        LOGGER.info("SOAP server stopped");
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        SoapServer server = new SoapServer(port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close, "soap-shutdown"));
        server.start();
        try {
            server.await();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            server.close();
        }
    }
}
