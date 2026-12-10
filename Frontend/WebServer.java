import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Web front-end bridge for LoanPredict.
 *
 * Layer 1 (browser: index.html, styles.css, app.js) talks to Layer 2 (LoanController)
 * through four small JSON endpoints. No backend class is changed; the existing
 * Swing UI (Main / LoanPredictUI) keeps working.
 *
 *   POST /api/submit   -> controller.submitApplication(profile)
 *   POST /api/update   -> controller.updateApplication(profile)
 *   POST /api/suggest  -> controller.requestHigherLoanOptions()
 *   GET  /api/state    -> controller.getOriginalResult() / getCurrentResult()
 *
 * Every API response has the shape {"result": ..., "original": ..., "current": ...}.
 * The server listens on 127.0.0.1 only, and handles one request at a time because
 * LoanController keeps the original/current results as shared state.
 */
public class WebServer {
    private final LoanController controller;
    private final Path webRoot;
    private HttpServer server;
    private int port;

    public WebServer(LoanController controller, Path webRoot) {
        this.controller = controller;
        this.webRoot = webRoot.toAbsolutePath().normalize();
    }

    public void start(int port) throws IOException {
        if (!Files.isDirectory(webRoot)) {
            throw new IOException("Web folder not found: " + webRoot);
        }
        this.port = port;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/submit", ex -> handleApi(ex, "submit"));
        server.createContext("/api/update", ex -> handleApi(ex, "update"));
        server.createContext("/api/suggest", ex -> handleApi(ex, "suggest"));
        server.createContext("/api/state", ex -> handleApi(ex, "state"));
        server.createContext("/", this::serveStatic);
        server.setExecutor(Executors.newSingleThreadExecutor());
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    // ------------------------------------------------------------------ API

    private void handleApi(HttpExchange ex, String action) throws IOException {
        try {
            if (!originAllowed(ex)) {
                sendJson(ex, 403, "{\"error\":\"Forbidden origin\"}");
                return;
            }
            String method = ex.getRequestMethod();
            boolean isState = action.equals("state");
            if ((isState && !method.equals("GET")) || (!isState && !method.equals("POST"))) {
                ex.getResponseHeaders().set("Allow", isState ? "GET" : "POST");
                sendJson(ex, 405, "{\"error\":\"Method not allowed\"}");
                return;
            }

            LoanAnalysisResult result;
            switch (action) {
                case "submit":
                    result = controller.submitApplication(readProfile(ex));
                    break;
                case "update":
                    result = controller.updateApplication(readProfile(ex));
                    break;
                case "suggest":
                    result = controller.requestHigherLoanOptions();
                    break;
                default:
                    result = controller.getCurrentResult();
                    break;
            }
            sendJson(ex, 200, stateJson(result));
        } catch (IllegalArgumentException e) {
            LoanAnalysisResult err = LoanAnalysisResult.error(e.getMessage());
            sendJson(ex, 200, stateJson(err));
        } catch (RuntimeException e) {
            e.printStackTrace();
            sendJson(ex, 500, "{\"error\":\"Unexpected server error\"}");
        }
    }

    private boolean originAllowed(HttpExchange ex) {
        String origin = ex.getRequestHeaders().getFirst("Origin");
        if (origin == null) {
            return true;
        }
        return origin.equals("http://localhost:" + port) || origin.equals("http://127.0.0.1:" + port);
    }

    private String stateJson(LoanAnalysisResult result) {
        return "{\"result\":" + resultJson(result)
                + ",\"original\":" + resultJson(controller.getOriginalResult())
                + ",\"current\":" + resultJson(controller.getCurrentResult()) + "}";
    }

    private ApplicantProfile readProfile(HttpExchange ex) throws IOException {
        byte[] body;
        try (InputStream in = ex.getRequestBody()) {
            body = in.readAllBytes();
        }
        if (body.length > 20_000) {
            throw new IllegalArgumentException("Request is too large.");
        }
        Map<String, String> m = parseFlatJson(new String(body, StandardCharsets.UTF_8));

        ApplicantProfile p = new ApplicantProfile();
        p.setLoanID(text(m.get("loanId")));
        p.setGender(text(m.get("gender")));
        p.setMarried(text(m.get("married")));
        p.setDependents(text(m.get("dependents")));
        p.setEducation(text(m.get("education")));
        p.setSelfEmployed(text(m.get("selfEmployed")));
        p.setApplicantIncome(toDouble(m.get("applicantIncome"), "Applicant income"));
        p.setCoApplicantIncome(toDouble(m.get("coApplicantIncome"), "Co-applicant income"));
        p.setLoanAmount(toDouble(m.get("loanAmount"), "Loan amount"));
        p.setLoanAmountTerm(toInt(m.get("loanAmountTerm"), "Loan term"));
        p.setCreditHistory(toInt(m.get("creditHistory"), "Credit history"));
        p.setPropertyArea(text(m.get("propertyArea")));
        return p;
    }

    private static String text(String v) {
        return (v == null || v.trim().isEmpty()) ? null : v.trim();
    }

    private static Double toDouble(String v, String label) {
        if (v == null || v.trim().isEmpty()) {
            return null;
        }
        try {
            double d = Double.parseDouble(v.trim());
            if (Double.isNaN(d) || Double.isInfinite(d)) {
                throw new NumberFormatException();
            }
            return d;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " must be a number, or left blank.");
        }
    }

