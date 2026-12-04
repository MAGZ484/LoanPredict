import java.util.HashMap;
import java.util.Map;

public class AlternativeService {
    public static final double MAXIMUM_PROFILE_DISTANCE = 0.15;
    public static final int MAXIMUM_SIMILAR_APPLICANTS = 5;

    public AlternativeService(LoanDatabase database) {}

    public Map<String, Object> compareWithApprovedApplicant(ApplicantProfile profile, boolean predictedApproved) {
        return new HashMap<>();
    }

    public double calculateProfileDistance(ApplicantProfile profile, int historicalRecordIndex,
                                           boolean excludeLoanAmount) {
        return 0.0;
    }
}
