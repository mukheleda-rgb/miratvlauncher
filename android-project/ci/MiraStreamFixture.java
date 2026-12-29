import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** CI-only emulator peer; no code from this fixture belongs in the app APK. */
public final class MiraStreamFixture {
    private static final int RATE = 8000;
    private static final int BYTES = RATE * 2 * 180;
    private static final byte[] WAV = wav();
    private static final AtomicInteger FAILURES = new AtomicInteger(4);
    private static final AtomicBoolean INTERRUPTED = new AtomicBoolean();
    private static final Pattern RANGE = Pattern.compile("bytes=(\\d+)-(\\d*)");
    private static String path;

    private static byte[] wav() {
        ByteBuffer out = ByteBuffer.allocate(44 + BYTES).order(ByteOrder.LITTLE_ENDIAN);
        out.put("RIFF".getBytes(StandardCharsets.US_ASCII)).putInt(36 + BYTES);
        out.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII)).putInt(16);
        out.putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2);
        out.putShort((short) 2).putShort((short) 16);
        out.put("data".getBytes(StandardCharsets.US_ASCII)).putInt(BYTES);
        return out.array();
    }

    public static void main(String[] args) throws Exception {
        path = args[1];
        try (ServerSocket server = new ServerSocket(0, 16, InetAddress.getByName(args[0]))) {
            System.out.println("READY:" + server.getLocalPort());
            System.out.flush();
            while (true) {
                Worker worker = new Worker(server.accept());
                worker.setDaemon(true);
                worker.start();
            }
        }
    }

    private static final class Worker extends Thread {
        private final Socket socket;

        Worker(Socket socket) {
            this.socket = socket;
        }

        @Override public void run() {
            try (Socket client = socket) {
                client.setSoTimeout(10000);
                BufferedReader input = new BufferedReader(
                    new InputStreamReader(client.getInputStream(), StandardCharsets.US_ASCII));
                String request = input.readLine();
                if (request == null) return;
                String[] requestParts = request.split(" ");
                if (requestParts.length < 3) return;
                String range = null;
                String header;
                while ((header = input.readLine()) != null && !header.isEmpty()) {
                    if (header.regionMatches(true, 0, "Range:", 0, 6)) range = header.substring(6).trim();
                }
                OutputStream output = client.getOutputStream();
                boolean head = requestParts[0].equals("HEAD");
                if (!(head || requestParts[0].equals("GET")) || !requestParts[1].equals(path)) {
                    respond(output, "404 Not Found", 0, "");
                    return;
                }
                if (!head && FAILURES.getAndDecrement() > 0) {
                    respond(output, "503 Service Unavailable", 0, "");
                    System.out.println("INJECTED_503");
                    return;
                }
                int start = 0;
                int end = WAV.length - 1;
                if (range != null) {
                    Matcher match = RANGE.matcher(range);
                    if (!match.matches()) {
                        respond(output, "416 Range Not Satisfiable", 0, "");
                        return;
                    }
                    start = Integer.parseInt(match.group(1));
                    if (!match.group(2).isEmpty()) end = Math.min(end, Integer.parseInt(match.group(2)));
                    if (start < 0 || start > end) {
                        respond(output, "416 Range Not Satisfiable", 0, "");
                        return;
                    }
                }
                String extra = "Content-Type: audio/wav\r\nAccept-Ranges: bytes\r\n";
                if (range != null) extra += "Content-Range: bytes " + start + "-" + end + "/" + WAV.length + "\r\n";
                respond(output, range == null ? "200 OK" : "206 Partial Content", end - start + 1, extra);
                if (head) return;
                int first = Math.min(end + 1, start + 16384);
                output.write(WAV, start, first - start);
                output.flush();
                if (INTERRUPTED.compareAndSet(false, true)) {
                    System.out.println("INJECTED_TRUNCATION");
                    client.shutdownOutput();
                    return;
                }
                System.out.println("RECOVERED:" + start);
                System.out.flush();
                output.write(WAV, first, end + 1 - first);
                output.flush();
            } catch (Exception e) {
                System.out.println("SOURCE_IO:" + e.getClass().getSimpleName());
            }
        }
    }

    private static void respond(OutputStream output, String status, int length, String extra)
        throws Exception {
        String header = "HTTP/1.1 " + status + "\r\nConnection: close\r\nContent-Length: "
            + length + "\r\n" + extra + "\r\n";
        output.write(header.getBytes(StandardCharsets.US_ASCII));
        output.flush();
    }
}
