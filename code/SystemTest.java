import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class SystemTest {

    private static LoanDatabase db;
    private static ApplicantDataPreprocessor prep;
    private static RandomForest rf;
    private static AlternativeService altService;
    private LoanController controller;

    public static void main(String[] args) {
        SystemTest suite = new SystemTest();
        try {
            setup();
            suite.runAllTests();
            System.out.println("\nAll System Tests (T1.0 - T4.2) Successfully Passed");
        } catch (Throwable e) {
            System.err.println("\nTEST FAILED: " + e.getMessage());
            e.printStackTrace();
        }
    }

    static void setup() {
        prep = new ApplicantDataPreprocessor();
        db = new LoanDatabase(prep);
        db.loadAndPrepareData("loan_data.csv", 0.20, 42L);

        rf = new RandomForest(100, 10, 2, 3, 42L);
        rf.trainModel(db);

        altService = new AlternativeService(db);
    }

    void init() {
        controller = new LoanController(rf, altService, prep);
    }

    void runAllTests() throws Exception {
        init(); testT1_0_fullDatasetTraining();   System.out.println("[PASS] T1.0");
        init(); testT1_1_reducedDataset();        System.out.println("[PASS] T1.1");
        init(); testT1_2_minimalDataset();        System.out.println("[PASS] T1.2");
        init(); testT1_3_emptyDataset();          System.out.println("[PASS] T1.3");

        init(); testT2_0_normalSubmission();         System.out.println("[PASS] T2.0");
        init(); testT2_1_zeroAndNegativeLoan();      System.out.println("[PASS] T2.1");
        init(); testT2_2_negativeIncome();           System.out.println("[PASS] T2.2");
        init(); testT2_3_missingFieldsImputation();  System.out.println("[PASS] T2.3");

        init(); testT3_0_sliderAdjustment();         System.out.println("[PASS] T3.0");
        init(); testT3_1_peerMatchWithinThreshold(); System.out.println("[PASS] T3.1");
        init(); testT3_2_peerDistanceExceeded();     System.out.println("[PASS] T3.2");

        init(); testT4_0_higherLoanDiscovery();      System.out.println("[PASS] T4.0");
        init(); testT4_1_deniedProfileEarlyExit();   System.out.println("[PASS] T4.1");
        init(); testT4_2_noHigherLoanBoundary();     System.out.println("[PASS] T4.2");
    }

    private ApplicantProfile normalProfile() {
        ApplicantProfile p = new ApplicantProfile();
        p.setLoanID("LP001015");
        p.setGender("Male");
        p.setMarried("Yes");
        p.setDependents("0");
        p.setEducation("Graduate");
        p.setSelfEmployed("No");
        p.setApplicantIncome(5720.0);
        p.setCoApplicantIncome(0.0);
        p.setLoanAmount(110.0);
        p.setLoanAmountTerm(360);
        p.setCreditHistory(1);
        p.setPropertyArea("Urban");
        return p;
    }

    private Path makeSubsetCsv(Path tempDir, String name, int rowLimit) throws IOException {
        List<String> lines = Files.readAllLines(Path.of("loan_data.csv"));
        List<String> out = new ArrayList<>();
        out.add(lines.get(0));
        for (int i = 1; i <= Math.min(rowLimit, lines.size() - 1); i++) {
            out.add(lines.get(i));
        }
        Path file = tempDir.resolve(name);
        Files.write(file, out);
        return file;
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    private static void checkEquals(Object expected, Object actual) {
        if (expected == null && actual == null) return;
        if (expected != null && expected.equals(actual)) return;
        throw new AssertionError("Expected <" + expected + "> but got <" + actual + ">");
    }

    // --- T1: FR1 Model Training ---
    void testT1_0_fullDatasetTraining() {
        check(db.isDataLoaded(), "DB should be loaded");
        checkEquals(491, db.getTrainingLabels().length);
        checkEquals(123, db.getTestLabels().length);
        check(prep.hasLearnedRules(), "Preprocessor rules should be learned");
        check(rf.isModelTrained(), "RF should be trained");

        Map<String, Double> metrics = rf.evaluateModel(db.getTestFeatures(), db.getTestLabels());
        check(metrics.get("accuracy") >= 0.75, "Test accuracy < 0.75");
    }

    void testT1_1_reducedDataset() throws Exception {
        Path tempDir = Files.createTempDirectory("test_t1_1");
        Path csv = makeSubsetCsv(tempDir, "half.csv", 307);
        ApplicantDataPreprocessor subPrep = new ApplicantDataPreprocessor();
        LoanDatabase subDb = new LoanDatabase(subPrep);
        subDb.loadAndPrepareData(csv.toString(), 0.20, 42L);

        checkEquals(307, subDb.getTrainingLabels().length + subDb.getTestLabels().length);
        RandomForest subRf = new RandomForest(100, 10, 2, 3, 42L);
        subRf.trainModel(subDb);
        check(subPrep.hasLearnedRules(), "Subset preprocessor rules not learned");
    }

    void testT1_2_minimalDataset() throws Exception {
        Path tempDir = Files.createTempDirectory("test_t1_2");
        Path csv = makeSubsetCsv(tempDir, "tiny.csv", 10);
        ApplicantDataPreprocessor tinyPrep = new ApplicantDataPreprocessor();
        LoanDatabase tinyDb = new LoanDatabase(tinyPrep);
        tinyDb.loadAndPrepareData(csv.toString(), 0.20, 42L);

        checkEquals(10, tinyDb.getTrainingLabels().length + tinyDb.getTestLabels().length);
        RandomForest tinyRf = new RandomForest(100, 10, 2, 3, 42L);
        tinyRf.trainModel(tinyDb);
    }

    void testT1_3_emptyDataset() throws Exception {
        Path tempDir = Files.createTempDirectory("test_t1_3");
        Path csv = makeSubsetCsv(tempDir, "empty.csv", 0);
        LoanDatabase emptyDb = new LoanDatabase(new ApplicantDataPreprocessor());

        boolean threw = false;
        try {
            emptyDb.loadAndPrepareData(csv.toString(), 0.20, 42L);
        } catch (IllegalArgumentException e) {
            threw = e.getMessage().contains("Dataset is empty: at least one training and test record required");
        }
        check(threw, "Expected empty dataset exception");
    }

    // --- T2: FR1 Prediction & Validation ---
    void testT2_0_normalSubmission() {
        LoanAnalysisResult res = controller.submitApplication(normalProfile());
        check(res.isValid(), "Should be valid");
        check(res.isApproved(), "Should be approved");
        check(res.getApprovalProbability() > 0.6875, "Prob should be > 0.6875");
        check(controller.getOriginalResult() != null, "Original result should be saved");
    }

    void testT2_1_zeroAndNegativeLoan() {
        ApplicantProfile p1 = normalProfile();
        p1.setLoanAmount(0.0);
        LoanAnalysisResult r1 = controller.submitApplication(p1);
        check(!r1.isValid(), "0 loan should fail");
        checkEquals("LoanAmount must be greater than 0", r1.getErrorMessage());

        ApplicantProfile p2 = normalProfile();
        p2.setLoanAmount(-100.0);
        LoanAnalysisResult r2 = controller.submitApplication(p2);
        check(!r2.isValid(), "Negative loan should fail");
        checkEquals("LoanAmount must be greater than 0", r2.getErrorMessage());
    }

    void testT2_2_negativeIncome() {
        ApplicantProfile p = normalProfile();
        p.setApplicantIncome(-500.0);

        LoanAnalysisResult res = controller.submitApplication(p);
        check(!res.isValid(), "Negative income should fail");
        checkEquals("ApplicantIncome cannot be negative", res.getErrorMessage());
        check(controller.getOriginalResult() == null, "No result should be stored");
    }

    void testT2_3_missingFieldsImputation() {
        ApplicantProfile p = normalProfile();
        p.setCreditHistory(null);
        p.setApplicantIncome(null);

        LoanAnalysisResult res = controller.submitApplication(p);
        check(res.isValid(), "Imputed profile should be valid");
        check(res.getAnalyzedProfile().getApplicantIncome() != null, "Income should be imputed");
        check(res.getEstimatedFields().contains("Credit_History"), "Should flag Credit_History");
        check(res.getEstimatedFields().contains("ApplicantIncome"), "Should flag ApplicantIncome");
    }

    // --- T3: FR2 What-If & Peer Match ---
    void testT3_0_sliderAdjustment() {
        ApplicantProfile base = normalProfile();
        controller.submitApplication(base);

        ApplicantProfile updatedProfile = base.copyProfile();
        updatedProfile.setApplicantIncome(7000.0);
        LoanAnalysisResult res = controller.updateApplication(updatedProfile);

        check(res.isValid(), "Updated profile should be valid");
        checkEquals(7000.0, controller.getCurrentResult().getAnalyzedProfile().getApplicantIncome());
        checkEquals(5720.0, controller.getOriginalResult().getAnalyzedProfile().getApplicantIncome());
    }

    void testT3_1_peerMatchWithinThreshold() {
        LoanAnalysisResult res = controller.submitApplication(normalProfile());
        check(res.getClosestPeerMetrics() != null, "Should find peer within d <= 0.15");
    }

    void testT3_2_peerDistanceExceeded() {
        ApplicantProfile p = new ApplicantProfile();
        p.setLoanID("TEST_MISMATCH");
        p.setGender("Female");
        p.setMarried("No");
        p.setDependents("3+");
        p.setEducation("Not Graduate");
        p.setSelfEmployed("Yes");
        p.setApplicantIncome(1200.0);
        p.setCoApplicantIncome(0.0);
        p.setLoanAmount(450.0);
        p.setLoanAmountTerm(180);
        p.setCreditHistory(0);
        p.setPropertyArea("Rural");

        LoanAnalysisResult res = controller.submitApplication(p);
        check(res.getClosestPeerMetrics() == null, "Peer metrics should be null when d > 0.15");
        checkEquals("No reasonably close approved applicant was found", res.getPeerComparisonMessage());
    }

    // --- T4: FR3 Alternative Loan Offers ---
    void testT4_0_higherLoanDiscovery() {
        controller.submitApplication(normalProfile());
        LoanAnalysisResult res = controller.requestHigherLoanOptions();

        check(res.getSuggestedLoanAmount() != null, "Should suggest higher loan");
        check(res.getSuggestedLoanAmount() > 110.0, "Suggested loan should be > 110.0");
        check(res.getSuggestedLoanTerm() != null, "Should suggest loan term");
    }

    void testT4_1_deniedProfileEarlyExit() {
        ApplicantProfile p = normalProfile();
        p.setCreditHistory(0);
        LoanAnalysisResult init = controller.submitApplication(p);
        check(!init.isApproved(), "Credit_History = 0 should be denied");

        LoanAnalysisResult res = controller.requestHigherLoanOptions();
        check(res.getSuggestedLoanAmount() == null, "Should not suggest loan when denied");
        checkEquals("This feature is only available for applications predicted to be approved",
                res.getSuggestionMessage());
    }

    void testT4_2_noHigherLoanBoundary() {
        ApplicantProfile p = normalProfile();
        p.setLoanAmount(600.0);
        controller.submitApplication(p);

        LoanAnalysisResult res = controller.requestHigherLoanOptions();
        check(res.getSuggestedLoanAmount() == null, "Should not suggest higher loan at boundary");
        checkEquals("None of the similar approved applicants received a higher loan amount",
                res.getSuggestionMessage());
    }
}