package tv.tripwire;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

final class Traps {
    private Traps() {}

    enum Kind {
        SSH(2222, "SSH"), TELNET(2323, "Telnet"), FTP(2121, "FTP"), HTTP(8080, "HTTP");
        final int port;
        final String name;
        Kind(int port, String name) { this.port = port; this.name = name; }
    }

    static final class Trap {
        private final Kind kind;
        private final Store store;
        private final ExecutorService pool = Executors.newCachedThreadPool();
        private volatile ServerSocket server;
        private volatile boolean running;
        private Thread accept;

        Trap(Kind kind, Store store) { this.kind = kind; this.store = store; }

        Kind kind() { return kind; }
        boolean up() { return running; }

        void start() throws IOException {
            ServerSocket s = new ServerSocket();
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(kind.port));
            server = s;
            running = true;
            accept = new Thread(this::loop, "trap-" + kind.name);
            accept.setDaemon(true);
            accept.start();
        }

        void stop() {
            running = false;
            ServerSocket s = server;
            if (s != null) try { s.close(); } catch (IOException ignored) {}
            pool.shutdownNow();
        }

        private void loop() {
            while (running) {
                final Socket client;
                try {
                    client = server.accept();
                } catch (IOException e) {
                    if (running) continue; else break;
                }
                try {
                    pool.execute(() -> handle(client));
                } catch (RuntimeException reject) {
                    close(client);
                }
            }
        }

        private void handle(Socket c) {
            String ip = c.getInetAddress() == null ? "?" : c.getInetAddress().getHostAddress();
            try {
                c.setSoTimeout(8000);
                switch (kind) {
                    case HTTP: http(c, ip); break;
                    case FTP: ftp(c, ip); break;
                    case SSH: ssh(c, ip); break;
                    case TELNET: telnet(c, ip); break;
                }
            } catch (SocketTimeoutException t) {
                store.report(ip, kind.name, "Connected, sent nothing", Mitre.RECON, 1);
            } catch (IOException | RuntimeException e) {
                store.report(ip, kind.name, "Connection error", Mitre.RECON, 1);
            } finally {
                close(c);
            }
        }

