import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;

public class DataPipelineTests {

    public static void test1_preprocessingAndImputation() {
        ApplicantDataPreprocessor preprocessor = new ApplicantDataPreprocessor();
        List<ApplicantProfile> toyProfiles = ToyDatasetFixture.buildProfiles();

        TestAssertions.assertFalse(preprocessor.hasLearnedRules(), "Rules should not be learned initially");
        preprocessor.learnPreprocessingRules(toyProfiles);
        TestAssertions.assertTrue(preprocessor.hasLearnedRules(), "Rules should be marked learned");

        ApplicantProfile incomplete = ToyDatasetFixture.makeProfile(
            "LP009999", "Male", "Yes", "3+", "Graduate", "No",
            null, 1000.0, 140.0, 360, 1, null
        );

        Set<String> missing = preprocessor.getMissingFieldNames(incomplete);
        TestAssertions.assertEquals(2, missing.size(), "Should detect 2 missing fields");
        TestAssertions.assertTrue(missing.contains("ApplicantIncome"), "Should flag ApplicantIncome");
        TestAssertions.assertTrue(missing.contains("Property_Area"), "Should flag Property_Area");

        ApplicantProfile filled = preprocessor.fillMissingValues(incomplete);

        // Verify original profile is not mutated
        TestAssertions.assertNull(incomplete.getApplicantIncome(), "Original ApplicantIncome must remain null");
        TestAssertions.assertNull(incomplete.getPropertyArea(), "Original Property_Area must remain null");

        // Verify learned toy median (4500.0), mode ("Urban"), and "3+" normalization ("3")
        TestAssertions.assertEquals(4500.0, filled.getApplicantIncome(), 1e-6, "ApplicantIncome median mismatch");
        TestAssertions.assertEquals("Urban", filled.getPropertyArea(), "Property_Area mode mismatch");
        TestAssertions.assertEquals("3", filled.getDependents(), "Dependents 3+ should normalize to 3");

        double[] features = preprocessor.convertProfileToFeatures(filled);
        TestAssertions.assertEquals(11, features.length, "Feature vector must have 11 elements");
        TestAssertions.assertEquals(3.0, features[2], 1e-6, "Dependents numeric feature mismatch");
        TestAssertions.assertEquals(4500.0, features[5], 1e-6, "ApplicantIncome feature index 5 mismatch");
        TestAssertions.assertEquals(1.0, features[9], 1e-6, "Credit_History feature index 9 mismatch");
    }

    public static void test2_databaseSplitAndBootstrap() {
        ApplicantDataPreprocessor preprocessor = new ApplicantDataPreprocessor();
        LoanDatabase db = new LoanDatabase(preprocessor);

        // Empty dataset guard
        TestAssertions.assertThrows(
            IllegalArgumentException.class,
            () -> db.loadInMemoryData(Collections.emptyList(), Collections.emptyList(), 0.2, 42L),
            "Empty dataset must throw IllegalArgumentException"
        );

        // Load 8-row toy dataset with 25% test split -> 6 train, 2 test
        db.loadInMemoryData(ToyDatasetFixture.buildProfiles(), ToyDatasetFixture.buildLabels(), 0.25, 42L);
        TestAssertions.assertTrue(db.isDataLoaded(), "Database should report dataLoaded = true");
        TestAssertions.assertEquals(6, db.getTrainingFeatures().length, "Expected 6 training records");
        TestAssertions.assertEquals(2, db.getTestFeatures().length, "Expected 2 test records");
        TestAssertions.assertEquals(4, db.getApprovedRecordIndices().size(), "Expected 4 approved historical records");

        // Seeded bootstrap sampling must be deterministic and in-bounds
        int[] sampleA = db.bootstrapSample(6, new Random(42L));
        int[] sampleB = db.bootstrapSample(6, new Random(42L));
        TestAssertions.assertEquals(6, sampleA.length, "Bootstrap sample length mismatch");
        for (int i = 0; i < sampleA.length; i++) {
            TestAssertions.assertEquals(sampleA[i], sampleB[i], "Seeded bootstrap samples must match");
            TestAssertions.assertTrue(sampleA[i] >= 0 && sampleA[i] < 6, "Bootstrap index out of training bounds");
        }
    }
}
