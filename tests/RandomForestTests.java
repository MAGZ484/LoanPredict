import java.util.Arrays;
import java.util.List;
import java.util.Random;

public class RandomForestTests {

    public static void test3_giniImpurityCalculation() {
        int[] labels = {1, 1, 1, 1, 0, 0, 0, 0};

        double rootGini = TreeNode.calculateClassImpurity(labels, new int[]{0, 1, 2, 3, 4, 5, 6, 7});
        double pureApproved = TreeNode.calculateClassImpurity(labels, new int[]{0, 1, 2, 3});
        double pureDenied = TreeNode.calculateClassImpurity(labels, new int[]{4, 5, 6, 7});
        double skewed = TreeNode.calculateClassImpurity(labels, new int[]{0, 1, 2, 4});

        TestAssertions.assertEquals(0.50, rootGini, 1e-6, "50/50 split Gini must be 0.50");
        TestAssertions.assertEquals(0.0, pureApproved, 1e-6, "Pure approved Gini must be 0.0");
        TestAssertions.assertEquals(0.0, pureDenied, 1e-6, "Pure denied Gini must be 0.0");
        TestAssertions.assertEquals(0.375, skewed, 1e-6, "75/25 split Gini must be 0.375");
    }

    public static void test4_bestDecisionSplit() {
        ApplicantDataPreprocessor preprocessor = new ApplicantDataPreprocessor();
        LoanDatabase db = new LoanDatabase(preprocessor);
        db.loadInMemoryData(ToyDatasetFixture.buildProfiles(), ToyDatasetFixture.buildLabels(), 0.0, 42L);

        int[] allRows = {0, 1, 2, 3, 4, 5, 6, 7};
        double[] bestSplit = TreeNode.findBestDecisionSplit(
            db.getTrainingFeatures(), db.getTrainingLabels(), allRows, new Random(42L)
        );

        TestAssertions.assertNotNull(bestSplit, "Best split should not be null");
        TestAssertions.assertEquals(9.0, bestSplit[0], 1e-6, "Best split feature should be Credit_History (index 9)");
        TestAssertions.assertEquals(0.5, bestSplit[1], 1e-6, "Best split threshold should be 0.5");
        TestAssertions.assertEquals(0.0, bestSplit[2], 1e-6, "Weighted Gini after Credit_History split should be 0.0");
    }

    public static void test5_treeNodeRoutingBoundary() {
        TreeNode leftLeaf = TreeNode.createLeafNode(0, 4);   // 0.0
        TreeNode rightLeaf = TreeNode.createLeafNode(4, 4);  // 1.0
        TreeNode root = TreeNode.createDecisionNode(9, 0.5, leftLeaf, rightLeaf);

        double[] belowThreshold = new double[11];
        belowThreshold[9] = 0.49;

        double[] exactThreshold = new double[11];
        exactThreshold[9] = 0.50;

        double[] aboveThreshold = new double[11];
        aboveThreshold[9] = 1.0;

        TestAssertions.assertEquals(0.0, root.predictApprovalProbability(belowThreshold), 1e-6,
            "Values strictly less than threshold must route left");
        TestAssertions.assertEquals(1.0, root.predictApprovalProbability(exactThreshold), 1e-6,
            "Values equal to threshold must route right (>=)");
        TestAssertions.assertEquals(1.0, root.predictApprovalProbability(aboveThreshold), 1e-6,
            "Values greater than threshold must route right");
    }

    public static void test6_ensembleAggregationAndDeterminism() {
        RandomForest forest = new RandomForest(5, 5, 2, 3, 42L);
        List<TreeNode> mockTrees = Arrays.asList(
            TreeNode.createLeafNode(1, 1),
            TreeNode.createLeafNode(1, 1),
            TreeNode.createLeafNode(1, 1),
            TreeNode.createLeafNode(0, 1),
            TreeNode.createLeafNode(0, 1)
        );
        forest.setTreeRootsForTesting(mockTrees);

        double[] dummyFeatures = new double[11];
        double prob = forest.predictApprovalProbability(dummyFeatures);
        TestAssertions.assertEquals(0.60, prob, 1e-6, "Average of [1,1,1,0,0] must be 0.60");
        TestAssertions.assertTrue(forest.isApprovalPredicted(prob), "0.60 must predict approved");
        TestAssertions.assertTrue(forest.isApprovalPredicted(0.50), "0.50 boundary must predict approved");
        TestAssertions.assertFalse(forest.isApprovalPredicted(0.499), "Below 0.50 must predict denied");

        // Verify deterministic training with identical seed
        ApplicantDataPreprocessor prep = new ApplicantDataPreprocessor();
        LoanDatabase db = new LoanDatabase(prep);
        db.loadInMemoryData(ToyDatasetFixture.buildProfiles(), ToyDatasetFixture.buildLabels(), 0.25, 42L);

        RandomForest rf1 = new RandomForest(15, 5, 2, 3, 99L);
        RandomForest rf2 = new RandomForest(15, 5, 2, 3, 99L);
        rf1.trainModel(db);
        rf2.trainModel(db);

        double[] sampleTestRow = db.getTestFeatures()[0];
        TestAssertions.assertEquals(
            rf1.predictApprovalProbability(sampleTestRow),
            rf2.predictApprovalProbability(sampleTestRow),
            1e-9,
            "Identical seeds must produce identical ensemble probabilities"
        );
    }
}
