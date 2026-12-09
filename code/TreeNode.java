import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

public class TreeNode {
    private final int featureIndex;
    private final double splitValueThreshold;
    private final TreeNode leftChild;
    private final TreeNode rightChild;
    private final boolean leafNode;
    private final double approvalProbability;

    private TreeNode(int featureIndex, double splitThreshold, TreeNode leftChild,
                     TreeNode rightChild, boolean leafNode, double approvalProbability) {
        this.featureIndex = featureIndex;
        this.splitValueThreshold = splitThreshold;
        this.leftChild = leftChild;
        this.rightChild = rightChild;
        this.leafNode = leafNode;
        this.approvalProbability = approvalProbability;
    }

    public static TreeNode createLeafNode(int approvedCount, int totalCount) {
        double probability = (totalCount <= 0) ? 0.0 : ((double) approvedCount / totalCount);
        return new TreeNode(-1, 0.0, null, null, true, probability);
    }

    public static TreeNode createDecisionNode(int featureIndex, double splitThreshold,
                                              TreeNode leftChild, TreeNode rightChild) {
        if (leftChild == null || rightChild == null) {
            throw new IllegalArgumentException("Decision node must have two non-null children.");
        }
        return new TreeNode(featureIndex, splitThreshold, leftChild, rightChild, false, 0.0);
    }

    public double predictApprovalProbability(double[] features) {
        if (leafNode) {
            return approvalProbability;
        }
        if (features[featureIndex] < splitValueThreshold) {
            return leftChild.predictApprovalProbability(features);
        }
        return rightChild.predictApprovalProbability(features);
    }

    public static double calculateClassImpurity(int[] trainingLabels, int[] rowIndices) {
        if (rowIndices == null || rowIndices.length == 0) {
            return 0.0;
        }
        int approvedCount = 0;
        for (int idx : rowIndices) {
            if (trainingLabels[idx] == 1) {
                approvedCount++;
            }
        }
        int total = rowIndices.length;
        double pApproved = (double) approvedCount / total;
        double pDenied = 1.0 - pApproved;
        return 1.0 - (pApproved * pApproved + pDenied * pDenied);
    }

    public static double[] findBestDecisionSplit(double[][] trainingFeatures, int[] trainingLabels,
                                                 int[] rowIndices, Random random) {
        if (trainingFeatures == null || trainingFeatures.length == 0 || rowIndices == null || rowIndices.length < 2) {
            return null;
        }
        int numFeatures = trainingFeatures[0].length;
        int[] allFeatures = new int[numFeatures];
        for (int i = 0; i < numFeatures; i++) {
            allFeatures[i] = i;
        }
        return findBestDecisionSplit(trainingFeatures, trainingLabels, rowIndices, allFeatures);
    }

    public static double[] findBestDecisionSplit(double[][] trainingFeatures, int[] trainingLabels,
                                                 int[] rowIndices, int featuresPerSplit, Random random) {
        if (trainingFeatures == null || trainingFeatures.length == 0 || rowIndices == null || rowIndices.length < 2) {
            return null;
        }
        int totalFeatures = trainingFeatures[0].length;
        int count = Math.max(1, Math.min(featuresPerSplit, totalFeatures));
        List<Integer> featurePool = new ArrayList<>(totalFeatures);
        for (int i = 0; i < totalFeatures; i++) {
            featurePool.add(i);
        }
        Random rng = (random == null) ? new Random() : random;
        Collections.shuffle(featurePool, rng);

        int[] candidateFeatures = new int[count];
        for (int i = 0; i < count; i++) {
            candidateFeatures[i] = featurePool.get(i);
        }
        return findBestDecisionSplit(trainingFeatures, trainingLabels, rowIndices, candidateFeatures);
    }

    public static double[] findBestDecisionSplit(double[][] trainingFeatures, int[] trainingLabels,
                                                 int[] rowIndices, int[] candidateFeatures) {
        if (trainingFeatures == null || trainingFeatures.length == 0
                || rowIndices == null || rowIndices.length < 2
                || candidateFeatures == null || candidateFeatures.length == 0) {
            return null;
        }

        int bestFeature = -1;
        double bestThreshold = 0.0;
        double bestWeightedGini = Double.POSITIVE_INFINITY;
        int totalRows = rowIndices.length;

        for (int featureIdx : candidateFeatures) {
            TreeSet<Double> uniqueValues = new TreeSet<>();
            for (int row : rowIndices) {
                uniqueValues.add(trainingFeatures[row][featureIdx]);
            }
            if (uniqueValues.size() < 2) {
                continue;
            }

            List<Double> sortedValues = new ArrayList<>(uniqueValues);
            for (int i = 0; i < sortedValues.size() - 1; i++) {
                double threshold = (sortedValues.get(i) + sortedValues.get(i + 1)) / 2.0;

                int leftTotal = 0;
                int leftApproved = 0;
                int rightTotal = 0;
                int rightApproved = 0;

                for (int row : rowIndices) {
                    if (trainingFeatures[row][featureIdx] < threshold) {
                        leftTotal++;
                        if (trainingLabels[row] == 1) leftApproved++;
                    } else {
                        rightTotal++;
                        if (trainingLabels[row] == 1) rightApproved++;
                    }
                }

                if (leftTotal == 0 || rightTotal == 0) {
                    continue;
                }

                double leftGini = computeGiniFromCounts(leftApproved, leftTotal);
                double rightGini = computeGiniFromCounts(rightApproved, rightTotal);
                double weightedGini = ((double) leftTotal / totalRows) * leftGini
                        + ((double) rightTotal / totalRows) * rightGini;

                if (weightedGini < bestWeightedGini) {
                    bestWeightedGini = weightedGini;
                    bestFeature = featureIdx;
                    bestThreshold = threshold;
                }
            }
        }

        if (bestFeature == -1) {
            return null;
        }
        return new double[] { bestFeature, bestThreshold, bestWeightedGini };
    }

    public static int[][] splitRowsByDecision(double[][] trainingFeatures, int[] rowIndices,
                                              int featureIndex, double splitThreshold) {
        int leftCount = 0;
        for (int row : rowIndices) {
            if (trainingFeatures[row][featureIndex] < splitThreshold) {
                leftCount++;
            }
        }
        int[] leftRows = new int[leftCount];
        int[] rightRows = new int[rowIndices.length - leftCount];
        int l = 0;
        int r = 0;
        for (int row : rowIndices) {
            if (trainingFeatures[row][featureIndex] < splitThreshold) {
                leftRows[l++] = row;
            } else {
                rightRows[r++] = row;
            }
        }
        return new int[][] { leftRows, rightRows };
    }

    private static double computeGiniFromCounts(int approvedCount, int totalCount) {
        if (totalCount == 0) return 0.0;
        double p1 = (double) approvedCount / totalCount;
        double p0 = 1.0 - p1;
        return 1.0 - (p1 * p1 + p0 * p0);
    }

    public boolean isLeafNode() { return leafNode; }
    public int getFeatureIndex() { return featureIndex; }
    public double getSplitValueThreshold() { return splitValueThreshold; }
    public double getApprovalProbability() { return approvalProbability; }
}
