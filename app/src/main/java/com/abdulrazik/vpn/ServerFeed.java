package com.abdulrazik.vpn;

import android.net.Uri;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class ServerFeed {

    private static final String REALITY_URL =
        "https://raw.githubusercontent.com/morpheusadam/v2ray-config/main/subs/bundles/reality.txt";

    private ServerFeed() {}

    private static class PingResult {
        String link;
        long ping;

        PingResult(String link, long ping) {
            this.link = link;
            this.ping = ping;
        }
    }

    public static ArrayList<String> fetchRealityServers() throws Exception {
        HttpURLConnection connection = null;
        LinkedHashSet<String> servers = new LinkedHashSet<>();

        try {
            connection = (HttpURLConnection)
                new URL(REALITY_URL).openConnection();

            connection.setRequestMethod("GET");
            connection.setConnectTimeout(20000);
            connection.setReadTimeout(30000);
            connection.setRequestProperty("User-Agent", "ABDULRAZIK-VPN/1.0");
            connection.setInstanceFollowRedirects(true);

            int response = connection.getResponseCode();

            if (response != HttpURLConnection.HTTP_OK) {
                throw new Exception("خطای دریافت سرورها: " + response);
            }

            try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(connection.getInputStream(), "UTF-8"))) {

                String line;
                int count = 0;

                while ((line = reader.readLine()) != null) {
                    if (line.length() > 10000) continue;

                    line = line.trim();
                    if (!line.startsWith("vless://")) continue;

                    try {
                        Uri uri = Uri.parse(line);
                        String security = uri.getQueryParameter("security");
                        String type = uri.getQueryParameter("type");
                        String publicKey = uri.getQueryParameter("pbk");

                        if (uri.getHost() == null ||
                            uri.getPort() < 1 ||
                            uri.getUserInfo() == null ||
                            !"reality".equalsIgnoreCase(security) ||
                            (type != null && !"tcp".equalsIgnoreCase(type)) ||
                            publicKey == null || publicKey.isEmpty()) {
                            continue;
                        }

                        servers.add(line);
                        count++;

                        if (count >= 80) break;

                    } catch (Exception ignored) {
                    }
                }
            }

            if (servers.isEmpty()) {
                throw new Exception("هیچ سرور سازگاری پیدا نشد.");
            }

            return checkAndSortByPing(new ArrayList<>(servers));

        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static ArrayList<String> checkAndSortByPing(
        ArrayList<String> candidates
    ) throws Exception {

        ExecutorService executor = Executors.newFixedThreadPool(12);
        ExecutorCompletionService<PingResult> completion =
            new ExecutorCompletionService<>(executor);

        ArrayList<String> activeServers = new ArrayList<>();
        ArrayList<PingResult> results = new ArrayList<>();

        try {
            for (String link : candidates) {
                completion.submit(() -> {
                    try {
                        Uri uri = Uri.parse(link);
                        long start = System.nanoTime();

                        try (Socket socket = new Socket()) {
                            socket.connect(
                                new InetSocketAddress(uri.getHost(), uri.getPort()),
                                2500
                            );
                        }

                        long elapsed =
                            TimeUnit.NANOSECONDS.toMillis(
                                System.nanoTime() - start
                            );

                        return new PingResult(link, elapsed);

                    } catch (Exception e) {
                        return null;
                    }
                });
            }

            for (int i = 0; i < candidates.size(); i++) {
                PingResult result = completion.take().get();

                if (result != null) {
                    results.add(result);
                }
            }

        } finally {
            executor.shutdownNow();
        }

        Collections.sort(results, (a, b) ->
            Long.compare(a.ping, b.ping)
        );

        for (PingResult result : results) {
            activeServers.add(result.link);
        }

        if (activeServers.isEmpty()) {
            throw new Exception("هیچ سروری پاسخ‌گوی آزمایش پینگ نبود.");
        }

        return activeServers;
    }
}
