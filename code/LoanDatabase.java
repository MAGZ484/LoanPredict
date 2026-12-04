import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class LoanDatabase {
    public LoanDatabase(ApplicantDataPreprocessor preprocessor) {}

    public void loadAndPrepareData(String csvPath, double testFraction, long randomSeed) {}

    public int[] bootstrapSample(int sampleCount, Random random) {
        return new int[sampleCount];
    }

    public ApplicantProfile getHistoricalProfile(int recordIndex) {
        return new ApplicantProfile();
    }

    public List<Integer> getApprovedRecordIndices() {
        return new ArrayList<>();
    }

    public Set<String> getFilledFieldNames(int recordIndex) {
        return new HashSet<>();
    }

    public double getPercentileRank(String fieldName, double value) {
        return 0.0;
    }

    public double[][] getTrainingFeatures() { return new double[0][0]; }
    public int[] getTrainingLabels() { return new int[0]; }
    public double[][] getTestFeatures() { return new double[0][0]; }
    public int[] getTestLabels() { return new int[0]; }
    public boolean isDataLoaded() { return false; }
}
