import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class LoanDatabase {
    private static final List<String> REQUIRED_COLUMNS = Arrays.asList(
        "Loan_ID", "Gender", "Married", "Dependents", "Education", "Self_Employed",
        "ApplicantIncome", "CoapplicantIncome", "LoanAmount",
        "Loan_Amount_Term", "Credit_History", "Property_Area", "Loan_Status"
    );

    private static final List<String> NUMERIC_REFERENCE_FIELDS = Arrays.asList(
        "ApplicantIncome", "CoapplicantIncome", "LoanAmount",
        "Loan_Amount_Term", "Credit_History"
    );

    private final List<ApplicantProfile> historicalProfiles;
    private final List<Boolean> historicalApprovalLabels;
    private final List<Set<String>> filledFieldsByRecord;
    private final List<Integer> approvedRecordIndices;
    private final Map<String, List<Double>> numericReferenceValues;
    private double[][] trainingFeatures;
    private int[] trainingLabels;
    private double[][] testFeatures;
    private int[] testLabels;
    private final ApplicantDataPreprocessor preprocessor;
    private boolean dataLoaded;

    public LoanDatabase(ApplicantDataPreprocessor preprocessor) {
        if (preprocessor == null) {
            throw new IllegalArgumentException("Preprocessor cannot be null.");
        }
        this.preprocessor = preprocessor;
        this.historicalProfiles = new ArrayList<>();
        this.historicalApprovalLabels = new ArrayList<>();
        this.filledFieldsByRecord = new ArrayList<>();
        this.approvedRecordIndices = new ArrayList<>();
        this.numericReferenceValues = new HashMap<>();
        this.trainingFeatures = new double[0][0];
        this.trainingLabels = new int[0];
        this.testFeatures = new double[0][0];
        this.testLabels = new int[0];
        this.dataLoaded = false;
    }

    public void loadAndPrepareData(String csvPath, double testFraction, long randomSeed) {
        resetState();
        readHistoricalData(csvPath);
        prepareLoadedData(testFraction, randomSeed);
    }

    // Convenience helper for in-memory unit tests (e.g., 8-row toy dataset)
    public void loadInMemoryData(List<ApplicantProfile> profiles, List<Boolean> labels,
                                 double testFraction, long randomSeed) {
        resetState();
        if (profiles == null || labels == null || profiles.size() != labels.size()) {
            throw new IllegalArgumentException("Profiles and labels must be non-null and equal in size.");
        }
        for (int i = 0; i < profiles.size(); i++) {
            historicalProfiles.add(profiles.get(i).copyProfile());
            historicalApprovalLabels.add(labels.get(i));
        }
        prepareLoadedData(testFraction, randomSeed);
    }

    public int[] bootstrapSample(int sampleCount, Random random) {
        if (sampleCount <= 0) {
            throw new IllegalArgumentException("sampleCount must be positive.");
        }
        Random rng = (random == null) ? new Random() : random;
        int upperBound = (trainingLabels.length > 0) ? trainingLabels.length : sampleCount;
        int[] indices = new int[sampleCount];
        for (int i = 0; i < sampleCount; i++) {
            indices[i] = rng.nextInt(upperBound);
        }
        return indices;
    }

    public ApplicantProfile getHistoricalProfile(int recordIndex) {
        return historicalProfiles.get(recordIndex).copyProfile();
    }

    public List<Integer> getApprovedRecordIndices() {
        return Collections.unmodifiableList(approvedRecordIndices);
    }

    public Set<String> getFilledFieldNames(int recordIndex) {
        return Collections.unmodifiableSet(filledFieldsByRecord.get(recordIndex));
    }

    public double getPercentileRank(String fieldName, double value) {
        List<Double> sorted = numericReferenceValues.get(fieldName);
        if (sorted == null || sorted.isEmpty()) {
            return 0.0;
        }
        int less = 0;
        int equal = 0;
        for (double v : sorted) {
            if (v < value) {
                less++;
            } else if (Double.compare(v, value) == 0) {
                equal++;
            } else {
                break;
            }
        }
        return (less + 0.5 * equal) / sorted.size();
    }

    public double[][] getTrainingFeatures() { return trainingFeatures; }
    public int[] getTrainingLabels() { return trainingLabels; }
    public double[][] getTestFeatures() { return testFeatures; }
    public int[] getTestLabels() { return testLabels; }
    public boolean isDataLoaded() { return dataLoaded; }

    private void resetState() {
        historicalProfiles.clear();
        historicalApprovalLabels.clear();
        filledFieldsByRecord.clear();
        approvedRecordIndices.clear();
        numericReferenceValues.clear();
        trainingFeatures = new double[0][0];
        trainingLabels = new int[0];
        testFeatures = new double[0][0];
        testLabels = new int[0];
        dataLoaded = false;
    }

    private void readHistoricalData(String csvPath) {
        try (BufferedReader reader = new BufferedReader(new FileReader(csvPath))) {
            String headerLine = reader.readLine();
            if (headerLine == null || headerLine.trim().isEmpty()) {
                throw new IllegalArgumentException(
                    "Dataset is empty: at least one training and test record required");
            }

            // Strip potential UTF-8 BOM if present
            if (headerLine.startsWith("\uFEFF")) {
                headerLine = headerLine.substring(1);
            }

            String[] headers = headerLine.split(",", -1);
            Map<String, Integer> colIndex = new LinkedHashMap<>();
            for (int i = 0; i < headers.length; i++) {
                colIndex.put(headers[i].trim(), i);
            }
            validateRequiredColumns(colIndex.keySet());

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split(",", -1);
                if (parts.length < REQUIRED_COLUMNS.size()) continue;

                String status = getCell(parts, colIndex, "Loan_Status");
                if (status == null || (!status.equalsIgnoreCase("Y") && !status.equalsIgnoreCase("N"))) {
                    continue;
                }

                ApplicantProfile profile = new ApplicantProfile();
                profile.setLoanID(getCell(parts, colIndex, "Loan_ID"));
                profile.setGender(getCell(parts, colIndex, "Gender"));
                profile.setMarried(getCell(parts, colIndex, "Married"));
                profile.setDependents(getCell(parts, colIndex, "Dependents"));
                profile.setEducation(getCell(parts, colIndex, "Education"));
                profile.setSelfEmployed(getCell(parts, colIndex, "Self_Employed"));
                profile.setApplicantIncome(parseDoubleOrNull(getCell(parts, colIndex, "ApplicantIncome")));
                profile.setCoApplicantIncome(parseDoubleOrNull(getCell(parts, colIndex, "CoapplicantIncome")));
                profile.setLoanAmount(parseDoubleOrNull(getCell(parts, colIndex, "LoanAmount")));
                profile.setLoanAmountTerm(parseIntOrNull(getCell(parts, colIndex, "Loan_Amount_Term")));
                profile.setCreditHistory(parseIntOrNull(getCell(parts, colIndex, "Credit_History")));
                profile.setPropertyArea(getCell(parts, colIndex, "Property_Area"));

                historicalProfiles.add(profile);
                historicalApprovalLabels.add(status.equalsIgnoreCase("Y"));
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to read CSV file: " + csvPath, e);
        }
    }

    private void validateRequiredColumns(Set<String> columns) {
        List<String> missing = new ArrayList<>();
        for (String required : REQUIRED_COLUMNS) {
            if (!columns.contains(required)) {
                missing.add(required);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Missing required CSV columns: " + missing);
        }
    }

    private void prepareLoadedData(double testFraction, long randomSeed) {
        int recordCount = historicalProfiles.size();
        if (recordCount == 0 || (testFraction > 0.0 && recordCount < 2)) {
            throw new IllegalArgumentException(
                "Dataset is empty: at least one training and test record required");
        }

        // Capture originally missing fields before any imputation occurs
        for (ApplicantProfile raw : historicalProfiles) {
            filledFieldsByRecord.add(new HashSet<>(preprocessor.getMissingFieldNames(raw)));
        }

        int[][] split = splitRecordIndices(recordCount, testFraction, randomSeed);
        int[] trainIndices = split[0];
        int[] testIndices = split[1];

        // Fit preprocessing rules strictly on the training split (no data leakage)
        List<ApplicantProfile> trainRawProfiles = new ArrayList<>(trainIndices.length);
        for (int idx : trainIndices) {
            trainRawProfiles.add(historicalProfiles.get(idx));
        }
        preprocessor.learnPreprocessingRules(trainRawProfiles);

        // Fill missing values for all stored historical records & record approved indices
        for (int i = 0; i < recordCount; i++) {
            ApplicantProfile filled = preprocessor.fillMissingValues(historicalProfiles.get(i));
            historicalProfiles.set(i, filled);
            if (Boolean.TRUE.equals(historicalApprovalLabels.get(i))) {
                approvedRecordIndices.add(i);
            }
        }

        // Encode training and test feature matrices
        trainingFeatures = new double[trainIndices.length][];
        trainingLabels = new int[trainIndices.length];
        for (int i = 0; i < trainIndices.length; i++) {
            int idx = trainIndices[i];
            trainingFeatures[i] = preprocessor.convertProfileToFeatures(historicalProfiles.get(idx));
            trainingLabels[i] = Boolean.TRUE.equals(historicalApprovalLabels.get(idx)) ? 1 : 0;
        }

        testFeatures = new double[testIndices.length][];
        testLabels = new int[testIndices.length];
        for (int i = 0; i < testIndices.length; i++) {
            int idx = testIndices[i];
            testFeatures[i] = preprocessor.convertProfileToFeatures(historicalProfiles.get(idx));
            testLabels[i] = Boolean.TRUE.equals(historicalApprovalLabels.get(idx)) ? 1 : 0;
        }

        buildComparisonReferences();
        dataLoaded = true;
    }

    private int[][] splitRecordIndices(int recordCount, double testFraction, long randomSeed) {
        if (testFraction < 0.0 || testFraction >= 1.0) {
            throw new IllegalArgumentException("testFraction must be in [0.0, 1.0).");
        }
        List<Integer> allIndices = new ArrayList<>(recordCount);
        for (int i = 0; i < recordCount; i++) {
            allIndices.add(i);
        }
        Collections.shuffle(allIndices, new Random(randomSeed));

        int testCount = (testFraction == 0.0)
            ? 0
            : Math.max(1, (int) Math.round(recordCount * testFraction));
        if (testCount >= recordCount) {
            testCount = recordCount - 1;
        }
        int trainCount = recordCount - testCount;

        int[] trainIndices = new int[trainCount];
        int[] testIndices = new int[testCount];
        for (int i = 0; i < trainCount; i++) {
            trainIndices[i] = allIndices.get(i);
        }
        for (int i = 0; i < testCount; i++) {
            testIndices[i] = allIndices.get(trainCount + i);
        }
        return new int[][] { trainIndices, testIndices };
    }

    private void buildComparisonReferences() {
        numericReferenceValues.clear();
        for (String field : NUMERIC_REFERENCE_FIELDS) {
            numericReferenceValues.put(field, new ArrayList<>());
        }

        for (ApplicantProfile p : historicalProfiles) {
            if (p.getApplicantIncome() != null) {
                numericReferenceValues.get("ApplicantIncome").add(p.getApplicantIncome());
            }
            if (p.getCoApplicantIncome() != null) {
                numericReferenceValues.get("CoapplicantIncome").add(p.getCoApplicantIncome());
            }
            if (p.getLoanAmount() != null) {
                numericReferenceValues.get("LoanAmount").add(p.getLoanAmount());
            }
            if (p.getLoanAmountTerm() != null) {
                numericReferenceValues.get("Loan_Amount_Term").add(p.getLoanAmountTerm().doubleValue());
            }
            if (p.getCreditHistory() != null) {
                numericReferenceValues.get("Credit_History").add(p.getCreditHistory().doubleValue());
            }
        }

        for (List<Double> values : numericReferenceValues.values()) {
            Collections.sort(values);
        }
    }

    private static String getCell(String[] parts, Map<String, Integer> colIndex, String colName) {
        Integer idx = colIndex.get(colName);
        if (idx == null || idx >= parts.length) return null;
        String val = parts[idx].trim();
        return val.isEmpty() ? null : val;
    }

    private static Double parseDoubleOrNull(String value) {
        if (value == null || value.isEmpty()) return null;
        return Double.parseDouble(value);
    }

    private static Integer parseIntOrNull(String value) {
        if (value == null || value.isEmpty()) return null;
        return (int) Math.round(Double.parseDouble(value));
    }
}
