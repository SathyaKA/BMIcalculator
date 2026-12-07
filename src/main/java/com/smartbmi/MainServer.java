package com.smartbmi;

import com.smartbmi.api.BmiHttpHandler;
import com.smartbmi.api.FrontendScriptHandler;
import com.smartbmi.api.StaticFileHandler;
import com.smartbmi.service.BmiCalculator;
import com.smartbmi.service.HistoryService;
import com.smartbmi.service.InputValidator;
import com.smartbmi.service.WhoBmiForAgeService;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Application entry point for the Smart BMI Calculator web server.
 * Starts a lightweight {@link HttpServer} serving both the REST API and static frontend.
 */
public final class MainServer {
    public static final int DEFAULT_PORT = 8080;

    private MainServer() {
    }

    public static void main(String[] args) throws IOException {
        int port = resolvePort(args);

        WhoBmiForAgeService whoService = new WhoBmiForAgeService();
        InputValidator validator = new InputValidator();
        BmiCalculator calculator = new BmiCalculator(validator, whoService);
        HistoryService historyService = new HistoryService();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/", new BmiHttpHandler(calculator, historyService));
        server.createContext("/js/", new FrontendScriptHandler());
        server.createContext("/", new StaticFileHandler());
        server.setExecutor(Executors.newFixedThreadPool(8));

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Shutting down Smart BMI Calculator server...");
            server.stop(1);
        }));

        server.start();
        System.out.printf("Smart BMI Calculator running at http://localhost:%d/%n", port);
        System.out.printf("Loaded WHO LMS datasets: 0–5y (%d entries), 5–19y (%d entries)%n",
                whoService.getUnder5EntryCount(),
                whoService.getFiveTo19EntryCount());
    }

    private static int resolvePort(String[] args) {
        if (args != null && args.length > 0) {
            try {
                return Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                System.err.println("Invalid port argument '" + args[0] + "', falling back to " + DEFAULT_PORT);
            }
        }
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            try {
                return Integer.parseInt(envPort.trim());
            } catch (NumberFormatException ignored) {
                System.err.println("Invalid PORT env var '" + envPort + "', falling back to " + DEFAULT_PORT);
            }
        }
        return DEFAULT_PORT;
    }
}
