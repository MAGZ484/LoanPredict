import javax.swing.SwingUtilities;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        String csvPath = args.length > 0 ? args[0] : "loan_data.csv";

        try {
            // 1. Layer 4 & Layer 3: Load CSV, 80/20 split (seed 42), and fit preprocessing rules
            ApplicantDataPreprocessor preprocessor = new ApplicantDataPreprocessor();
            LoanDatabase database = new LoanDatabase(preprocessor);
            database.loadAndPrepareData(csvPath, 0.20, 42L);

            // 2. Layer 3: Train Random Forest (100 trees, depth 10, minSplit 2, 3 features/split, seed 42)
            RandomForest rfModel = new RandomForest(100, 10, 2, 3, 42L);
            rfModel.trainModel(database);

            // Evaluate on 20% held-out test set
            Map<String, Double> metrics = rfModel.evaluateModel(
                    database.getTestFeatures(), database.getTestLabels()
            );
            System.out.printf("LoanPredict Startup Complete | Test Accuracy: %.4f | Baseline Approved: %.4f%n",
                    metrics.get("accuracy"), metrics.get("alwaysApprovedBaseline"));

            // 3. Layer 3 & Layer 2: Wire AlternativeService and LoanController
            AlternativeService alternativeService = new AlternativeService(database);
            LoanController controller = new LoanController(rfModel, alternativeService, preprocessor);

            // 4. Layer 1: Launch Swing UI
            SwingUtilities.invokeLater(() -> {
                LoanPredictUI ui = new LoanPredictUI(controller);
                ui.setVisible(true);
            });

        } catch (Exception e) {
            System.err.println("Fatal startup error initializing LoanPredict: " + e.getMessage());
            e.printStackTrace();
        }
    }
}