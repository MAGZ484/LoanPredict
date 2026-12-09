import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class RandomForest {
    private final List<TreeNode> treeRoots;
    private final int numberOfTrees;
    private final int maxTreeDepth;
    private final int minSamplesToSplit;
    private final int featuresPerSplit;
    private final long randomSeed;

    public RandomForest(int numberOfTrees, int maxTreeDepth, int minSamplesToSplit,
                        int featuresPerSplit, long randomSeed) {
        if (numberOfTrees <= 0) {
            throw new IllegalArgumentException("numberOfTrees must be positive.");
        }
        this.treeRoots = new ArrayList<>();
        this.numberOfTrees = numberOfTrees;
        this.maxTreeDepth = Math.max(1, maxTreeDepth);
        this.minSamplesToSplit = Math.max(2, minSamplesToSplit);
        this.featuresPerSplit = Math.max(1, featuresPerSplit);
        this.randomSeed = randomSeed;
    }

    public void trainModel(LoanDatabase database) {
        if (database == null || !database.isDataLoaded()) {
            throw new IllegalStateException("LoanDatabase must be loaded before training.");
        }
        double[][] trainingFeatures = database.getTrainingFeatures();
        int[] trainingLabels = database.getTrainingLabels();
        int sampleCount = trainingLabels.length;

        Random rng = new Random(randomSeed);
        int[][] bootstrapSamples = new int[numberOfTrees][];
        for (int i = 0; i < numberOfTrees; i++) {
            bootstrapSamples[i] = database.bootstrapSample(sampleCount, rng);
        }
        trainModel(trainingFeatures, trainingLabels, bootstrapSamples);
    }

    public void trainModel(double[][] trainingFeatures, int[] trainingLabels, int[][] bootstrapSamples) {
        if (trainingFeatures == null || trainingLabels == null || bootstrapSamples == null
                || trainingFeatures.length == 0 || trainingFeatures.length != trainingLabels.length) {
            throw new IllegalArgumentException("Invalid training data or bootstrap samples.");
        }

        treeRoots.clear();
        Random rng = new Random(randomSeed);
        int treesToBuild = Math.min(numberOfTrees, bootstrapSamples.length);

        for (int i = 0; i < treesToBuild; i++) {
            TreeNode root = buildDecisionTree(trainingFeatures, trainingLabels, bootstrapSamples[i], 0, rng);
            treeRoots.add(root);
        }
    }

    // Helper for Unit Test 6 (Bagging Ensemble Aggregation with preset leaf roots)
    public void setTreeRootsForTesting(List<TreeNode> customTrees) {
        treeRoots.clear();
        if (customTrees != null) {
            treeRoots.addAll(customTrees);
        }
    }

    public double predictApprovalProbability(double[] features) {
        if (!isModelTrained()) {
            throw new IllegalStateException("RandomForest model has not been trained yet.");
        }
        double sum = 0.0;
        for (TreeNode root : treeRoots) {
            sum += root.predictApprovalProbability(features);
        }
        return sum / treeRoots.size();
    }

    public boolean isApprovalPredicted(double probability) {
        return probability >= 0.5;
    }

    public Map<String, Double> evaluateModel(double[][] testFeatures, int[] testLabels) {
        if (!isModelTrained()) {
            throw new IllegalStateException("RandomForest model has not been trained yet.");
        }
        if (testFeatures == null || testLabels == null || testFeatures.length != testLabels.length
                || testFeatures.length == 0) {
            throw new IllegalArgumentException("Test features and labels must be non-empty and equal length.");
        }

        int tp = 0;
        int tn = 0;
        int fp = 0;
        int fn = 0;
        int historicallyApproved = 0;

        for (int i = 0; i < testFeatures.length; i++) {
            double prob = predictApprovalProbability(testFeatures[i]);
            boolean predictedApproved = isApprovalPredicted(prob);
            boolean actualApproved = (testLabels[i] == 1);

            if (actualApproved) {
                historicallyApproved++;
            }
            if (predictedApproved && actualApproved) {
                tp++;
            } else if (!predictedApproved && !actualApproved) {
                tn++;
            } else if (predictedApproved) {
                fp++;
            } else {
                fn++;
            }
        }

        int total = testFeatures.length;
        double accuracy = (double) (tp + tn) / total;
        double alwaysApprovedBaseline = (double) historicallyApproved / total;

        Map<String, Double> metrics = new LinkedHashMap<>();
        metrics.put("accuracy", accuracy);
        metrics.put("alwaysApprovedBaseline", alwaysApprovedBaseline);
        metrics.put("truePositives", (double) tp);
        metrics.put("trueNegatives", (double) tn);
        metrics.put("falsePositives", (double) fp);
        metrics.put("falseNegatives", (double) fn);
        metrics.put("totalTestRecords", (double) total);
        return metrics;
    }

    public int getNumberOfTrees() { return numberOfTrees; }
    public long getRandomSeed() { return randomSeed; }
    public boolean isModelTrained() { return !treeRoots.isEmpty(); }

    private TreeNode buildDecisionTree(double[][] trainingFeatures, int[] trainingLabels,
                                       int[] rowIndices, int currentDepth, Random random) {
        int totalCount = rowIndices.length;
        int approvedCount = 0;
        for (int idx : rowIndices) {
            if (trainingLabels[idx] == 1) {
                approvedCount++;
            }
        }

        double currentImpurity = TreeNode.calculateClassImpurity(trainingLabels, rowIndices);
        if (totalCount == 0
                || currentDepth >= maxTreeDepth
                || totalCount < minSamplesToSplit
                || currentImpurity == 0.0) {
            return TreeNode.createLeafNode(approvedCount, totalCount);
        }

        double[] bestSplit = TreeNode.findBestDecisionSplit(
            trainingFeatures, trainingLabels, rowIndices, featuresPerSplit, random);

        if (bestSplit == null) {
            return TreeNode.createLeafNode(approvedCount, totalCount);
        }

        int bestFeature = (int) bestSplit[0];
        double bestThreshold = bestSplit[1];
        int[][] splitRows = TreeNode.splitRowsByDecision(
            trainingFeatures, rowIndices, bestFeature, bestThreshold);

        int[] leftRows = splitRows[0];
        int[] rightRows = splitRows[1];
        if (leftRows.length == 0 || rightRows.length == 0) {
            return TreeNode.createLeafNode(approvedCount, totalCount);
        }

        TreeNode leftChild = buildDecisionTree(
            trainingFeatures, trainingLabels, leftRows, currentDepth + 1, random);
        TreeNode rightChild = buildDecisionTree(
            trainingFeatures, trainingLabels, rightRows, currentDepth + 1, random);

        return TreeNode.createDecisionNode(bestFeature, bestThreshold, leftChild, rightChild);
    }
}