    private static Integer toInt(String v, String label) {
        if (v == null || v.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " must be a whole number, or left blank.");
        }
    }

    // ------------------------------------------------------- JSON (no libraries)

    private static String resultJson(LoanAnalysisResult r) {
        if (r == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"valid\":").append(r.isValid());
        sb.append(",\"errorMessage\":").append(str(r.getErrorMessage()));
        sb.append(",\"approved\":").append(r.isApproved());
        sb.append(",\"approvalProbability\":").append(num(r.getApprovalProbability()));

        sb.append(",\"estimatedFields\":[");
        List<String> fields = r.getEstimatedFields();
        if (fields != null) {
            for (int i = 0; i < fields.size(); i++) {
                if (i > 0) {
                    sb.append(',');
                }
                sb.append(str(fields.get(i)));
            }
        }
        sb.append(']');

        sb.append(",\"analyzedProfile\":").append(profileJson(r.getAnalyzedProfile()));

        sb.append(",\"closestPeerMetrics\":");
        Map<String, Double> peer = r.getClosestPeerMetrics();
        if (peer == null) {
            sb.append("null");
        } else {
            sb.append('{');
            boolean first = true;
            for (Map.Entry<String, Double> e : peer.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append(str(e.getKey())).append(':').append(num(e.getValue()));
            }
            sb.append('}');
        }

        sb.append(",\"peerComparisonMessage\":").append(str(r.getPeerComparisonMessage()));
        sb.append(",\"suggestedLoanAmount\":").append(num(r.getSuggestedLoanAmount()));
        sb.append(",\"suggestedLoanTerm\":").append(num(r.getSuggestedLoanTerm()));
        sb.append(",\"suggestionMessage\":").append(str(r.getSuggestionMessage()));
        sb.append('}');
        return sb.toString();
    }

    private static String profileJson(ApplicantProfile p) {
        if (p == null) {
            return "null";
        }
        return "{\"loanId\":" + str(p.getLoanID())
                + ",\"gender\":" + str(p.getGender())
                + ",\"married\":" + str(p.getMarried())
                + ",\"dependents\":" + str(p.getDependents())
                + ",\"education\":" + str(p.getEducation())
                + ",\"selfEmployed\":" + str(p.getSelfEmployed())
                + ",\"applicantIncome\":" + num(p.getApplicantIncome())
                + ",\"coApplicantIncome\":" + num(p.getCoApplicantIncome())
                + ",\"loanAmount\":" + num(p.getLoanAmount())
                + ",\"loanAmountTerm\":" + num(p.getLoanAmountTerm())
                + ",\"creditHistory\":" + num(p.getCreditHistory())
                + ",\"propertyArea\":" + str(p.getPropertyArea()) + "}";
    }

    private static String num(Number n) {
        if (n == null) {
            return "null";
        }
        if (n instanceof Double && (((Double) n).isNaN() || ((Double) n).isInfinite())) {
            return "null";
        }
        return n.toString();
    }

    private static String str(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    /** Parses one flat JSON object of string / number / null values. */
    static Map<String, String> parseFlatJson(String s) {
        Map<String, String> out = new HashMap<>();
        int i = skipWs(s, 0);
        if (i >= s.length() || s.charAt(i) != '{') {
            throw new IllegalArgumentException("Request body must be a JSON object.");
        }
        i++;
        int[] pos = new int[1];
        while (true) {
            i = skipWs(s, i);
            if (i >= s.length()) {
                throw new IllegalArgumentException("Malformed JSON request.");
            }
            char c = s.charAt(i);
            if (c == '}') {
                break;
            }
            if (c == ',') {
                i++;
                continue;
            }
            if (c != '"') {
                throw new IllegalArgumentException("Malformed JSON request.");
            }
            pos[0] = i;
            String key = readString(s, pos);
            i = skipWs(s, pos[0]);
            if (i >= s.length() || s.charAt(i) != ':') {
                throw new IllegalArgumentException("Malformed JSON request.");
            }
            i = skipWs(s, i + 1);
            if (i >= s.length()) {
                throw new IllegalArgumentException("Malformed JSON request.");
            }
            String value;
            if (s.charAt(i) == '"') {
                pos[0] = i;
                value = readString(s, pos);
                i = pos[0];
            } else {
                int start = i;
                while (i < s.length() && ",}".indexOf(s.charAt(i)) < 0) {
                    i++;
                }
                String raw = s.substring(start, i).trim();
                value = raw.equals("null") ? null : raw;
            }
            out.put(key, value);
        }
        return out;
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static String readString(String s, int[] pos) {
        int i = pos[0] + 1;
        StringBuilder sb = new StringBuilder();
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') {
                pos[0] = i;
                return sb.toString();
            }
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (i >= s.length()) {
                break;
            }
            char e = s.charAt(i++);
            switch (e) {
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 't': sb.append('\t'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'u':
                    if (i + 4 > s.length()) {
                        throw new IllegalArgumentException("Malformed JSON request.");
                    }
                    try {
                        sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("Malformed JSON request.");
                    }
                    i += 4;
                    break;
                default:
                    sb.append(e);
            }
        }
        throw new IllegalArgumentException("Malformed JSON request.");
    }

    // ---------------------------------------------------------------- static files

    private void serveStatic(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        if (!method.equals("GET") && !method.equals("HEAD")) {
            sendBytes(ex, 405, "text/plain; charset=utf-8", "Method not allowed".getBytes(StandardCharsets.UTF_8), false);
            return;
        }
        String urlPath = ex.getRequestURI().getPath();
        if (urlPath.equals("/")) {
            urlPath = "/index.html";
        }
        Path file;
        try {
            file = webRoot.resolve(urlPath.substring(1)).normalize();
        } catch (InvalidPathException e) {
            sendBytes(ex, 400, "text/plain; charset=utf-8", "Bad request".getBytes(StandardCharsets.UTF_8), false);
            return;
        }
        if (!file.startsWith(webRoot) || !Files.isRegularFile(file)) {
            sendBytes(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes(StandardCharsets.UTF_8), false);
            return;
        }
        sendBytes(ex, 200, contentType(file.getFileName().toString()), Files.readAllBytes(file), method.equals("HEAD"));
    }

    private static String contentType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }

    private static void sendJson(HttpExchange ex, int status, String json) throws IOException {
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        sendBytes(ex, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8), false);
    }

    private static void sendBytes(HttpExchange ex, int status, String type, byte[] data, boolean headOnly) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        if (headOnly || data.length == 0) {
            ex.sendResponseHeaders(status, -1);
            ex.close();
            return;
        }
        ex.sendResponseHeaders(status, data.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(data);
        }
    }
}
