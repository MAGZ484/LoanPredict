import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ApplicantDataPreprocessor {
    public ApplicantDataPreprocessor() {}

    public void learnPreprocessingRules(List<ApplicantProfile> trainingProfiles) {}

    public Set<String> getMissingFieldNames(ApplicantProfile profile) {
        return new HashSet<>();
    }

    public ApplicantProfile fillMissingValues(ApplicantProfile profile) {
        return profile == null ? new ApplicantProfile() : profile.copyProfile();
    }

    public double[] convertProfileToFeatures(ApplicantProfile completedProfile) {
        return new double[11];
    }

    public boolean hasLearnedRules() { return false; }
}
