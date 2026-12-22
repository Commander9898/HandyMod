package de.ja45.handy.relay;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Schlanke WebSocket-Gegenstelle (RFC 6455) ohne Fremdbibliothek: Handshake, Textnachrichten, Ping/Pong, Schließen.
 * Für TLS (wss://) gehört ein Reverse-Proxy wie Caddy oder nginx davor.
 */
final class WebSocket implements AutoCloseable {
    static final int MAX_NACHRICHT = 6 * 1024 * 1024;
    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private final Socket socket;
    private final DataInputStream ein;
    private final OutputStream aus;
    private final String adresse;
    private final java.util.function.LongConsumer zaehler;

    private WebSocket(Socket socket, DataInputStream ein, OutputStream aus, String adresse, java.util.function.LongConsumer zaehler) {
        this.zaehler = zaehler;
        this.socket = socket;
        this.ein = ein;
        this.aus = aus;
        this.adresse = adresse;
    }

    String adresse() {
        return adresse;
    }

    /**
     * Liest die HTTP-Anfrage. Ist es ein WebSocket-Upgrade, kommt die Verbindung zurück; sonst wird eine kurze
     * Statusseite geschickt und {@code null} geliefert. {@code zaehler} erfährt, wie viele Bytes rausgehen.
     */
    static WebSocket annehmen(Socket s, String statusText, java.util.function.LongConsumer zaehler) throws IOException {
        s.setSoTimeout(15_000);
        s.setTcpNoDelay(true); // Ton und Bild nicht sammeln, sondern sofort schicken
        InputStream roh = new BufferedInputStream(s.getInputStream());
        OutputStream aus = s.getOutputStream();
        String anfrage = zeile(roh);
        if (anfrage == null) {
            s.close();
            return null;
        }
        Map<String, String> kopf = new HashMap<>();
        String z;
        int n = 0;
        while ((z = zeile(roh)) != null && !z.isEmpty() && n++ < 100) {
            int i = z.indexOf(':');
            if (i > 0) {
                kopf.put(z.substring(0, i).trim().toLowerCase(Locale.ROOT), z.substring(i + 1).trim());
            }
        }
        String weitergeleitet = kopf.get("x-forwarded-for");
        String adresse = weitergeleitet != null ? weitergeleitet.split(",")[0].trim() : String.valueOf(s.getInetAddress().getHostAddress());
        String schluessel = kopf.get("sec-websocket-key");
        if (!"websocket".equalsIgnoreCase(kopf.getOrDefault("upgrade", "")) || schluessel == null) {
            byte[] text = statusText.getBytes(StandardCharsets.UTF_8);
            aus.write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + text.length
                    + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            aus.write(text);
            aus.flush();
            s.close();
            return null;
        }
        String annahme;
        try {
            annahme = Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-1").digest((schluessel + GUID).getBytes(StandardCharsets.US_ASCII)));
        } catch (Exception e) {
            throw new IOException(e);
        }
        aus.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: "
                + annahme + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        aus.flush();
        s.setSoTimeout(120_000); // der Client pingt alle 30 s
        return new WebSocket(s, new DataInputStream(roh), aus, adresse, zaehler);
    }

    private static String zeile(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                int l = sb.length();
                if (l > 0 && sb.charAt(l - 1) == '\r') {
                    sb.setLength(l - 1);
                }
                return sb.toString();
            }
            if (sb.length() > 8192) {
                throw new IOException("Kopfzeile zu lang");
            }
            sb.append((char) c);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /** Größte erlaubte Binärnachricht (ein Videobild). */
    static final int MAX_BINAER = 300_000;

    /** Nächste Nachricht als {@code String} oder {@code byte[]}; {@code null}, wenn die Verbindung zu ist. */
    Object lesen() throws IOException {
        ByteArrayOutputStream daten = new ByteArrayOutputStream();
        int art = -1;
        while (true) {
            int b0;
            try {
                b0 = ein.readUnsignedByte();
            } catch (EOFException e) {
                return null;
            }
            int b1 = ein.readUnsignedByte();
            boolean fertig = (b0 & 0x80) != 0;
            int op = b0 & 0x0F;
            boolean maske = (b1 & 0x80) != 0;
            long laenge = b1 & 0x7F;
            if (laenge == 126) {
                laenge = ein.readUnsignedShort();
            } else if (laenge == 127) {
                laenge = ein.readLong();
            }
            if (laenge < 0 || daten.size() + laenge > MAX_NACHRICHT) {
                throw new IOException("Nachricht zu groß");
            }
            byte[] m = new byte[4];
            if (maske) {
                ein.readFully(m);
            }
            byte[] nutz = new byte[(int) laenge];
            ein.readFully(nutz);
            if (maske) {
                for (int i = 0; i < nutz.length; i++) {
                    nutz[i] ^= m[i & 3];
                }
            }
            switch (op) {
                case 0x8 -> {
                    rahmen(0x8, new byte[0]);
                    return null;
                }
                case 0x9 -> rahmen(0xA, nutz);
                case 0xA -> {
                    // Pong: nichts zu tun
                }
                case 0x1, 0x2, 0x0 -> {
                    if (op != 0) {
                        art = op;
                    }
                    daten.write(nutz);
                    if (fertig) {
                        if (art == 0x2) {
                            if (daten.size() > MAX_BINAER) {
                                daten.reset();
                                art = -1;
                                continue;
                            }
                            return daten.toByteArray();
                        }
                        return daten.toString(StandardCharsets.UTF_8);
                    }
                }
                default -> throw new IOException("Unbekannter Rahmen " + op);
            }
        }
    }

    synchronized void senden(String text) throws IOException {
        rahmen(0x1, text.getBytes(StandardCharsets.UTF_8));
    }

    synchronized void senden(byte[] daten) throws IOException {
        rahmen(0x2, daten);
    }

    private synchronized void rahmen(int op, byte[] nutz) throws IOException {
        int l = nutz.length;
        ByteArrayOutputStream k = new ByteArrayOutputStream(l + 10);
        k.write(0x80 | op);
        if (l < 126) {
            k.write(l);
        } else if (l < 65536) {
            k.write(126);
            k.write(l >>> 8);
            k.write(l);
        } else {
            k.write(127);
            for (int i = 7; i >= 0; i--) {
                k.write((int) ((long) l >>> (8 * i)));
            }
        }
        // In einem Rutsch, sonst werden aus einer kleinen Nachricht zwei Netzwerkpakete
        k.write(nutz);
        zaehler.accept(k.size());
        k.writeTo(aus);
        aus.flush();
    }

    /** Sauber beenden: Schließen-Rahmen schicken, dann zumachen – so kommt die letzte Nachricht noch an. */
    void verabschieden() {
        try {
            rahmen(0x8, new byte[] {0x03, (byte) 0xE8}); // 1000 = normal beendet
            socket.shutdownOutput();
            Thread.sleep(300);
        } catch (IOException ignored) {
            // schon weg
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        close();
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // schon zu
        }
    }
}
