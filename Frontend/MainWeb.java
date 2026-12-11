import java.awt.Desktop;
import java.net.URI;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Starts LoanPredict with the browser front end instead of the Swing window.
 * Startup mirrors Main.java exactly (same split, seeds and model settings).
 *
 * Usage (from the code/ folder):
 *   javac *.java
 *   java MainWeb [csvPath] [webFolder] [port]
 * Defaults: ../data/loan_data.csv  ../web  8080
 */
public class MainWeb {
    public static void main(String[] args) {
        String csvPath = args.length > 0 ? args[0] : "../data/loan_data.csv";
        String webDir = args.length > 1 ? args[1] : "../web";
        int port = args.length > 2 ? Integer.parseInt(args[2]) : 8080;

        try {
            ApplicantDataPreprocessor preprocessor = new ApplicantDataPreprocessor();
            LoanDatabase database = new LoanDatabase(preprocessor);
            database.loadAndPrepareData(csvPath, 0.20, 42L);

            RandomForest rfModel = new RandomForest(100, 10, 2, 3, 42L);
            rfModel.trainModel(database);

            Map<String, Double> metrics = rfModel.evaluateModel(
                    database.getTestFeatures(), database.getTestLabels()
            );
            System.out.printf("LoanPredict Startup Complete | Test Accuracy: %.4f | Baseline Approved: %.4f%n",
                    metrics.get("accuracy"), metrics.get("alwaysApprovedBaseline"));

            AlternativeService alternativeService = new AlternativeService(database);
            LoanController controller = new LoanController(rfModel, alternativeService, preprocessor);

            WebServer web = new WebServer(controller, Paths.get(webDir));
            web.start(port);

            String url = "http://localhost:" + port + "/";
            System.out.println("LoanPredict web interface is running at " + url + "  (press Ctrl+C to stop)");
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(new URI(url));
                }
            } catch (Exception ignored) {
                // Headless machine: open the address above in a browser yourself.
            }
        } catch (Exception e) {
            System.err.println("Fatal startup error initializing LoanPredict: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
