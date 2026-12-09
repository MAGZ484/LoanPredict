import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class AlternativeServiceTests {

    public static void test7_profileDistanceAndSuggestions() {
        ApplicantDataPreprocessor preprocessor = new ApplicantDataPreprocessor();
        LoanDatabase db = new LoanDatabase(preprocessor);
        db.loadInMemoryData(ToyDatasetFixture.buildProfiles(), ToyDatasetFixture.buildLabels(), 0.0, 42L);

        AlternativeService service = new AlternativeService(db);

        // Query identical to R1 (LP000002, LoanAmount = 120.0)
        // Closest approved peer with higher observed loan is R0 (LP000001, LoanAmount = 150.0, d = 0.125 <= 0.15)
        ApplicantProfile query = db.getHistoricalProfile(1);

        double selfDist = service.calculateProfileDistance(query, 1, false);
        TestAssertions.assertEquals(0.0, selfDist, 1e-6, "Distance to identical profile must be 0.0");

        double distToR0ExclLoan = service.calculateProfileDistance(query, 0, true);
        TestAssertions.assertEquals(0.125, distToR0ExclLoan, 1e-6, "Distance R1->R0 (excluding LoanAmount) should be 0.125");

        // Approved case: FR2 finds R1 (0.0), FR3 suggests R0's higher loan (150.0, term 360)
        Map<String, Object> approvedResult = service.compareWithApprovedApplicant(query, true);
        ApplicantProfile closest = (ApplicantProfile) approvedResult.get("closestMatch");
        TestAssertions.assertNotNull(closest, "Closest match should be found");
        TestAssertions.assertEquals("LP000002", closest.getLoanID(), "Closest match should be LP000002");
        TestAssertions.assertEquals(0.0, (Double) approvedResult.get("closestMatchDistance"), 1e-6, "Closest match distance mismatch");
        TestAssertions.assertEquals("HIGHER_AMOUNT_FOUND", approvedResult.get("suggestionStatus"), "Expected HIGHER_AMOUNT_FOUND");
        TestAssertions.assertEquals(150.0, (Double) approvedResult.get("suggestedLoanAmount"), 1e-6, "Suggested loan amount mismatch");
        TestAssertions.assertEquals(360, approvedResult.get("suggestedLoanTerm"), "Suggested loan term mismatch");

        // Denied case: FR3 must not suggest a higher loan
        Map<String, Object> deniedResult = service.compareWithApprovedApplicant(query, false);
        TestAssertions.assertEquals("APPLICATION_NOT_APPROVED", deniedResult.get("suggestionStatus"),
            "Denied applications must return APPLICATION_NOT_APPROVED");
        TestAssertions.assertNull(deniedResult.get("suggestedLoanAmount"), "Denied applications must not suggest a loan amount");

        // FR3 rule: peers with originally missing (imputed) LoanAmount must be excluded from suggestions
        List<ApplicantProfile> modifiedProfiles = new ArrayList<>(ToyDatasetFixture.buildProfiles());
        modifiedProfiles.get(0).setLoanAmount(null); // Make R0's LoanAmount imputed
        ApplicantDataPreprocessor prep2 = new ApplicantDataPreprocessor();
        LoanDatabase db2 = new LoanDatabase(prep2);
        db2.loadInMemoryData(modifiedProfiles, ToyDatasetFixture.buildLabels(), 0.0, 42L);

        AlternativeService service2 = new AlternativeService(db2);
        Map<String, Object> imputedExcluded = service2.compareWithApprovedApplicant(db2.getHistoricalProfile(1), true);
        TestAssertions.assertEquals("NONE_HIGHER", imputedExcluded.get("suggestionStatus"),
            "Imputed LoanAmount peer (R0) must be excluded from higher-loan suggestions");
        TestAssertions.assertNull(imputedExcluded.get("suggestedLoanAmount"),
            "No higher loan should be suggested when the only higher peer was imputed");
    }
}
