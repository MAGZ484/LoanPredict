import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// packages atogether backend classes return -> clean object for UI
public class LoanAnalysisResult {
    private boolean valid;
    private String errorMessage;
    private boolean approved;
    private double approvalProbability;
    private List<String> estimatedFields;
    private ApplicantProfile analyzedProfile;

    // FR2 Peer Comparison fields
    private Map<String, Double> closestPeerMetrics;
    private String peerComparisonMessage;

    // FR3 Higher Loan Suggestion fields
    private Double suggestedLoanAmount;
    private Integer suggestedLoanTerm;
    private String suggestionMessage;

    public static LoanAnalysisResult error(String msg) {
        LoanAnalysisResult res = new LoanAnalysisResult();
        res.valid = false;
        res.errorMessage = msg;
        res.estimatedFields = new ArrayList<>();
        return res;
    }

    public static LoanAnalysisResult success(ApplicantProfile profile,
                                             boolean approved,
                                             double probability,
                                             List<String> estimatedFields) {
        LoanAnalysisResult res = new LoanAnalysisResult();
        res.valid = true;
        res.analyzedProfile = profile;
        res.approved = approved;
        res.approvalProbability = probability;
        res.estimatedFields = estimatedFields != null ? estimatedFields : new ArrayList<>();
        return res;
    }

    public boolean isValid() { return valid; }
    public String getErrorMessage() { return errorMessage; }
    public boolean isApproved() { return approved; }
    public double getApprovalProbability() { return approvalProbability; }
    public List<String> getEstimatedFields() { return estimatedFields; }
    public ApplicantProfile getAnalyzedProfile() { return analyzedProfile; }

    public Map<String, Double> getClosestPeerMetrics() { return closestPeerMetrics; }
    public void setClosestPeerMetrics(Map<String, Double> closestPeerMetrics) {
        this.closestPeerMetrics = closestPeerMetrics;
    }

    public String getPeerComparisonMessage() { return peerComparisonMessage; }
    public void setPeerComparisonMessage(String peerComparisonMessage) {
        this.peerComparisonMessage = peerComparisonMessage;
    }

    public Double getSuggestedLoanAmount() { return suggestedLoanAmount; }
    public void setSuggestedLoanAmount(Double suggestedLoanAmount) {
        this.suggestedLoanAmount = suggestedLoanAmount;
    }

    public Integer getSuggestedLoanTerm() { return suggestedLoanTerm; }
    public void setSuggestedLoanTerm(Integer suggestedLoanTerm) {
        this.suggestedLoanTerm = suggestedLoanTerm;
    }

    public String getSuggestionMessage() { return suggestionMessage; }
    public void setSuggestionMessage(String suggestionMessage) {
        this.suggestionMessage = suggestionMessage;
    }
}