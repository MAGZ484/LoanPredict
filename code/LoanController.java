import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LoanController {
    private final RandomForest model;
    private final AlternativeService alternativeService;
    private final ApplicantDataPreprocessor preprocessor;
    private LoanAnalysisResult originalResult;
    private LoanAnalysisResult currentResult;

    public LoanController(RandomForest model,
                          AlternativeService alternativeService,
                          ApplicantDataPreprocessor preprocessor) {
        this.model = model;
        this.alternativeService = alternativeService;
        this.preprocessor = preprocessor;
    }

    public String validate(ApplicantProfile profile) {
        if (profile == null) {
            return "Applicant profile cannot be null.";
        }
        if (profile.getLoanAmount() == null || profile.getLoanAmount() <= 0) {
            return "LoanAmount must be greater than 0";
        }
        if (profile.getApplicantIncome() != null && profile.getApplicantIncome() < 0) {
            return "ApplicantIncome cannot be negative";
        }
        if (profile.getCoApplicantIncome() != null && profile.getCoApplicantIncome() < 0) {
            return "CoApplicantIncome cannot be negative";
        }
        if (profile.getLoanAmountTerm() != null && profile.getLoanAmountTerm() <= 0) {
            return "Loan_Amount_Term must be greater than 0";
        }
        if (profile.getCreditHistory() != null &&
            profile.getCreditHistory() != 0 && profile.getCreditHistory() != 1) {
            return "Credit_History must be 0 or 1";
        }
        return null;
    }

    public LoanAnalysisResult submitApplication(ApplicantProfile profile) {
        String validationError = validate(profile);
        if (validationError != null) {
            return LoanAnalysisResult.error(validationError);
        }

        LoanAnalysisResult result = analyze(profile);
        this.originalResult = result;
        this.currentResult = result;
        return result;
    }

    public LoanAnalysisResult updateApplication(ApplicantProfile updatedProfile) {
        String validationError = validate(updatedProfile);
        if (validationError != null) {
            return LoanAnalysisResult.error(validationError);
        }

        LoanAnalysisResult updatedResult = analyze(updatedProfile);
        this.currentResult = updatedResult;
        return updatedResult;
    }

    public LoanAnalysisResult requestHigherLoanOptions() {
        if (this.currentResult == null || !this.currentResult.isValid()) {
            return LoanAnalysisResult.error("Please submit a valid application first.");
        }

        if (!this.currentResult.isApproved()) {
            this.currentResult.setSuggestedLoanAmount(null);
            this.currentResult.setSuggestedLoanTerm(null);
            this.currentResult.setSuggestionMessage(
                "This feature is only available for applications predicted to be approved"
            );
            return this.currentResult;
        }

        Map<String, Object> comparison = alternativeService.compareWithApprovedApplicant(
                this.currentResult.getAnalyzedProfile(), true
        );

        String status = (String) comparison.get("suggestionStatus");
        if ("HIGHER_AMOUNT_FOUND".equals(status)) {
            this.currentResult.setSuggestedLoanAmount((Double) comparison.get("suggestedLoanAmount"));
            this.currentResult.setSuggestedLoanTerm((Integer) comparison.get("suggestedLoanTerm"));
            this.currentResult.setSuggestionMessage(
                "Historical suggestion only (not a formal loan offer): based on similar approved applicants."
            );
        } else if ("NONE_HIGHER".equals(status)) {
            this.currentResult.setSuggestedLoanAmount(null);
            this.currentResult.setSuggestedLoanTerm(null);
            this.currentResult.setSuggestionMessage(
                "None of the similar approved applicants received a higher loan amount"
            );
        } else {
            this.currentResult.setSuggestedLoanAmount(null);
            this.currentResult.setSuggestedLoanTerm(null);
            this.currentResult.setSuggestionMessage(
                "No reasonably close approved applicants were found"
            );
        }

        return this.currentResult;
    }

    private LoanAnalysisResult analyze(ApplicantProfile rawProfile) {
        // 1. Track missing fields & impute using teammate's ApplicantDataPreprocessor
        Set<String> missingFields = preprocessor.getMissingFieldNames(rawProfile);
        List<String> estimatedFields = new ArrayList<>(missingFields);
        ApplicantProfile completedProfile = preprocessor.fillMissingValues(rawProfile);

        // 2. Encode to numeric vector & run teammate's RandomForest
        double[] features = preprocessor.convertProfileToFeatures(completedProfile);
        double probability = model.predictApprovalProbability(features);
        boolean isApproved = model.isApprovalPredicted(probability);

        LoanAnalysisResult result = LoanAnalysisResult.success(
                completedProfile, isApproved, probability, estimatedFields
        );

        // 3. Populate FR2 Closest Approved Peer using teammate's AlternativeService
        Map<String, Object> peerMap = alternativeService.compareWithApprovedApplicant(
                completedProfile, isApproved
        );
        ApplicantProfile closestPeer = (ApplicantProfile) peerMap.get("closestMatch");
        Double distance = (Double) peerMap.get("closestMatchDistance");

        if (closestPeer != null) {
            Map<String, Double> peerMetrics = new LinkedHashMap<>();
            peerMetrics.put("ApplicantIncome", closestPeer.getApplicantIncome());
            peerMetrics.put("LoanAmount", closestPeer.getLoanAmount());
            peerMetrics.put("Loan_Amount_Term",
                    closestPeer.getLoanAmountTerm() != null ? closestPeer.getLoanAmountTerm().doubleValue() : 0.0);

            result.setClosestPeerMetrics(peerMetrics);
            result.setPeerComparisonMessage(String.format(
                    "Matched Approved Peer: %s (Normalized Distance d = %.3f <= 0.15)",
                    closestPeer.getLoanID() != null ? closestPeer.getLoanID() : "Historical Record",
                    distance
            ));
        } else {
            result.setClosestPeerMetrics(null);
            result.setPeerComparisonMessage("No reasonably close approved applicant was found");
        }

        return result;
    }

    public LoanAnalysisResult getOriginalResult() {
        return this.originalResult;
    }

    public LoanAnalysisResult getCurrentResult() {
        return this.currentResult;
    }
}