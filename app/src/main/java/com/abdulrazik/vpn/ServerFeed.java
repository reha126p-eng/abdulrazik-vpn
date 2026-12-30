package com.abdulrazik.vpn;

import android.net.Uri;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;

public final class ServerFeed {

    private static final String REALITY_URL =
        "https://raw.githubusercontent.com/morpheusadam/v2ray-config/main/subs/bundles/reality.txt";

    private ServerFeed() {}

    public static ArrayList<String> fetchRealityServers() throws Exception {
        HttpURLConnection connection = null;
        LinkedHashSet<String> servers = new LinkedHashSet<>();

        try {
            connection = (HttpURLConnection) new URL(REALITY_URL).openConnection();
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

                        if (count >= 300) break;

                    } catch (Exception ignored) {
                    }
                }
            }

            if (servers.isEmpty()) {
                throw new Exception("هیچ سرور سازگاری پیدا نشد.");
            }

            return new ArrayList<>(servers);

        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