        private void ssh(Socket c, String ip) throws IOException {
            OutputStream out = c.getOutputStream();
            out.write("SSH-2.0-OpenSSH_8.2p1 Ubuntu-4ubuntu0.5\r\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            String line = readLine(c.getInputStream(), 512);
            String banner = line == null || line.isEmpty() ? "no banner" : clip(line, 80);
            store.report(ip, "SSH", "Client banner: " + banner, Mitre.REMOTE, 2);
        }

        private void telnet(Socket c, String ip) throws IOException {
            OutputStream out = c.getOutputStream();
            out.write("\r\nUbuntu 20.04.6 LTS\r\nlogin: ".getBytes(StandardCharsets.UTF_8));
            out.flush();
            String user = readLine(c.getInputStream(), 128);
            out.write("Password: ".getBytes(StandardCharsets.UTF_8));
            out.flush();
            String pass = readLine(c.getInputStream(), 128);
            if (user == null && pass == null) {
                store.report(ip, "Telnet", "Connected, sent nothing", Mitre.RECON, 1);
            } else {
                store.report(ip, "Telnet", "Tried login " + clip(nz(user), 40) + " / " + clip(nz(pass), 40),
                    Mitre.BRUTE, 3);
            }
        }

        private void ftp(Socket c, String ip) throws IOException {
            InputStream in = c.getInputStream();
            OutputStream out = c.getOutputStream();
            out.write("220 ProFTPD Server (Debian) ready.\r\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
            String user = "", pass = "";
            for (int i = 0; i < 6; i++) {
                String line = readLine(in, 256);
                if (line == null) break;
                String up = line.toUpperCase(java.util.Locale.ROOT);
                if (up.startsWith("USER")) { user = line.substring(4).trim(); out.write("331 Password required\r\n".getBytes(StandardCharsets.UTF_8)); }
                else if (up.startsWith("PASS")) { pass = line.substring(4).trim(); out.write("530 Login incorrect.\r\n".getBytes(StandardCharsets.UTF_8)); break; }
                else out.write("500 Unknown command.\r\n".getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
            if (user.isEmpty() && pass.isEmpty()) store.report(ip, "FTP", "Connected, sent nothing", Mitre.RECON, 1);
            else store.report(ip, "FTP", "Tried login " + clip(user, 40) + " / " + clip(pass, 40), Mitre.BRUTE, 3);
        }

        private void http(Socket c, String ip) throws IOException {
            InputStream in = c.getInputStream();
            String request = readLine(in, 1024);
            if (request == null) { store.report(ip, "HTTP", "Empty request", Mitre.RECON, 1); return; }
            String method = request.split(" ", 3).length > 0 ? request.split(" ", 3)[0] : "?";
            String path = request.split(" ", 3).length > 1 ? request.split(" ", 3)[1] : "/";
            String agent = "", cookie = "";
            int contentLength = 0;
            String header;
            while ((header = readLine(in, 2048)) != null && !header.isEmpty()) {
                String low = header.toLowerCase(java.util.Locale.ROOT);
                if (low.startsWith("user-agent:")) agent = header.substring(11).trim();
                else if (low.startsWith("content-length:")) try { contentLength = Integer.parseInt(header.substring(15).trim()); } catch (NumberFormatException ignored) {}
                else if (low.startsWith("cookie:")) cookie = header.substring(7).trim();
            }
            OutputStream out = c.getOutputStream();
            if ("POST".equals(method) && contentLength > 0) {
                String body = readBody(in, Math.min(contentLength, 2048));
                String user = field(body, "username", "user", "login");
                String pass = field(body, "password", "pass", "pwd");
                store.report(ip, "HTTP", "Login attempt " + clip(nz(user), 40) + " / " + clip(nz(pass), 40)
                    + agentTail(agent), Mitre.BRUTE, 3);
                send(out, "401 Unauthorized", "<h3>Login failed</h3>");
            } else {
                boolean sensitive = path.contains("..") || path.contains("admin") || path.endsWith(".php") || path.contains("cgi");
                store.report(ip, "HTTP", method + " " + clip(path, 60) + agentTail(agent),
                    sensitive ? Mitre.WEB : Mitre.RECON, sensitive ? 2 : 1);
                send(out, "200 OK", LOGIN_PAGE);
            }
        }

        private static final String LOGIN_PAGE =
            "<!doctype html><html><head><title>IP Camera</title></head><body style='font-family:sans-serif'>"
            + "<h2>NetCam HD &mdash; Administrator Login</h2>"
            + "<form method='POST' action='/login'>User <input name='username'><br>Password "
            + "<input type='password' name='password'><br><button>Sign in</button></form></body></html>";

        private void send(OutputStream out, String status, String body) throws IOException {
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            String head = "HTTP/1.1 " + status + "\r\nServer: lighttpd/1.4.55\r\nContent-Type: text/html\r\n"
                + "Content-Length: " + b.length + "\r\nConnection: close\r\n\r\n";
            out.write(head.getBytes(StandardCharsets.UTF_8));
            out.write(b);
            out.flush();
        }

        private static String agentTail(String agent) {
            return agent.isEmpty() ? "" : "  (" + clip(agent, 40) + ")";
        }

        private static String field(String body, String... names) {
            for (String pair : body.split("&")) {
                int eq = pair.indexOf('=');
                if (eq <= 0) continue;
                String key = pair.substring(0, eq).toLowerCase(java.util.Locale.ROOT);
                for (String n : names) if (key.equals(n)) return decode(pair.substring(eq + 1));
            }
            return "";
        }

        private static String decode(String s) {
            try { return java.net.URLDecoder.decode(s, "UTF-8"); } catch (Exception e) { return s; }
        }

        private static String readBody(InputStream in, int len) throws IOException {
            byte[] buf = new byte[len];
            int got = 0;
            while (got < len) {
                int n = in.read(buf, got, len - got);
                if (n < 0) break;
                got += n;
            }
            return new String(buf, 0, got, StandardCharsets.UTF_8);
        }

        private static String readLine(InputStream in, int max) throws IOException {
            StringBuilder sb = new StringBuilder();
            int ch;
            while ((ch = in.read()) != -1) {
                if (ch == '\n') break;
                if (ch != '\r' && sb.length() < max) sb.append((char) ch);
                if (sb.length() >= max) break;
            }
            if (ch == -1 && sb.length() == 0) return null;
            return sb.toString();
        }

        private static String nz(String s) { return s == null ? "" : s; }
        private static String clip(String s, int n) { return s.length() <= n ? s : s.substring(0, n) + "\u2026"; }

        private void close(Socket c) {
            try { c.close(); } catch (IOException ignored) {}
        }

        void awaitPool() {
            try { pool.awaitTermination(1, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        }
    }
}
