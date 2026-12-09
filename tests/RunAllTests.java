import java.util.Map;

public class RunAllTests {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("=== LoanPredict Unit Test Suite ===");

        runTest("Unit Test 1: Preprocessing & Imputation", DataPipelineTests::test1_preprocessingAndImputation);
        runTest("Unit Test 2: LoanDatabase Split & Bootstrap", DataPipelineTests::test2_databaseSplitAndBootstrap);
        runTest("Unit Test 3: TreeNode Gini Impurity", RandomForestTests::test3_giniImpurityCalculation);
        runTest("Unit Test 4: TreeNode Best Decision Split", RandomForestTests::test4_bestDecisionSplit);
        runTest("Unit Test 5: TreeNode Routing Boundary (< vs >=)", RandomForestTests::test5_treeNodeRoutingBoundary);
        runTest("Unit Test 6: RandomForest Ensemble & Determinism", RandomForestTests::test6_ensembleAggregationAndDeterminism);
        runTest("Unit Test 7: AlternativeService Distance & FR2/FR3", AlternativeServiceTests::test7_profileDistanceAndSuggestions);
        runTest("NFR2 Check: Real 614-Row Dataset Evaluation", RunAllTests::checkRealDatasetNFR2);

        System.out.println("-----------------------------------");
        System.out.println("Passed: " + passed + " | Failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void runTest(String name, Runnable test) {
        try {
            test.run();
            System.out.println("[PASS] " + name);
            passed++;
        } catch (Throwable t) {
            System.out.println("[FAIL] " + name + " -> " + t.getMessage());
            failed++;
        }
    }

    private static void checkRealDatasetNFR2() {
        ApplicantDataPreprocessor preprocessor = new ApplicantDataPreprocessor();
        LoanDatabase db = new LoanDatabase(preprocessor);
        db.loadAndPrepareData("data/loan_data.csv", 0.20, 42L);

        TestAssertions.assertEquals(491, db.getTrainingFeatures().length, "Expected 491 training rows from 614-row CSV");
        TestAssertions.assertEquals(123, db.getTestFeatures().length, "Expected 123 test rows from 614-row CSV");

        RandomForest forest = new RandomForest(100, 10, 2, 3, 42L);
        forest.trainModel(db);

        Map<String, Double> metrics = forest.evaluateModel(db.getTestFeatures(), db.getTestLabels());
        double accuracy = metrics.get("accuracy");
        double baseline = metrics.get("alwaysApprovedBaseline");

        System.out.printf("       -> Real CSV Test Accuracy: %.2f%% vs. Always-Approved Baseline: %.2f%% (TP=%.0f, TN=%.0f, FP=%.0f, FN=%.0f)%n",
            accuracy * 100.0, baseline * 100.0,
            metrics.get("truePositives"), metrics.get("trueNegatives"),
            metrics.get("falsePositives"), metrics.get("falseNegatives"));

        TestAssertions.assertTrue(accuracy >= baseline,
            "RandomForest accuracy must meet or exceed always-approved baseline");
    }
}
